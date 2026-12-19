package com.example.physics

import com.example.engine.MathUtils
import com.example.engine.Vec3
import com.example.vehicles.Drivetrain
import com.example.vehicles.EffectiveVehicleStats
import com.example.vehicles.VehicleSpec
import com.example.world.OpenWorldData
import com.example.world.SurfaceType
import com.example.world.WorldBuilding
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class DrivingMode(val label: String, val slipAllowance: Float, val escScale: Float) {
    SIMULATION("Simulation", 1.0f, 1.0f),
    SPORT("Sport", 1.18f, 0.55f),
    DRIFT("Drift", 1.45f, 0.12f)
}

enum class TransmissionMode(val label: String) {
    AUTOMATIC("AUTO"),
    MANUAL("MANUAL")
}

data class VehicleControlInput(
    val throttle: Float = 0f, // 0..1
    val brake: Float = 0f,    // 0..1
    val steer: Float = 0f,    // -1 (right) .. +1 (left)
    val handbrake: Boolean = false
)

data class VehicleDamageState(
    val front: Float = 0f,    // 0..1
    val rear: Float = 0f,
    val left: Float = 0f,
    val right: Float = 0f,
    val engineHealth: Float = 1f, // 1 = pristine, 0.25 = heavily degraded
    val wheelHealth: Float = 1f,
    val headlightBroken: Boolean = false,
    val windshieldCracked: Boolean = false
) {
    fun overallCondition(): Float {
        val bodyAvg = 1f - ((front + rear + left + right) * 0.25f).coerceIn(0f, 1f)
        return ((bodyAvg * 0.5f) + (engineHealth * 0.3f) + (wheelHealth * 0.2f)).coerceIn(0.05f, 1f)
    }

    fun repairCost(): Int {
        val damageFraction = 1f - overallCondition()
        return (damageFraction * 2200f).toInt()
    }
}

data class VehiclePhysicsState(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val yawRad: Float = 0f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val vz: Float = 0f,
    val yawRate: Float = 0f,
    val steerAngleRad: Float = 0f,
    val speedMs: Float = 0f,
    val speedKmh: Float = 0f,
    val rpm: Float = 850f,
    val currentGear: Int = 1, // -1 = R, 0 = N, 1..N
    val shiftCooldown: Float = 0f,
    val wheelSpin: Float = 0f,
    val lateralSlip: Float = 0f,
    val wheelRotationRad: Float = 0f,
    val suspensionCompressFL: Float = 0f,
    val suspensionCompressFR: Float = 0f,
    val suspensionCompressRL: Float = 0f,
    val suspensionCompressRR: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val absActive: Boolean = false,
    val tcsActive: Boolean = false,
    val escActive: Boolean = false,
    val isBraking: Boolean = false,
    val isReversing: Boolean = false,
    val currentSurface: SurfaceType = SurfaceType.ASPHALT,
    val fuelLiters: Float = 48f,
    val tireWear: Float = 1f,
    val damage: VehicleDamageState = VehicleDamageState(),
    val lastImpactIntensity: Float = 0f,
    val isDrifting: Boolean = false,
    val driftAngleDeg: Float = 0f,
    val distanceMetersDriven: Float = 0f,
    val isOnRoad: Boolean = true,
    val isNearRoadEdge: Boolean = false,
    val crashed: Boolean = false
)

class VehiclePhysicsEngine(private val world: OpenWorldData) {

    fun step(
        state: VehiclePhysicsState,
        spec: VehicleSpec,
        stats: EffectiveVehicleStats,
        input: VehicleControlInput,
        drivingMode: DrivingMode,
        transmissionMode: TransmissionMode,
        absEnabled: Boolean,
        tcsEnabled: Boolean,
        escEnabled: Boolean,
        weatherGripMult: Float,
        roadWetness: Float,
        opponentBoxes: List<Triple<Float, Float, Float>>, // (x, z, radius)
        dt: Float,
        steeringAssistance: Float = 0.25f
    ): VehiclePhysicsState {
        if (state.crashed) {
            return state.copy(
                vx = 0f,
                vy = 0f,
                vz = 0f,
                speedMs = 0f,
                speedKmh = 0f,
                yawRate = 0f,
                lastImpactIntensity = 0f
            )
        }
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        val currSpeed = sqrt(state.vx * state.vx + state.vz * state.vz)
        val subSteps = ((currSpeed * clampedDt) / 0.45f).toInt().coerceIn(2, 10)
        val subDt = clampedDt / subSteps
        var current = state.copy(lastImpactIntensity = 0f)
        for (stepIdx in 0 until subSteps) {
            current = stepSingle(
                current, spec, stats, input,
                drivingMode, transmissionMode,
                absEnabled, tcsEnabled, escEnabled,
                weatherGripMult, roadWetness, opponentBoxes, subDt,
                steeringAssistance
            )
            if (current.crashed) break
        }
        return current
    }

    private fun stepSingle(
        s: VehiclePhysicsState,
        spec: VehicleSpec,
        stats: EffectiveVehicleStats,
        input: VehicleControlInput,
        drivingMode: DrivingMode,
        transmissionMode: TransmissionMode,
        absEnabled: Boolean,
        tcsEnabled: Boolean,
        escEnabled: Boolean,
        weatherGripMult: Float,
        roadWetness: Float,
        opponentBoxes: List<Triple<Float, Float, Float>>,
        dt: Float,
        steeringAssistance: Float
    ): VehiclePhysicsState {
        val fx = sin(s.yawRad)
        val fz = cos(s.yawRad)
        val rx = cos(s.yawRad)
        val rz = -sin(s.yawRad)

        val forwardSpeed = s.vx * fx + s.vz * fz
        val lateralSpeed = s.vx * rx + s.vz * rz
        val speedAbs = sqrt(s.vx * s.vx + s.vz * s.vz)
        val speedKmh = speedAbs * 3.6f

        // 4-Wheel Contact & Centralized Road Boundary Detection
        val wheelOffsetX = spec.bodyWidth * 0.44f
        val wheelOffsetZ = spec.bodyLength * 0.34f

        val flX = s.x + fx * wheelOffsetZ - rx * wheelOffsetX
        val flZ = s.z + fz * wheelOffsetZ - rz * wheelOffsetX
        val frX = s.x + fx * wheelOffsetZ + rx * wheelOffsetX
        val frZ = s.z + fz * wheelOffsetZ + rz * wheelOffsetX
        val rlX = s.x - fx * wheelOffsetZ - rx * wheelOffsetX
        val rlZ = s.z - fz * wheelOffsetZ - rz * wheelOffsetX
        val rrX = s.x - fx * wheelOffsetZ + rx * wheelOffsetX
        val rrZ = s.z - fz * wheelOffsetZ + rz * wheelOffsetX

        val cCenter = world.getRoadContact(s.x, s.z, roadWetness > 0.25f)
        val cFL = world.getRoadContact(flX, flZ, roadWetness > 0.25f)
        val cFR = world.getRoadContact(frX, frZ, roadWetness > 0.25f)
        val cRL = world.getRoadContact(rlX, rlZ, roadWetness > 0.25f)
        val cRR = world.getRoadContact(rrX, rrZ, roadWetness > 0.25f)

        val surface = cCenter.surface
        val blendedGrip = (cFL.surface.baseGrip + cFR.surface.baseGrip + cRL.surface.baseGrip + cRR.surface.baseGrip) * 0.25f
        val blendedDrag = (cFL.surface.rollingDrag + cFR.surface.rollingDrag + cRL.surface.rollingDrag + cRR.surface.rollingDrag) * 0.25f
        val surfaceBump = maxOf(cFL.surface.bumpiness, cFR.surface.bumpiness, cRL.surface.bumpiness, cRR.surface.bumpiness)

        val allWheelsOffroad = !cFL.isOnRoad && !cFR.isOnRoad && !cRL.isOnRoad && !cRR.isOnRoad
        val anyWheelOffroad = !cFL.isOnRoad || !cFR.isOnRoad || !cRL.isOnRoad || !cRR.isOnRoad

        val isOffroadVehicle = spec.isOffroadTires ||
            spec.category == com.example.vehicles.VehicleCategory.OFF_ROAD ||
            spec.id == "apex_rally_sti" ||
            spec.id == "dune_striker_buggy"

        // Off-road drag multiplier and speed cap
        val offroadDragMult = when {
            allWheelsOffroad && !isOffroadVehicle -> when (surface) {
                SurfaceType.SAND, SurfaceType.MUD -> 4.2f
                SurfaceType.GRASS -> 3.2f
                SurfaceType.GRAVEL, SurfaceType.DIRT -> 2.2f
                SurfaceType.SIDEWALK -> 1.7f
                else -> 1.0f
            }
            allWheelsOffroad && isOffroadVehicle -> 1.35f
            anyWheelOffroad && !isOffroadVehicle -> 1.6f
            else -> 1.0f
        }

        val offroadMaxSpeedKmh = when {
            allWheelsOffroad && !isOffroadVehicle -> when (surface) {
                SurfaceType.SAND, SurfaceType.MUD -> 52f
                SurfaceType.GRASS -> 82f
                SurfaceType.GRAVEL, SurfaceType.DIRT -> 110f
                SurfaceType.SIDEWALK -> 95f
                else -> 125f
            }
            allWheelsOffroad && isOffroadVehicle -> stats.topSpeedKmh * 0.88f
            else -> stats.topSpeedKmh
        }

        // Differential drag creates natural road-edge pull towards rougher shoulder
        val leftDrag = (cFL.surface.rollingDrag + cRL.surface.rollingDrag) * 0.5f
        val rightDrag = (cFR.surface.rollingDrag + cRR.surface.rollingDrag) * 0.5f
        val shoulderYawTorque = (leftDrag - rightDrag) * 10.0f * (speedAbs / 25f).coerceAtMost(1.0f)

        val outOfFuel = s.fuelLiters <= 0.01f

        // Smooth steering geometry with speed-sensitive reduction & optional counter-steer assistance
        val speedSteerFactor = (1f - (speedKmh / 340f) * (0.52f + steeringAssistance * 0.22f)).coerceIn(0.28f, 1.0f)
        val maxSteer = 0.56f * speedSteerFactor
        val alignmentPull = (s.damage.left - s.damage.right) * 0.05f + (1f - s.damage.wheelHealth) * 0.04f
        val counterSteerAssist = if (steeringAssistance > 0.01f && speedAbs > 6f) {
            -(lateralSpeed / speedAbs.coerceAtLeast(1f)).coerceIn(-0.6f, 0.6f) * steeringAssistance * 0.22f
        } else 0f

        val naturalRoadEdgeAssist = if (cCenter.isNearEdge && anyWheelOffroad) {
            if (cCenter.distToEdgeMeters < 0.6f && !allWheelsOffroad) {
                val edgeSign = if (cFL.isOnRoad && !cFR.isOnRoad) 0.08f else if (!cFL.isOnRoad && cFR.isOnRoad) -0.08f else 0f
                edgeSign * (1f - input.steer * input.steer).coerceAtLeast(0f)
            } else 0f
        } else 0f

        val targetSteer = input.steer * maxSteer + alignmentPull + counterSteerAssist + naturalRoadEdgeAssist
        val steerRate = 5.4f * spec.steeringResponse
        val steerAngle = MathUtils.lerp(s.steerAngleRad, targetSteer, (steerRate * dt).coerceIn(0f, 1f))

        // Transmission & Gear shifting
        var gear = s.currentGear
        var shiftTimer = (s.shiftCooldown - dt).coerceAtLeast(0f)
        val gearCount = spec.gearRatios.size

        if (transmissionMode == TransmissionMode.AUTOMATIC && shiftTimer <= 0f) {
            if (input.brake > 0.2f && forwardSpeed < 1.2f && input.throttle < 0.1f) {
                gear = -1
            } else if (gear <= 0 && input.throttle > 0.1f && forwardSpeed > -1.0f) {
                gear = 1
            } else if (gear in 1 until gearCount && s.rpm > spec.redlineRpm * 0.90f && input.throttle > 0.25f) {
                gear += 1
                shiftTimer = stats.shiftTimeSec
            } else if (gear > 1 && s.rpm < spec.redlineRpm * 0.42f && speedKmh > 12f) {
                gear -= 1
                shiftTimer = stats.shiftTimeSec * 0.7f
            }
        }

        // Engine RPM calculation coupled to wheel speed + clutch slip
        val wheelRadius = spec.wheelRadius.coerceAtLeast(0.25f)
        val gearRatio = when {
            gear == -1 -> -3.4f
            gear == 0 -> 0f
            else -> spec.gearRatios[(gear - 1).coerceIn(0, gearCount - 1)]
        }
        val wheelRpm = (abs(forwardSpeed) / (2f * Math.PI.toFloat() * wheelRadius)) * 60f
        val coupledRpm = if (gear == 0) {
            spec.idleRpm + input.throttle * (spec.redlineRpm - spec.idleRpm) * 0.85f
        } else {
            (wheelRpm * abs(gearRatio) * spec.finalDrive).coerceAtLeast(spec.idleRpm + input.throttle * 1400f)
        }
        val targetRpm = if (outOfFuel) 0f else coupledRpm.coerceIn(spec.idleRpm, spec.redlineRpm)
        val rpm = MathUtils.lerp(s.rpm, targetRpm, (12f * dt).coerceIn(0f, 1f))

        // Torque Curve (peak around 65% of redline, tapering at top-end)
        val rpmNorm = (rpm / spec.redlineRpm).coerceIn(0.1f, 1.05f)
        val torqueCurve = (0.62f + 0.48f * sin(rpmNorm * Math.PI.toFloat() * 0.82f)).coerceIn(0.45f, 1.05f)
        val effectiveThrottle = if (outOfFuel || shiftTimer > 0.02f) 0f else input.throttle

        // Surface & Weather Grip
        val tireWearFactor = (0.72f + 0.28f * s.tireWear).coerceIn(0.65f, 1.0f)
        val offroadGripMult = if (allWheelsOffroad && !isOffroadVehicle) 0.68f else if (anyWheelOffroad && !isOffroadVehicle) 0.85f else 1.0f
        val totalGrip = stats.tireGrip * blendedGrip * weatherGripMult * tireWearFactor *
            (0.85f + 0.15f * s.damage.wheelHealth) * offroadGripMult

        // Aerodynamic downforce increases normal load & grip at high speed
        val downforceN = 0.5f * 1.225f * stats.downforceFactor * 2.2f * speedAbs * speedAbs
        val normalWeightN = stats.massKg * 9.81f + downforceN
        val maxTractionForce = normalWeightN * totalGrip * 1.15f

        // Longitudinal Drive Force
        val engineHealthMult = s.damage.engineHealth.coerceIn(0.30f, 1.0f)
        val driveTorqueNm = if (gear == 0) 0f else {
            stats.torqueNm * torqueCurve * effectiveThrottle * abs(gearRatio) * spec.finalDrive * engineHealthMult
        }
        var driveForce = if (gear == -1) {
            if (input.brake > 0.15f && forwardSpeed <= 1.2f) {
                -stats.torqueNm * 2.8f * input.brake * engineHealthMult
            } else {
                0f
            }
        } else {
            (driveTorqueNm / wheelRadius) * (if (gear > 0) 1f else 0f)
        }

        if (allWheelsOffroad && !isOffroadVehicle) {
            driveForce *= (if (surface == SurfaceType.SAND || surface == SurfaceType.MUD) 0.45f else 0.65f)
        }

        // Top speed aerodynamic drag limit + rolling resistance
        val dragForce = 0.5f * 1.225f * spec.dragCoefficient * 2.15f * speedAbs * speedAbs
        val rollingForce = normalWeightN * blendedDrag * offroadDragMult
        val topSpeedMs = (minOf(stats.topSpeedKmh, offroadMaxSpeedKmh) / 3.6f) * engineHealthMult
        if (forwardSpeed > topSpeedMs) driveForce *= 0.08f

        // TCS (Traction Control) prevents excessive wheelspin
        var tcsActive = false
        var wheelSpin = 0f
        if (abs(driveForce) > maxTractionForce * 0.82f) {
            val excess = (abs(driveForce) - maxTractionForce * 0.82f) / maxTractionForce
            if (tcsEnabled && drivingMode != DrivingMode.DRIFT && gear > 0) {
                driveForce *= 0.72f
                tcsActive = true
                wheelSpin = (excess * 0.25f).coerceIn(0f, 1f)
            } else {
                wheelSpin = (excess * 0.9f).coerceIn(0f, 1f)
            }
        }

        // Braking & ABS
        val isReverseInput = gear == -1 && forwardSpeed <= 0.5f
        val brakeInput = if (isReverseInput) 0f else input.brake
        var absActive = false
        var brakeDecelForce = 0f
        if (brakeInput > 0.01f && abs(forwardSpeed) > 0.2f) {
            val rawBrake = stats.massKg * stats.brakingPower * brakeInput
            val maxBrakeTraction = maxTractionForce * 0.95f
            if (rawBrake > maxBrakeTraction && absEnabled) {
                brakeDecelForce = maxBrakeTraction * 0.98f
                absActive = true
            } else {
                brakeDecelForce = min(rawBrake, maxBrakeTraction * (if (absEnabled) 1f else 0.78f))
            }
        }
        val handbrakeForce = if (input.handbrake) maxTractionForce * 0.58f else 0f

        val netLongForce = driveForce -
            (if (forwardSpeed > 0.1f) brakeDecelForce + handbrakeForce + dragForce + rollingForce
            else if (forwardSpeed < -0.1f) -(brakeDecelForce + dragForce + rollingForce) else 0f)

        val longAccel = netLongForce / stats.massKg
        var newForwardSpeed = forwardSpeed + longAccel * dt
        if (abs(forwardSpeed) < 0.35f && brakeInput > 0.2f && abs(driveForce) < 50f) {
            newForwardSpeed = 0f
        }

        // Lateral Cornering & Drift / Slip model
        val corneringStiffness = when (spec.drivetrain) {
            Drivetrain.AWD -> 1.12f
            Drivetrain.FWD -> 1.02f
            Drivetrain.RWD -> 0.96f
        } * totalGrip * drivingMode.slipAllowance

        val steerInducedLateral = steerAngle * newForwardSpeed * 0.55f
        val rearGripScale = if (input.handbrake) 0.24f else if (drivingMode == DrivingMode.DRIFT && wheelSpin > 0.2f) 0.58f else 1.0f
        val lateralDamping = (6.8f * corneringStiffness * rearGripScale).coerceIn(1.4f, 14.0f)
        val newLateralSpeed = lateralSpeed * (1f - (lateralDamping * dt).coerceIn(0f, 0.92f))

        // Yaw Rate & Stability Control (ESC)
        val desiredYawRate = if (abs(newForwardSpeed) > 0.5f) {
            (newForwardSpeed / spec.wheelbase) * sin(steerAngle) * (1.0f + (1f - rearGripScale) * 0.65f) + shoulderYawTorque
        } else 0f

        var yawRate = MathUtils.lerp(s.yawRate, desiredYawRate, (8.5f * dt).coerceIn(0f, 1f))
        val slipAngleRad = if (speedAbs > 2.5f) atan2(newLateralSpeed, abs(newForwardSpeed).coerceAtLeast(1f)) else 0f
        val slipAngleDeg = abs(slipAngleRad) * MathUtils.RAD_TO_DEG
        var escActive = false
        if (escEnabled && slipAngleDeg > 16f && !input.handbrake && drivingMode != DrivingMode.DRIFT) {
            yawRate *= (1f - 0.35f * drivingMode.escScale * dt * 10f).coerceIn(0.4f, 1f)
            escActive = true
        }

        // Reconstruct world velocity & integrate position
        val newYaw = MathUtils.normalizeAngleRad(s.yawRad + yawRate * dt)
        val nfx = sin(newYaw); val nfz = cos(newYaw)
        val nrx = cos(newYaw); val nrz = -sin(newYaw)

        // Slight lateral drag bleed when drifting
        val driftBleed = if (abs(steerAngle) > 0.05f && speedAbs > 3f) steerInducedLateral * 0.04f else 0f
        val finalLat = (newLateralSpeed - driftBleed) * (if (speedAbs < 0.8f) 0.5f else 1f)

        var newVx = nfx * newForwardSpeed + nrx * finalLat
        var newVz = nfz * newForwardSpeed + nrz * finalLat
        var newX = s.x + newVx * dt
        var newZ = s.z + newVz * dt

        // Keep inside playable 3.2km x 3.2km world perimeter + ocean shore guard
        if (newX < -945f) {
            newX = -945f
            if (newVx < 0f) newVx = -newVx * 0.3f
        } else if (newX > 1420f) {
            newX = 1420f
            if (newVx > 0f) newVx = -newVx * 0.3f
        }
        if (newZ < -1420f) {
            newZ = -1420f
            if (newVz < 0f) newVz = -newVz * 0.3f
        } else if (newZ > 1420f) {
            newZ = 1420f
            if (newVz > 0f) newVz = -newVz * 0.3f
        }

        // World-space collision detection & crash/scrape resolution (rotated OBBs + opponents)
        var damage = s.damage
        var impactIntensity = s.lastImpactIntensity
        var isCrashed = false
        val carRadius = max(spec.bodyWidth * 0.50f, spec.bodyLength * 0.27f).coerceIn(0.95f, 1.35f)

        for (col in world.collidersNear(newX, newZ, 44f)) {
            val cosY = cos(col.yawRad)
            val sinY = sin(col.yawRad)
            val relX = newX - col.x
            val relZ = newZ - col.z
            // World-to-collider local frame: R = (cosY, -sinY), F = (sinY, cosY)
            val localX = relX * cosY - relZ * sinY
            val localZ = relX * sinY + relZ * cosY

            val clampedX = localX.coerceIn(-col.halfWidth, col.halfWidth)
            val clampedZ = localZ.coerceIn(-col.halfDepth, col.halfDepth)
            val dLocalX = localX - clampedX
            val dLocalZ = localZ - clampedZ
            val distSq = dLocalX * dLocalX + dLocalZ * dLocalZ

            if (distSq < carRadius * carRadius) {
                val lnx: Float
                val lnz: Float
                val pen: Float
                if (distSq > 1e-6f) {
                    val d = sqrt(distSq)
                    lnx = dLocalX / d
                    lnz = dLocalZ / d
                    pen = carRadius - d
                } else {
                    val px = col.halfWidth - abs(localX)
                    val pz = col.halfDepth - abs(localZ)
                    if (px < pz) {
                        lnx = if (localX >= 0f) 1f else -1f
                        lnz = 0f
                        pen = carRadius + px
                    } else {
                        lnx = 0f
                        lnz = if (localZ >= 0f) 1f else -1f
                        pen = carRadius + pz
                    }
                }

                // Local outward normal -> World outward normal
                val wnx = lnx * cosY + lnz * sinY
                val wnz = -lnx * sinY + lnz * cosY

                newX += wnx * pen
                newZ += wnz * pen

                val vNormal = newVx * wnx + newVz * wnz
                if (vNormal < 0f) {
                    val impactNormalMs = -vNormal
                    val impactNormalKmh = impactNormalMs * 3.6f
                    val tx = -wnz
                    val tz = wnx
                    val vTangent = newVx * tx + newVz * tz

                    val hardCrash = impactNormalKmh >= 38f ||
                        (!col.isBarrier && impactNormalKmh >= 30f && speedKmh >= 42f)

                    if (hardCrash) {
                        isCrashed = true
                        newVx = 0f
                        newVz = 0f
                        impactIntensity = 1.0f
                        damage = applyCollisionDamage(damage, 0.85f, newForwardSpeed >= 0f)
                        break
                    } else {
                        // Light scrape: smoothly slide along the barrier without abrupt dead-stop
                        val outNormal = impactNormalMs * col.restitution * 0.45f
                        val outTangent = vTangent * 0.90f
                        newVx = wnx * outNormal + tx * outTangent
                        newVz = wnz * outNormal + tz * outTangent
                        if (impactNormalKmh > 6f || speedKmh > 18f) {
                            val sev = (impactNormalKmh / 110f).coerceIn(0.04f, 0.32f)
                            impactIntensity = max(impactIntensity, sev)
                            damage = applyCollisionDamage(damage, sev * 0.5f, newForwardSpeed >= 0f)
                        }
                    }
                }
            }
        }

        if (!isCrashed) {
            for ((ox, oz, orad) in opponentBoxes) {
                val dx = newX - ox
                val dz = newZ - oz
                val dist = sqrt(dx * dx + dz * dz)
                val minD = carRadius + orad
                if (dist < minD && dist > 0.01f) {
                    val nx = dx / dist; val nz = dz / dist
                    val push = minD - dist
                    newX += nx * push * 0.85f
                    newZ += nz * push * 0.85f
                    val vn = newVx * nx + newVz * nz
                    if (vn < 0f) {
                        val impactKmh = abs(vn) * 3.6f
                        if (impactKmh >= 55f) {
                            isCrashed = true
                            newVx = 0f
                            newVz = 0f
                            impactIntensity = 1.0f
                            damage = applyCollisionDamage(damage, 0.82f, true)
                            break
                        } else {
                            newVx -= nx * vn * 1.15f
                            newVz -= nz * vn * 1.15f
                            if (impactKmh > 10f) {
                                val sev = ((impactKmh - 10f) / 140f).coerceIn(0.04f, 0.35f)
                                impactIntensity = max(impactIntensity, sev)
                                damage = applyCollisionDamage(damage, sev, true)
                            }
                        }
                    }
                }
            }
        }

        // Re-sample ground height & hazard check at resolved post-collision position
        val groundY = world.getTerrainHeight(newX, newZ)
        val bumpOffset = if (!isCrashed && surfaceBump > 0.01f && speedAbs > 2f) {
            sin(newX * 2.1f + newZ * 1.7f) * surfaceBump * (speedAbs / 18f).coerceAtMost(1.4f)
        } else 0f

        val isWater = (newX < -960f) || groundY < -0.15f
        if (isWater && !isCrashed) {
            newVx *= (1f - 2.5f * dt).coerceAtLeast(0.05f)
            newVz *= (1f - 2.5f * dt).coerceAtLeast(0.05f)
        }

        if (groundY < -3.5f || newX < -1020f || newX > 1460f || newZ < -1460f || newZ > 1460f ||
            (isWater && speedKmh > 38f && groundY < -0.8f)
        ) {
            isCrashed = true
            newVx = 0f
            newVz = 0f
            impactIntensity = 1.0f
        }

        val finalX = newX
        val finalZ = newZ
        val finalVx = if (isCrashed) 0f else newVx
        val finalVz = if (isCrashed) 0f else newVz
        val finalYaw = newYaw

        // Weight Transfer -> Pitch & Roll
        val targetPitch = if (isCrashed) 0f else (-longAccel * 0.34f).coerceIn(-4.5f, 4.5f)
        val lateralAccel = yawRate * newForwardSpeed
        val targetRoll = if (isCrashed) 0f else (lateralAccel * 0.42f).coerceIn(-6.0f, 6.0f)
        val pitchDeg = MathUtils.lerp(s.pitchDeg, targetPitch, (8f * dt).coerceIn(0f, 1f))
        val rollDeg = MathUtils.lerp(s.rollDeg, targetRoll, (8f * dt).coerceIn(0f, 1f))

        // 4-wheel suspension compression (meters)
        val pitchComp = pitchDeg * 0.012f
        val rollComp = rollDeg * 0.014f
        val compFL = (0.05f - pitchComp + rollComp + bumpOffset).coerceIn(-0.08f, 0.14f)
        val compFR = (0.05f - pitchComp - rollComp - bumpOffset).coerceIn(-0.08f, 0.14f)
        val compRL = (0.05f + pitchComp + rollComp - bumpOffset).coerceIn(-0.08f, 0.14f)
        val compRR = (0.05f + pitchComp - rollComp + bumpOffset).coerceIn(-0.08f, 0.14f)

        // Fuel consumption & tire wear
        val loadFactor = 0.25f + effectiveThrottle * 0.85f + (rpm / spec.redlineRpm) * 0.4f
        val fuelBurned = spec.fuelBurnRate * loadFactor * 0.0022f * dt
        val newFuel = (s.fuelLiters - fuelBurned).coerceAtLeast(0f)
        val slipWear = (abs(finalLat) * 0.00018f + wheelSpin * 0.00025f) * dt
        val newTireWear = (s.tireWear - slipWear).coerceAtLeast(0.25f)

        val newSpeedMs = sqrt(finalVx * finalVx + finalVz * finalVz)
        val distDelta = newSpeedMs * dt
        val wheelRotDelta = if (isCrashed) 0f else (newForwardSpeed / wheelRadius) * dt
        val isDrifting = !isCrashed && speedKmh > 24f && slipAngleDeg in 11f..75f

        return s.copy(
            x = finalX,
            y = groundY + bumpOffset,
            z = finalZ,
            yawRad = finalYaw,
            vx = finalVx,
            vy = 0f,
            vz = finalVz,
            yawRate = if (isCrashed) 0f else yawRate,
            steerAngleRad = steerAngle,
            speedMs = newSpeedMs,
            speedKmh = newSpeedMs * 3.6f,
            rpm = rpm,
            currentGear = gear,
            shiftCooldown = shiftTimer,
            wheelSpin = wheelSpin,
            lateralSlip = (slipAngleDeg / 45f).coerceIn(0f, 1f),
            wheelRotationRad = (s.wheelRotationRad + wheelRotDelta) % (2f * Math.PI.toFloat()),
            suspensionCompressFL = compFL,
            suspensionCompressFR = compFR,
            suspensionCompressRL = compRL,
            suspensionCompressRR = compRR,
            pitchDeg = pitchDeg,
            rollDeg = rollDeg,
            absActive = absActive,
            tcsActive = tcsActive,
            escActive = escActive,
            isBraking = brakeInput > 0.05f || input.handbrake,
            isReversing = gear == -1 && newForwardSpeed < -0.2f,
            currentSurface = surface,
            fuelLiters = newFuel,
            tireWear = newTireWear,
            damage = damage,
            lastImpactIntensity = impactIntensity,
            isDrifting = isDrifting,
            driftAngleDeg = if (isDrifting) slipAngleDeg else 0f,
            distanceMetersDriven = s.distanceMetersDriven + distDelta,
            isOnRoad = cCenter.isOnRoad,
            isNearRoadEdge = cCenter.isNearEdge || anyWheelOffroad,
            crashed = isCrashed
        )
    }

    private fun applyCollisionDamage(d: VehicleDamageState, severity: Float, frontHit: Boolean): VehicleDamageState {
        val frontAdd = if (frontHit) severity * 0.9f else severity * 0.2f
        val rearAdd = if (!frontHit) severity * 0.9f else severity * 0.2f
        val newFront = (d.front + frontAdd).coerceAtMost(1f)
        val newRear = (d.rear + rearAdd).coerceAtMost(1f)
        val newLeft = (d.left + severity * 0.4f).coerceAtMost(1f)
        val newRight = (d.right + severity * 0.4f).coerceAtMost(1f)
        val newEngine = (d.engineHealth - severity * 0.42f).coerceAtLeast(0.28f)
        val newWheel = (d.wheelHealth - severity * 0.28f).coerceAtLeast(0.40f)
        return d.copy(
            front = newFront,
            rear = newRear,
            left = newLeft,
            right = newRight,
            engineHealth = newEngine,
            wheelHealth = newWheel,
            headlightBroken = d.headlightBroken || newFront > 0.65f,
            windshieldCracked = d.windshieldCracked || newFront > 0.72f
        )
    }
}
