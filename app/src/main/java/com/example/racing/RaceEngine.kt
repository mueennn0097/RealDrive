package com.example.racing

import com.example.engine.MathUtils
import com.example.physics.VehiclePhysicsState
import com.example.world.OpenWorldData
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class RaceEngine(private val world: OpenWorldData) {

    fun startSession(event: RaceEventDef): Pair<ActiveEventSession, Pair<Float, Float>> {
        val cps = event.checkpoints
        val startPos = cps.firstOrNull() ?: (0f to 0f)
        val nextPos = cps.getOrNull(1) ?: (startPos.first to startPos.second + 20f)
        val heading = MathUtils.headingFromVector(nextPos.first - startPos.first, nextPos.second - startPos.second)
        val rx = cos(heading)
        val rz = -sin(heading)

        val aiColors = listOf(0xFFE53935L, 0xFF00E5FFL, 0xFFFFB300L, 0xFF76FF03L, 0xFFAA00FFL)
        val aiNames = listOf("K. Takahashi", "M. Vance", "L. Moreau", "S. Lindqvist", "R. Delgado")
        val aiCars = listOf("apex_rs9", "veloce_488_gt", "kuro_gtr35", "toro_hurakan", "britannia_720s")

        val aiList = (0 until event.opponentCount).map { idx ->
            val row = (idx + 1) / 2
            val side = if (idx % 2 == 0) 1f else -1f
            val ax = startPos.first - sin(heading) * (row * 6.5f) + rx * (side * 2.4f)
            val az = startPos.second - cos(heading) * (row * 6.5f) + rz * (side * 2.4f)
            AiRacerState(
                id = idx + 1,
                name = aiNames[idx % aiNames.size],
                vehicleId = aiCars[idx % aiCars.size],
                x = ax,
                y = world.getTerrainHeight(ax, az),
                z = az,
                yawRad = heading,
                speedMs = 0f,
                currentWaypointIdx = 1.coerceAtMost(cps.lastIndex),
                lap = 1,
                totalProgress = -(row * 0.01f),
                colorHex = aiColors[idx % aiColors.size],
                skillFactor = event.difficulty.aiSpeedScale * (0.94f + idx * 0.03f)
            )
        }

        val session = ActiveEventSession(
            event = event,
            countdownSec = if (event.mode == RaceMode.DRIFT || event.mode == RaceMode.TIME_TRIAL) 2.5f else 3.2f,
            totalRacers = event.opponentCount + 1,
            aiRacers = aiList
        )
        return session to startPos
    }

    fun updateSession(
        session: ActiveEventSession,
        player: VehiclePhysicsState,
        playerHasThrottle: Boolean,
        previousBestTimeSec: Float?,
        dt: Float
    ): ActiveEventSession {
        if (session.finished) return session
        val clampedDt = dt.coerceIn(0.001f, 0.05f)

        // Countdown phase
        if (session.countdownSec > 0f) {
            val nextCountdown = (session.countdownSec - clampedDt).coerceAtLeast(0f)
            var reaction = session.reactionTimeSec
            if (session.event.mode == RaceMode.DRAG && nextCountdown <= 0f && playerHasThrottle && reaction == null) {
                reaction = 0.18f
            }
            return session.copy(countdownSec = nextCountdown, reactionTimeSec = reaction)
        }

        val elapsed = session.elapsedSec + clampedDt
        var reaction = session.reactionTimeSec
        if (session.event.mode == RaceMode.DRAG && reaction == null && playerHasThrottle) {
            reaction = elapsed.coerceAtLeast(0.05f)
        }

        // Delivery damage fail check
        if (session.event.category == MissionCategory.DELIVERY && player.damage.overallCondition() < 0.45f) {
            return session.copy(
                elapsedSec = elapsed,
                finished = true,
                won = false,
                failedReason = "Cargo damaged from severe collision!"
            )
        }

        // Time limit failure check for time trials / delivery / highway speed
        if (session.event.mode == RaceMode.TIME_TRIAL && elapsed > session.event.targetTimeSec * 1.45f) {
            return session.copy(
                elapsedSec = elapsed,
                finished = true,
                won = false,
                failedReason = "Time limit expired before reaching finish!"
            )
        }

        val cps = session.event.checkpoints
        var cpIdx = session.checkpointIndex
        var lap = session.currentLap
        val targetCp = cps[cpIdx]
        val distToCp = MathUtils.distXZ(player.x, player.z, targetCp.first, targetCp.second)
        val cpRadius = if (session.event.mode == RaceMode.DRAG) 16f else 22f

        var finished = false
        var won = false
        var failReason: String? = null

        if (distToCp <= cpRadius) {
            if (cpIdx < cps.lastIndex) {
                cpIdx++
            } else if (lap < session.event.laps) {
                lap++
                cpIdx = 0
            } else {
                finished = true
            }
        }

        // Drift scoring
        var driftScore = session.driftScore
        var combo = session.currentDriftCombo
        var streak = session.currentDriftStreak
        if (player.isDrifting) {
            val gain = ((player.driftAngleDeg * 0.45f + player.speedKmh * 0.18f) * combo * clampedDt * 2.5f).toInt()
            streak += gain
            combo = (combo + clampedDt * 0.35f).coerceAtMost(5.0f)
            driftScore += gain
        } else if (streak > 0) {
            combo = (combo - clampedDt * 0.8f).coerceAtLeast(1.0f)
            if (combo <= 1.05f) streak = 0
        }

        val maxSpeed = maxOf(session.maxSpeedReachedKmh, player.speedKmh)

        // Update AI Racers
        val updatedAi = session.aiRacers.map { ai ->
            updateAiRacer(ai, cps, session.event.laps, session.event.mode, clampedDt)
        }

        // Compute Player Position among all racers
        val playerProgress = (lap - 1) * cps.size + cpIdx + (1f - (distToCp / 350f).coerceIn(0f, 0.99f))
        var pos = 1
        for (ai in updatedAi) {
            if (ai.totalProgress > playerProgress) pos++
        }

        var beatBest = false
        if (finished) {
            won = when (session.event.mode) {
                RaceMode.CIRCUIT, RaceMode.STREET, RaceMode.DRAG, RaceMode.OFF_ROAD -> {
                    val speedOk = session.event.targetTopSpeedKmh <= 0f || maxSpeed >= session.event.targetTopSpeedKmh
                    pos == 1 && speedOk
                }
                RaceMode.DRIFT -> driftScore >= session.event.targetDriftScore
                RaceMode.TIME_TRIAL -> elapsed <= session.event.targetTimeSec
            }
            if (!won) {
                failReason = when (session.event.mode) {
                    RaceMode.DRIFT -> "Drift score $driftScore below target ${session.event.targetDriftScore}."
                    RaceMode.TIME_TRIAL -> "Finished in %.1fs (Target %.1fs).".format(elapsed, session.event.targetTimeSec)
                    else -> if (session.event.targetTopSpeedKmh > 0f && maxSpeed < session.event.targetTopSpeedKmh) {
                        "Top speed %.0f km/h missed %.0f km/h target.".format(maxSpeed, session.event.targetTopSpeedKmh)
                    } else {
                        "Finished P$pos. Win 1st place to claim full victory!"
                    }
                }
            }
            if (previousBestTimeSec == null || elapsed < previousBestTimeSec) {
                beatBest = true
            }
        }

        return session.copy(
            elapsedSec = elapsed,
            currentLap = lap,
            checkpointIndex = cpIdx,
            playerPosition = pos,
            driftScore = driftScore,
            currentDriftCombo = combo,
            currentDriftStreak = streak,
            maxSpeedReachedKmh = maxSpeed,
            reactionTimeSec = reaction,
            finished = finished,
            won = won,
            failedReason = failReason,
            personalBestBeat = beatBest,
            aiRacers = updatedAi
        )
    }

    private fun updateAiRacer(
        ai: AiRacerState,
        cps: List<Pair<Float, Float>>,
        totalLaps: Int,
        mode: RaceMode,
        dt: Float
    ): AiRacerState {
        val wp = cps[ai.currentWaypointIdx]
        // Lateral lane offset so AI cars don't stack identically
        val laneOffset = ((ai.id % 3) - 1) * 2.6f
        val dx = (wp.first + laneOffset) - ai.x
        val dz = wp.second - ai.z
        val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
        val desiredYaw = MathUtils.headingFromVector(dx, dz)
        val yawDiff = abs(MathUtils.angleDiffRad(desiredYaw, ai.yawRad))
        val newYaw = MathUtils.lerpAngleRad(ai.yawRad, desiredYaw, (4.2f * dt).coerceIn(0f, 1f))

        val baseTopSpeed = when (mode) {
            RaceMode.DRAG -> 76f
            RaceMode.CIRCUIT -> 56f
            RaceMode.STREET -> 48f
            RaceMode.OFF_ROAD -> 38f
            else -> 42f
        } * ai.skillFactor

        // Corner braking intelligence
        val cornerSlowdown = (1f - (yawDiff / 1.4f) * 0.55f).coerceIn(0.42f, 1.0f)
        val targetSpeed = baseTopSpeed * cornerSlowdown
        val accel = if (ai.speedMs < targetSpeed) 14f else 22f
        val newSpeed = MathUtils.lerp(ai.speedMs, targetSpeed, (accel * dt * 0.28f).coerceIn(0f, 1f))

        val nx = ai.x + sin(newYaw) * newSpeed * dt
        val nz = ai.z + cos(newYaw) * newSpeed * dt
        val ny = world.getTerrainHeight(nx, nz)

        var nextIdx = ai.currentWaypointIdx
        var nextLap = ai.lap
        if (dist < 18f) {
            if (nextIdx < cps.lastIndex) {
                nextIdx++
            } else if (nextLap < totalLaps) {
                nextLap++
                nextIdx = 0
            }
        }
        val prog = (nextLap - 1) * cps.size + nextIdx + (1f - (dist / 350f).coerceIn(0f, 0.99f))
        return ai.copy(
            x = nx,
            y = ny,
            z = nz,
            yawRad = newYaw,
            speedMs = newSpeed,
            currentWaypointIdx = nextIdx,
            lap = nextLap,
            totalProgress = prog
        )
    }
}
