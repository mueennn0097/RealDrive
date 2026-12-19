package com.example.traffic

import com.example.engine.MathUtils
import com.example.world.OpenWorldData
import com.example.world.RegionId
import com.example.world.RoadSegment
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class TrafficLightColor { GREEN, YELLOW, RED }

data class IntersectionSignal(
    val nodeId: String,
    val nsGreen: Boolean,
    val phaseColor: TrafficLightColor,
    val timerSec: Float
)

enum class TrafficVehicleKind(val radius: Float, val maxSpeedMs: Float, val isTruck: Boolean) {
    SEDAN(2.2f, 16.5f, false),
    BUS(3.5f, 13.0f, true),
    TRUCK(3.8f, 14.0f, true),
    MOTORCYCLE(1.3f, 19.5f, false)
}

data class TrafficAgent(
    val id: Int,
    var segmentId: String,
    var forwardAlongSegment: Boolean,
    var progress: Float, // 0..1
    var x: Float,
    var y: Float,
    var z: Float,
    var yawRad: Float,
    var speedMs: Float,
    var braking: Boolean,
    val kind: TrafficVehicleKind,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float
)

data class PedestrianAgent(
    val id: Int,
    val baseX: Float,
    val baseZ: Float,
    var x: Float,
    var y: Float,
    var z: Float,
    var phase: Float,
    val walkRadius: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float
)

class TrafficSystem(private val world: OpenWorldData) {
    val signals = mutableMapOf<String, IntersectionSignal>()
    val vehicles = mutableListOf<TrafficAgent>()
    val pedestrians = mutableListOf<PedestrianAgent>()

    private val trafficPalette = listOf(
        Triple(0.75f, 0.78f, 0.82f),
        Triple(0.18f, 0.22f, 0.28f),
        Triple(0.68f, 0.16f, 0.18f),
        Triple(0.14f, 0.36f, 0.62f),
        Triple(0.84f, 0.62f, 0.16f),
        Triple(0.24f, 0.44f, 0.30f),
        Triple(0.90f, 0.91f, 0.93f)
    )

    init {
        var idx = 0
        for ((id, node) in world.nodes) {
            if (node.hasTrafficLight) {
                signals[id] = IntersectionSignal(
                    nodeId = id,
                    nsGreen = (idx % 2 == 0),
                    phaseColor = TrafficLightColor.GREEN,
                    timerSec = (idx * 3.1f) % 14f
                )
                idx++
            }
        }
        spawnInitialTraffic()
        spawnPedestrians()
    }

    private fun spawnInitialTraffic() {
        val segments = world.segments
        for (i in 0 until 26) {
            val seg = segments[(i * 3) % segments.size]
            val kind = when {
                i % 9 == 0 -> TrafficVehicleKind.BUS
                i % 7 == 0 -> TrafficVehicleKind.TRUCK
                i % 5 == 0 -> TrafficVehicleKind.MOTORCYCLE
                else -> TrafficVehicleKind.SEDAN
            }
            val c = trafficPalette[i % trafficPalette.size]
            val forward = i % 2 == 0
            val prog = ((i * 0.19f) % 0.8f) + 0.1f
            val agent = TrafficAgent(
                id = i + 1,
                segmentId = seg.id,
                forwardAlongSegment = forward,
                progress = prog,
                x = 0f, y = 0f, z = 0f,
                yawRad = 0f,
                speedMs = 10f,
                braking = false,
                kind = kind,
                colorR = c.first,
                colorG = c.second,
                colorB = c.third
            )
            positionAgentOnSegment(agent, seg)
            vehicles.add(agent)
        }
    }

    private fun spawnPedestrians() {
        val sidewalkZones = listOf(
            -42f to 42f, 42f to 42f, -42f to -42f, 42f to -42f,
            -180f to 42f, 180f to 42f, -720f to -30f, -720f to 30f
        )
        sidewalkZones.forEachIndexed { i, (bx, bz) ->
            repeat(2) { j ->
                val pid = i * 2 + j
                pedestrians.add(
                    PedestrianAgent(
                        id = pid,
                        baseX = bx + j * 8f,
                        baseZ = bz + j * 5f,
                        x = bx,
                        y = world.getTerrainHeight(bx, bz),
                        z = bz,
                        phase = pid * 1.1f,
                        walkRadius = 16f,
                        shirtR = if (pid % 2 == 0) 0.2f else 0.8f,
                        shirtG = if (pid % 3 == 0) 0.6f else 0.3f,
                        shirtB = 0.7f
                    )
                )
            }
        }
    }

    fun update(
        dt: Float,
        playerX: Float,
        playerZ: Float,
        timeOfDayHours: Float,
        trafficEnabled: Boolean = true
    ) {
        if (!trafficEnabled) return
        val clampedDt = dt.coerceIn(0.001f, 0.05f)

        // Update intersection traffic lights
        for ((id, sig) in signals) {
            var t = sig.timerSec + clampedDt
            var nsGreen = sig.nsGreen
            val color = when {
                t < 10f -> TrafficLightColor.GREEN
                t < 12.5f -> TrafficLightColor.YELLOW
                else -> {
                    t = 0f
                    nsGreen = !nsGreen
                    TrafficLightColor.GREEN
                }
            }
            signals[id] = sig.copy(nsGreen = nsGreen, phaseColor = color, timerSec = t)
        }

        // Time-of-day + region traffic density cap
        val isRushHour = timeOfDayHours in 7.5f..19.5f
        val playerRegion = world.regionAt(playerX, playerZ)
        val activeCap = when (playerRegion) {
            RegionId.MEGACITY -> if (isRushHour) 26 else 16
            RegionId.COASTAL_HIGHWAY, RegionId.COUNTRYSIDE -> if (isRushHour) 18 else 11
            RegionId.MOTORSPORT_DISTRICT -> 8
            RegionId.MOUNTAIN_REGION, RegionId.DESERT -> 10
        }

        val segMap = world.segments.associateBy { it.id }

        for (idx in vehicles.indices) {
            if (idx >= activeCap) continue
            val v = vehicles[idx]
            val seg = segMap[v.segmentId] ?: continue
            val a = world.nodes[seg.fromId] ?: continue
            val b = world.nodes[seg.toId] ?: continue
            val segLen = MathUtils.distXZ(a.x, a.z, b.x, b.z).coerceAtLeast(10f)

            // Check distance to player; skip heavy physics if very far (> 950m)
            val distToPlayer = MathUtils.distXZ(v.x, v.z, playerX, playerZ)
            if (distToPlayer > 950f) {
                v.progress = (v.progress + (12f * clampedDt / segLen)) % 1f
                positionAgentOnSegment(v, seg)
                continue
            }

            var targetSpeed = minOf(v.kind.maxSpeedMs, seg.speedLimitKmh / 3.6f)
            var mustBrake = false

            // 1. Traffic light check near end of segment
            val destNode = if (v.forwardAlongSegment) b else a
            val sig = signals[destNode.id]
            if (sig != null && v.progress > 0.78f && v.progress < 0.96f) {
                val dx = abs(b.x - a.x)
                val dz = abs(b.z - a.z)
                val movingNS = dz >= dx
                val myGreen = if (movingNS) sig.nsGreen else !sig.nsGreen
                if (!myGreen || sig.phaseColor == TrafficLightColor.YELLOW) {
                    targetSpeed = 0f
                    mustBrake = true
                }
            }

            // 2. Player obstacle avoidance
            val fx = sin(v.yawRad)
            val fz = cos(v.yawRad)
            val toPlayerX = playerX - v.x
            val toPlayerZ = playerZ - v.z
            val forwardDot = toPlayerX * fx + toPlayerZ * fz
            val lateralDot = abs(toPlayerX * fz - toPlayerZ * fx)
            if (forwardDot in 0f..22f && lateralDot < 3.6f) {
                targetSpeed = if (forwardDot < 10f) 0f else targetSpeed * 0.35f
                mustBrake = true
            }

            // 3. Safe following distance behind other traffic vehicles in same direction
            for (other in vehicles) {
                if (other.id == v.id) continue
                val ox = other.x - v.x
                val oz = other.z - v.z
                val fDist = ox * fx + oz * fz
                val lDist = abs(ox * fz - oz * fx)
                if (fDist in 0f..16f && lDist < 2.8f) {
                    targetSpeed = minOf(targetSpeed, if (fDist < 7.5f) 0f else other.speedMs * 0.85f)
                    if (fDist < 10f) mustBrake = true
                }
            }

            // Smooth accel/brake
            val accel = if (v.speedMs < targetSpeed) 5.5f else 11.5f
            v.speedMs = MathUtils.lerp(v.speedMs, targetSpeed, (accel * clampedDt * 0.4f).coerceIn(0f, 1f))
            if (targetSpeed == 0f && v.speedMs < 0.5f) v.speedMs = 0f
            v.braking = mustBrake || v.speedMs < targetSpeed - 1.5f

            val deltaProg = (v.speedMs * clampedDt) / segLen
            v.progress += deltaProg

            if (v.progress >= 1.0f) {
                // Pick next connected road segment at destination intersection
                val nextEdges = world.adjacency[destNode.id].orEmpty()
                    .filter { it.second.id != v.segmentId }
                val chosen = if (nextEdges.isNotEmpty()) {
                    nextEdges[Random.nextInt(nextEdges.size)]
                } else {
                    world.adjacency[destNode.id].orEmpty().firstOrNull()
                }
                if (chosen != null) {
                    val nextSeg = chosen.second
                    v.segmentId = nextSeg.id
                    v.forwardAlongSegment = (nextSeg.fromId == destNode.id)
                    v.progress = 0.02f
                } else {
                    v.progress = 0f
                }
            }

            val updatedSeg = segMap[v.segmentId] ?: seg
            positionAgentOnSegment(v, updatedSeg)
        }

        // Update pedestrians near Megacity / Coastal
        for (p in pedestrians) {
            if (MathUtils.distXZ(p.x, p.z, playerX, playerZ) < 420f) {
                p.phase += clampedDt * 0.85f
                p.x = p.baseX + cos(p.phase) * p.walkRadius
                p.z = p.baseZ + sin(p.phase * 0.7f) * (p.walkRadius * 0.4f)
                p.y = world.getTerrainHeight(p.x, p.z)
            }
        }
    }

    private fun positionAgentOnSegment(v: TrafficAgent, seg: RoadSegment) {
        val a = world.nodes[seg.fromId] ?: return
        val b = world.nodes[seg.toId] ?: return
        val start = if (v.forwardAlongSegment) a else b
        val end = if (v.forwardAlongSegment) b else a

        val dx = end.x - start.x
        val dz = end.z - start.z
        val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1f)
        val ux = dx / len
        val uz = dz / len
        // Right-hand lane offset
        val rx = -uz
        val rz = ux
        val laneOffset = seg.width * 0.24f

        val px = start.x + dx * v.progress + rx * laneOffset
        val pz = start.z + dz * v.progress + rz * laneOffset
        v.x = px
        v.z = pz
        v.y = world.getTerrainHeight(px, pz)
        v.yawRad = MathUtils.headingFromVector(ux, uz)
    }

    fun collisionBoxesNear(x: Float, z: Float, maxDist: Float = 80f): List<Triple<Float, Float, Float>> {
        val out = mutableListOf<Triple<Float, Float, Float>>()
        for (v in vehicles) {
            if (MathUtils.distXZ(v.x, v.z, x, z) <= maxDist) {
                out.add(Triple(v.x, v.z, v.kind.radius))
            }
        }
        return out
    }
}
