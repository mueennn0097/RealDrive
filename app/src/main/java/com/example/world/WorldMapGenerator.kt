package com.example.world

import com.example.engine.MathUtils
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

class OpenWorldData {
    val nodes: Map<String, RoadNode>
    val segments: List<RoadSegment>
    val adjacency: Map<String, List<Pair<String, RoadSegment>>>
    val landmarks: List<WorldLandmark>
    val buildings: List<WorldBuilding>
    val props: List<WorldProp>
    val roadBarriers: List<RoadBarrierPiece>
    val colliders: List<SolidCollider>
    private val colliderGrid: Map<Long, List<SolidCollider>>

    init {
        val nodeList = buildNodes()
        nodes = nodeList.associateBy { it.id }
        segments = buildSegments(nodes)
        val adj = mutableMapOf<String, MutableList<Pair<String, RoadSegment>>>()
        for (seg in segments) {
            adj.getOrPut(seg.fromId) { mutableListOf() }.add(seg.toId to seg)
            if (seg.twoWay) {
                adj.getOrPut(seg.toId) { mutableListOf() }.add(seg.fromId to seg)
            }
        }
        adjacency = adj
        landmarks = buildLandmarks()
        buildings = buildBuildings()
        props = buildProps(segments, nodes)
        roadBarriers = buildRoadBarriers(segments, nodes, adjacency, landmarks)
        colliders = buildColliders(buildings, props, roadBarriers)
        colliderGrid = buildColliderGrid(colliders)
    }

    fun collidersNear(x: Float, z: Float, radius: Float = 35f): List<SolidCollider> {
        val cellSize = 64f
        val minCellX = kotlin.math.floor((x - radius) / cellSize).toInt()
        val maxCellX = kotlin.math.floor((x + radius) / cellSize).toInt()
        val minCellZ = kotlin.math.floor((z - radius) / cellSize).toInt()
        val maxCellZ = kotlin.math.floor((z + radius) / cellSize).toInt()
        val seen = HashSet<String>(24)
        val result = mutableListOf<SolidCollider>()
        for (cx in minCellX..maxCellX) {
            for (cz in minCellZ..maxCellZ) {
                val key = (cx.toLong() shl 32) or (cz.toLong() and 0xFFFFFFFFL)
                val items = colliderGrid[key] ?: continue
                for (item in items) {
                    if (!seen.add(item.id)) continue
                    val dx = item.x - x
                    val dz = item.z - z
                    val maxDim = maxOf(item.halfWidth, item.halfDepth) + radius
                    if (dx * dx + dz * dz <= maxDim * maxDim) {
                        result.add(item)
                    }
                }
            }
        }
        return result
    }

    fun regionAt(x: Float, z: Float): RegionId {
        var best = RegionId.MEGACITY
        var bestDist = Float.MAX_VALUE
        for (r in RegionId.entries) {
            val d = MathUtils.distXZ(x, z, r.centerX, r.centerZ)
            if (d < bestDist) {
                bestDist = d
                best = r
            }
        }
        return best
    }

    fun getTerrainHeight(x: Float, z: Float): Float {
        // Check if on coastal bridge or megacity flyover
        if (x in -120f..120f && abs(z - 220f) < 12f) {
            val ramp = (1f - (abs(x) / 120f)).coerceIn(0f, 1f)
            return ramp * 5.5f
        }
        if (x in -660f..-420f && abs(z + 240f) < 12f) {
            val arch = sin(((x + 660f) / 240f) * Math.PI).toFloat().coerceAtLeast(0f)
            return arch * 6.5f
        }
        // Coastal ocean floor slopes west of x = -980
        if (x < -960f) {
            val depth = ((-960f - x) * 0.035f).coerceIn(0f, 6f)
            return -depth
        }
        // Keep Megacity and Motorsport District mostly level for crisp road alignment
        val cityDist = MathUtils.distXZ(x, z, 0f, 0f)
        val trackDist = MathUtils.distXZ(x, z, 0f, -920f)
        if (cityDist < 420f || trackDist < 420f) {
            return 0f
        }

        var h = 0f
        // Mountain region north (z > 420)
        if (z > 400f) {
            val mFactor = ((z - 400f) / 700f).coerceIn(0f, 1.3f)
            val ridge = sin(x * 0.008f) * cos(z * 0.007f) * 26f + sin((x + z) * 0.015f) * 10f
            h += mFactor * (32f + ridge)
        }
        // Countryside rolling hills east
        if (x > 420f && z > -350f) {
            val cFactor = ((x - 420f) / 600f).coerceIn(0f, 1f)
            h += cFactor * (sin(x * 0.01f) * cos(z * 0.01f) * 7f + 4f)
        }
        // Desert dunes southeast
        if (x > 360f && z < -380f) {
            val dFactor = ((x - 360f) / 500f).coerceIn(0f, 1f)
            h += dFactor * (sin(x * 0.018f + z * 0.012f) * 5.5f + 2.5f)
        }
        // Coastal cliffs near x in -950..-680
        if (x < -680f && x >= -960f) {
            val c = ((-680f - x) / 280f).coerceIn(0f, 1f)
            h += sin(z * 0.011f) * 4f * c + 1.2f * c
        }
        return h
    }

    fun getRoadInfoAt(x: Float, z: Float): RoadSegment? {
        var bestSeg: RoadSegment? = null
        var bestDist = Float.MAX_VALUE
        for (seg in segments) {
            val a = nodes[seg.fromId] ?: continue
            val b = nodes[seg.toId] ?: continue
            val minX = minOf(a.x, b.x) - seg.width
            val maxX = maxOf(a.x, b.x) + seg.width
            val minZ = minOf(a.z, b.z) - seg.width
            val maxZ = maxOf(a.z, b.z) + seg.width
            if (x < minX || x > maxX || z < minZ || z > maxZ) continue
            val (d, _) = MathUtils.distanceToSegmentXZ(x, z, a.x, a.z, b.x, b.z)
            if (d <= seg.width * 0.55f && d < bestDist) {
                bestDist = d
                bestSeg = seg
            }
        }
        return bestSeg
    }

    fun getRoadContact(x: Float, z: Float, isRaining: Boolean): RoadContactResult {
        if (x < -960f) {
            return RoadContactResult(
                surface = SurfaceType.SAND,
                isOnRoad = false,
                isNearEdge = false,
                distToEdgeMeters = 0f,
                nearestRoadSegment = null,
                isWater = true
            )
        }

        var nearestSeg: RoadSegment? = null
        var minCenterDist = Float.MAX_VALUE
        var distToEdge = -50f

        for (seg in segments) {
            val a = nodes[seg.fromId] ?: continue
            val b = nodes[seg.toId] ?: continue
            val minX = minOf(a.x, b.x) - seg.width * 1.5f
            val maxX = maxOf(a.x, b.x) + seg.width * 1.5f
            val minZ = minOf(a.z, b.z) - seg.width * 1.5f
            val maxZ = maxOf(a.z, b.z) + seg.width * 1.5f
            if (x < minX || x > maxX || z < minZ || z > maxZ) continue
            val (d, _) = MathUtils.distanceToSegmentXZ(x, z, a.x, a.z, b.x, b.z)
            if (d < minCenterDist) {
                minCenterDist = d
                nearestSeg = seg
                distToEdge = (seg.width * 0.5f) - d
            }
        }

        if (nearestSeg != null && minCenterDist <= nearestSeg.width * 0.56f) {
            val halfW = nearestSeg.width * 0.5f
            val isLane = minCenterDist <= halfW * 0.84f
            val isShoulder = !isLane && minCenterDist <= halfW
            val isKerb = minCenterDist > halfW && minCenterDist <= nearestSeg.width * 0.56f
            val surf = when {
                isLane -> if (isRaining && nearestSeg.surface == SurfaceType.ASPHALT) SurfaceType.WET_ASPHALT else nearestSeg.surface
                isShoulder -> if (nearestSeg.region == RegionId.MEGACITY) SurfaceType.SIDEWALK else SurfaceType.GRAVEL
                else -> SurfaceType.SIDEWALK
            }
            return RoadContactResult(
                surface = surf,
                isOnRoad = isLane,
                isNearEdge = isShoulder || isKerb || (distToEdge < 1.0f),
                distToEdgeMeters = distToEdge,
                nearestRoadSegment = nearestSeg,
                isWater = false
            )
        }

        val region = regionAt(x, z)
        val offroadSurface = when (region) {
            RegionId.MEGACITY -> SurfaceType.GRASS
            RegionId.MOTORSPORT_DISTRICT -> SurfaceType.GRAVEL
            RegionId.COASTAL_HIGHWAY -> if (x < -860f) SurfaceType.SAND else SurfaceType.GRASS
            RegionId.DESERT -> SurfaceType.SAND
            RegionId.MOUNTAIN_REGION -> if (isRaining) SurfaceType.MUD else SurfaceType.DIRT
            RegionId.COUNTRYSIDE -> if (isRaining) SurfaceType.MUD else SurfaceType.GRASS
        }

        return RoadContactResult(
            surface = offroadSurface,
            isOnRoad = false,
            isNearEdge = false,
            distToEdgeMeters = distToEdge.coerceAtMost(0f),
            nearestRoadSegment = nearestSeg,
            isWater = false
        )
    }

    fun getSurfaceAt(x: Float, z: Float, isRaining: Boolean): SurfaceType {
        return getRoadContact(x, z, isRaining).surface
    }

    fun nearestNode(x: Float, z: Float): RoadNode {
        var best = nodes.values.first()
        var bestD = Float.MAX_VALUE
        for (n in nodes.values) {
            val d = MathUtils.distXZ(x, z, n.x, n.z)
            if (d < bestD) {
                bestD = d
                best = n
            }
        }
        return best
    }

    fun calculateRoute(fromX: Float, fromZ: Float, toX: Float, toZ: Float, destName: String): GpsRoute {
        val start = nearestNode(fromX, fromZ)
        val goal = nearestNode(toX, toZ)
        if (start.id == goal.id) {
            val d = MathUtils.distXZ(fromX, fromZ, toX, toZ)
            return GpsRoute(
                nodeIds = listOf(start.id),
                waypoints = listOf(start.x to start.z, toX to toZ),
                totalDistanceMeters = d,
                estimatedMinutes = (d / 18f) / 60f,
                destinationName = destName
            )
        }

        val dist = mutableMapOf<String, Float>().withDefault { Float.MAX_VALUE }
        val prev = mutableMapOf<String, String>()
        val pq = PriorityQueue<Pair<String, Float>>(compareBy { it.second })
        dist[start.id] = 0f
        pq.add(start.id to 0f)

        while (pq.isNotEmpty()) {
            val (currId, currCost) = pq.poll() ?: break
            if (currId == goal.id) break
            if (currCost > dist.getValue(currId)) continue
            val currNode = nodes[currId] ?: continue
            for ((nextId, seg) in adjacency[currId].orEmpty()) {
                val nextNode = nodes[nextId] ?: continue
                val edgeLen = MathUtils.distXZ(currNode.x, currNode.z, nextNode.x, nextNode.z)
                val speedBias = 100f / seg.speedLimitKmh.coerceAtLeast(30)
                val newCost = currCost + edgeLen * speedBias
                if (newCost < dist.getValue(nextId)) {
                    dist[nextId] = newCost
                    prev[nextId] = currId
                    pq.add(nextId to newCost)
                }
            }
        }

        val pathIds = mutableListOf<String>()
        var step: String? = goal.id
        while (step != null) {
            pathIds.add(step)
            step = prev[step]
        }
        pathIds.reverse()
        if (pathIds.firstOrNull() != start.id) {
            val d = MathUtils.distXZ(fromX, fromZ, toX, toZ)
            return GpsRoute(listOf(start.id, goal.id), listOf(start.x to start.z, toX to toZ), d, (d / 18f) / 60f, destName)
        }

        val waypoints = pathIds.mapNotNull { id -> nodes[id]?.let { it.x to it.z } }.toMutableList()
        waypoints.add(toX to toZ)
        var totalMeters = 0f
        for (i in 0 until waypoints.size - 1) {
            totalMeters += MathUtils.distXZ(waypoints[i].first, waypoints[i].second, waypoints[i + 1].first, waypoints[i + 1].second)
        }
        return GpsRoute(
            nodeIds = pathIds,
            waypoints = waypoints,
            totalDistanceMeters = totalMeters,
            estimatedMinutes = (totalMeters / 20f) / 60f,
            destinationName = destName
        )
    }

    private fun buildNodes(): List<RoadNode> = listOf(
        // Megacity grid
        RoadNode("mc_c", 0f, 0f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_n", 0f, 220f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_s", 0f, -220f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_e", 220f, 0f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_w", -220f, 0f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_ne", 220f, 220f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_nw", -220f, 220f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_se", 220f, -220f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_sw", -220f, -220f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_outer_n", 0f, 400f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_outer_s", 0f, -420f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_outer_e", 420f, 0f, hasTrafficLight = true, region = RegionId.MEGACITY),
        RoadNode("mc_outer_w", -420f, 0f, hasTrafficLight = true, region = RegionId.MEGACITY),

        // Coastal Highway (west)
        RoadNode("ch_bridge_e", -420f, -240f, region = RegionId.COASTAL_HIGHWAY),
        RoadNode("ch_bridge_w", -660f, -240f, region = RegionId.COASTAL_HIGHWAY),
        RoadNode("ch_south", -780f, -580f, region = RegionId.COASTAL_HIGHWAY),
        RoadNode("ch_town", -760f, 0f, hasTrafficLight = true, region = RegionId.COASTAL_HIGHWAY),
        RoadNode("ch_north", -780f, 520f, region = RegionId.COASTAL_HIGHWAY),
        RoadNode("ch_lighthouse", -880f, 760f, region = RegionId.COASTAL_HIGHWAY),

        // Mountain Region (north)
        RoadNode("mt_base", 0f, 620f, region = RegionId.MOUNTAIN_REGION),
        RoadNode("mt_turn1", -240f, 820f, region = RegionId.MOUNTAIN_REGION),
        RoadNode("mt_village", 160f, 920f, hasTrafficLight = true, region = RegionId.MOUNTAIN_REGION),
        RoadNode("mt_summit", -60f, 1240f, region = RegionId.MOUNTAIN_REGION),
        RoadNode("mt_east", 480f, 940f, region = RegionId.MOUNTAIN_REGION),

        // Countryside (east)
        RoadNode("cs_west", 620f, 0f, region = RegionId.COUNTRYSIDE),
        RoadNode("cs_village", 820f, 220f, hasTrafficLight = true, region = RegionId.COUNTRYSIDE),
        RoadNode("cs_farm", 1120f, 40f, region = RegionId.COUNTRYSIDE),
        RoadNode("cs_north", 820f, 580f, region = RegionId.COUNTRYSIDE),
        RoadNode("cs_south", 680f, -340f, region = RegionId.COUNTRYSIDE),

        // Desert (southeast)
        RoadNode("ds_entry", 620f, -640f, region = RegionId.DESERT),
        RoadNode("ds_depot", 860f, -840f, region = RegionId.DESERT),
        RoadNode("ds_canyon", 1180f, -720f, region = RegionId.DESERT),
        RoadNode("ds_south", 920f, -1240f, region = RegionId.DESERT),
        RoadNode("ds_west", 420f, -940f, region = RegionId.DESERT),

        // Motorsport District (south)
        RoadNode("ms_paddock", 0f, -640f, region = RegionId.MOTORSPORT_DISTRICT),
        RoadNode("ms_t1", -260f, -740f, region = RegionId.MOTORSPORT_DISTRICT),
        RoadNode("ms_t2", -280f, -1120f, region = RegionId.MOTORSPORT_DISTRICT),
        RoadNode("ms_t3", 260f, -1140f, region = RegionId.MOTORSPORT_DISTRICT),
        RoadNode("ms_t4", 280f, -740f, region = RegionId.MOTORSPORT_DISTRICT),
        RoadNode("ms_drag_end", 0f, -1280f, region = RegionId.MOTORSPORT_DISTRICT)
    )

    private fun buildSegments(n: Map<String, RoadNode>): List<RoadSegment> = listOf(
        // Megacity downtown grid & avenues
        RoadSegment("r_mc_1", "mc_w", "mc_c", 18f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_2", "mc_c", "mc_e", 18f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_3", "mc_s", "mc_c", 18f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_4", "mc_c", "mc_n", 18f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_5", "mc_nw", "mc_n", 18f, SurfaceType.ASPHALT, 70, RegionId.MEGACITY, isBridge = true),
        RoadSegment("r_mc_6", "mc_n", "mc_ne", 18f, SurfaceType.ASPHALT, 70, RegionId.MEGACITY, isBridge = true),
        RoadSegment("r_mc_7", "mc_sw", "mc_s", 16f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_8", "mc_s", "mc_se", 16f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_9", "mc_sw", "mc_w", 16f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_10", "mc_w", "mc_nw", 16f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_11", "mc_se", "mc_e", 16f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_12", "mc_e", "mc_ne", 16f, SurfaceType.ASPHALT, 60, RegionId.MEGACITY),
        RoadSegment("r_mc_13", "mc_n", "mc_outer_n", 20f, SurfaceType.ASPHALT, 90, RegionId.MEGACITY),
        RoadSegment("r_mc_14", "mc_s", "mc_outer_s", 20f, SurfaceType.ASPHALT, 90, RegionId.MEGACITY),
        RoadSegment("r_mc_15", "mc_e", "mc_outer_e", 20f, SurfaceType.ASPHALT, 90, RegionId.MEGACITY),
        RoadSegment("r_mc_16", "mc_w", "mc_outer_w", 20f, SurfaceType.ASPHALT, 90, RegionId.MEGACITY),
        RoadSegment("r_mc_17", "mc_sw", "ch_bridge_e", 16f, SurfaceType.ASPHALT, 80, RegionId.MEGACITY),

        // Coastal Highway
        RoadSegment("r_ch_1", "ch_bridge_e", "ch_bridge_w", 16f, SurfaceType.CONCRETE, 90, RegionId.COASTAL_HIGHWAY, isBridge = true),
        RoadSegment("r_ch_2", "mc_outer_w", "ch_town", 18f, SurfaceType.ASPHALT, 100, RegionId.COASTAL_HIGHWAY),
        RoadSegment("r_ch_3", "ch_bridge_w", "ch_town", 16f, SurfaceType.ASPHALT, 100, RegionId.COASTAL_HIGHWAY),
        RoadSegment("r_ch_4", "ch_bridge_w", "ch_south", 16f, SurfaceType.ASPHALT, 110, RegionId.COASTAL_HIGHWAY),
        RoadSegment("r_ch_5", "ch_town", "ch_north", 16f, SurfaceType.ASPHALT, 110, RegionId.COASTAL_HIGHWAY),
        RoadSegment("r_ch_6", "ch_north", "ch_lighthouse", 13f, SurfaceType.GRAVEL, 60, RegionId.COASTAL_HIGHWAY, hasStreetlights = false),
        RoadSegment("r_ch_7", "ch_south", "ms_t1", 16f, SurfaceType.ASPHALT, 110, RegionId.COASTAL_HIGHWAY),

        // Mountain Region
        RoadSegment("r_mt_1", "mc_outer_n", "mt_base", 18f, SurfaceType.ASPHALT, 90, RegionId.MOUNTAIN_REGION, isTunnel = true),
        RoadSegment("r_mt_2", "mt_base", "mt_turn1", 14f, SurfaceType.ASPHALT, 70, RegionId.MOUNTAIN_REGION, hasStreetlights = false),
        RoadSegment("r_mt_3", "mt_turn1", "mt_summit", 13f, SurfaceType.ASPHALT, 65, RegionId.MOUNTAIN_REGION, hasStreetlights = false),
        RoadSegment("r_mt_4", "mt_base", "mt_village", 14f, SurfaceType.ASPHALT, 75, RegionId.MOUNTAIN_REGION),
        RoadSegment("r_mt_5", "mt_village", "mt_summit", 13f, SurfaceType.ASPHALT, 65, RegionId.MOUNTAIN_REGION, hasStreetlights = false),
        RoadSegment("r_mt_6", "mt_village", "mt_east", 13f, SurfaceType.GRAVEL, 60, RegionId.MOUNTAIN_REGION, hasStreetlights = false),
        RoadSegment("r_mt_7", "ch_north", "mt_turn1", 14f, SurfaceType.ASPHALT, 80, RegionId.MOUNTAIN_REGION, hasStreetlights = false),

        // Countryside
        RoadSegment("r_cs_1", "mc_outer_e", "cs_west", 18f, SurfaceType.ASPHALT, 100, RegionId.COUNTRYSIDE),
        RoadSegment("r_cs_2", "cs_west", "cs_village", 14f, SurfaceType.ASPHALT, 70, RegionId.COUNTRYSIDE),
        RoadSegment("r_cs_3", "cs_village", "cs_farm", 12f, SurfaceType.GRAVEL, 60, RegionId.COUNTRYSIDE, hasStreetlights = false),
        RoadSegment("r_cs_4", "cs_village", "cs_north", 13f, SurfaceType.ASPHALT, 75, RegionId.COUNTRYSIDE, hasStreetlights = false),
        RoadSegment("r_cs_5", "cs_north", "mt_east", 13f, SurfaceType.ASPHALT, 80, RegionId.COUNTRYSIDE, hasStreetlights = false),
        RoadSegment("r_cs_6", "cs_west", "cs_south", 15f, SurfaceType.ASPHALT, 90, RegionId.COUNTRYSIDE),

        // Desert
        RoadSegment("r_ds_1", "cs_south", "ds_entry", 16f, SurfaceType.ASPHALT, 120, RegionId.DESERT, hasStreetlights = false),
        RoadSegment("r_ds_2", "ds_entry", "ds_depot", 16f, SurfaceType.ASPHALT, 130, RegionId.DESERT),
        RoadSegment("r_ds_3", "ds_depot", "ds_canyon", 14f, SurfaceType.SAND, 80, RegionId.DESERT, hasStreetlights = false),
        RoadSegment("r_ds_4", "ds_depot", "ds_south", 16f, SurfaceType.ASPHALT, 140, RegionId.DESERT, hasStreetlights = false),
        RoadSegment("r_ds_5", "ds_depot", "ds_west", 16f, SurfaceType.ASPHALT, 120, RegionId.DESERT, hasStreetlights = false),
        RoadSegment("r_ds_6", "ds_west", "ms_t4", 16f, SurfaceType.ASPHALT, 110, RegionId.DESERT),

        // Motorsport District
        RoadSegment("r_ms_1", "mc_outer_s", "ms_paddock", 22f, SurfaceType.ASPHALT, 120, RegionId.MOTORSPORT_DISTRICT),
        RoadSegment("r_ms_2", "ms_paddock", "ms_t1", 20f, SurfaceType.ASPHALT, 240, RegionId.MOTORSPORT_DISTRICT),
        RoadSegment("r_ms_3", "ms_t1", "ms_t2", 20f, SurfaceType.ASPHALT, 240, RegionId.MOTORSPORT_DISTRICT),
        RoadSegment("r_ms_4", "ms_t2", "ms_t3", 20f, SurfaceType.ASPHALT, 240, RegionId.MOTORSPORT_DISTRICT),
        RoadSegment("r_ms_5", "ms_t3", "ms_t4", 20f, SurfaceType.ASPHALT, 240, RegionId.MOTORSPORT_DISTRICT),
        RoadSegment("r_ms_6", "ms_t4", "ms_paddock", 20f, SurfaceType.ASPHALT, 240, RegionId.MOTORSPORT_DISTRICT),
        RoadSegment("r_ms_7", "ms_paddock", "ms_drag_end", 22f, SurfaceType.CONCRETE, 320, RegionId.MOTORSPORT_DISTRICT)
    ).also {
        // Validate every endpoint exists
        for (s in it) {
            require(n.containsKey(s.fromId) && n.containsKey(s.toId)) { "Missing node for ${s.id}" }
        }
    }

    private fun buildLandmarks(): List<WorldLandmark> = listOf(
        WorldLandmark("lm_mc_garage", "Central Auto Garage", LandmarkType.GARAGE, RegionId.MEGACITY, -35f, 30f),
        WorldLandmark("lm_mc_fuel", "Metro Energy Station", LandmarkType.FUEL_STATION, RegionId.MEGACITY, 185f, -35f),
        WorldLandmark("lm_mc_repair", "Apex Service Bay", LandmarkType.REPAIR_SERVICE, RegionId.MEGACITY, -185f, 180f),
        WorldLandmark("lm_mc_parking", "Skyline Underground Plaza", LandmarkType.PARKING, RegionId.MEGACITY, 175f, 180f),
        WorldLandmark("lm_mc_race", "Downtown Street Sprint", LandmarkType.RACE_HUB, RegionId.MEGACITY, 0f, -200f),

        WorldLandmark("lm_ch_fuel", "Pacific Coast Fuel", LandmarkType.FUEL_STATION, RegionId.COASTAL_HIGHWAY, -730f, -35f),
        WorldLandmark("lm_ch_view", "Ocean Cliff Lighthouse", LandmarkType.VIEWPOINT, RegionId.COASTAL_HIGHWAY, -880f, 760f),
        WorldLandmark("lm_ch_race", "Coastal Highway Run", LandmarkType.RACE_HUB, RegionId.COASTAL_HIGHWAY, -760f, -400f),

        WorldLandmark("lm_mt_repair", "Alpine Pit Workshop", LandmarkType.REPAIR_SERVICE, RegionId.MOUNTAIN_REGION, 160f, 900f),
        WorldLandmark("lm_mt_race", "Touge Summit Drift", LandmarkType.RACE_HUB, RegionId.MOUNTAIN_REGION, -120f, 980f),
        WorldLandmark("lm_mt_view", "Eagle Peak Overlook", LandmarkType.VIEWPOINT, RegionId.MOUNTAIN_REGION, -60f, 1240f),

        WorldLandmark("lm_cs_fuel", "Valley Farm Depot", LandmarkType.FUEL_STATION, RegionId.COUNTRYSIDE, 800f, 200f),
        WorldLandmark("lm_cs_race", "Countryside Rally Cross", LandmarkType.RACE_HUB, RegionId.COUNTRYSIDE, 1080f, 60f),

        WorldLandmark("lm_ds_fuel", "Redline Oasis Fuel", LandmarkType.FUEL_STATION, RegionId.DESERT, 840f, -820f),
        WorldLandmark("lm_ds_repair", "Outpost Off-Road Service", LandmarkType.REPAIR_SERVICE, RegionId.DESERT, 890f, -860f),
        WorldLandmark("lm_ds_race", "Dune Baja Sprint", LandmarkType.RACE_HUB, RegionId.DESERT, 1140f, -740f),

        WorldLandmark("lm_ms_garage", "Motorsport Pit Paddock", LandmarkType.GARAGE, RegionId.MOTORSPORT_DISTRICT, 35f, -660f),
        WorldLandmark("lm_ms_fuel", "Race Fuel & Tires", LandmarkType.FUEL_STATION, RegionId.MOTORSPORT_DISTRICT, -35f, -660f),
        WorldLandmark("lm_ms_circuit", "RealDrive GP Circuit", LandmarkType.RACE_HUB, RegionId.MOTORSPORT_DISTRICT, 0f, -740f),
        WorldLandmark("lm_ms_drag", "Quarter-Mile Drag Strip", LandmarkType.RACE_HUB, RegionId.MOTORSPORT_DISTRICT, 0f, -960f)
    )

    private fun buildBuildings(): List<WorldBuilding> {
        val list = mutableListOf<WorldBuilding>()
        // Megacity skyscrapers & city blocks placed carefully inside grid quadrants (never blocking roads!)
        val blockCenters = listOf(
            -110f to 110f, 110f to 110f, -110f to -110f, 110f to -110f,
            -320f to 110f, 320f to 110f, -320f to -110f, 320f to -110f,
            -110f to 310f, 110f to 310f, -110f to -310f, 110f to -310f
        )
        blockCenters.forEachIndexed { idx, (bx, bz) ->
            val h1 = 42f + (idx % 4) * 22f
            val h2 = 24f + ((idx + 2) % 3) * 14f
            list += WorldBuilding("b_mc_a_$idx", bx - 28f, 0f, bz - 22f, 34f, h1, 34f, 0f, BuildingStyle.SKYSCRAPER_GLASS, RegionId.MEGACITY)
            list += WorldBuilding("b_mc_b_$idx", bx + 28f, 0f, bz + 20f, 30f, h2, 28f, 0f, BuildingStyle.HIGHRISE_APARTMENT, RegionId.MEGACITY)
            if (idx % 3 == 0) {
                list += WorldBuilding("b_mc_c_$idx", bx + 26f, 0f, bz - 26f, 26f, 11f, 24f, 0f, BuildingStyle.COMMERCIAL_PLAZA, RegionId.MEGACITY)
            }
        }
        // Underground parking entrance deck & billboards
        list += WorldBuilding("b_mc_park", 175f, 0f, 180f, 36f, 9f, 30f, 0f, BuildingStyle.PARKING_DECK, RegionId.MEGACITY)
        list += WorldBuilding("b_bill_1", 26f, 0f, -180f, 14f, 10f, 2f, 20f, BuildingStyle.BILLBOARD, RegionId.MEGACITY)
        list += WorldBuilding("b_bill_2", -26f, 0f, 180f, 14f, 10f, 2f, -20f, BuildingStyle.BILLBOARD, RegionId.MEGACITY)

        // Fuel Canopies & Repair Garages at Landmarks
        for (lm in landmarks) {
            val y = getTerrainHeight(lm.x, lm.z)
            when (lm.type) {
                LandmarkType.FUEL_STATION -> list += WorldBuilding("b_${lm.id}", lm.x, y, lm.z, 18f, 6.5f, 12f, 0f, BuildingStyle.FUEL_CANOPY, lm.region)
                LandmarkType.GARAGE, LandmarkType.REPAIR_SERVICE -> list += WorldBuilding("b_${lm.id}", lm.x, y, lm.z, 20f, 8.5f, 16f, 0f, BuildingStyle.REPAIR_GARAGE, lm.region)
                else -> {}
            }
        }

        // Coastal Villas
        for (i in 0..6) {
            val z = -420f + i * 140f
            val x = -705f
            list += WorldBuilding("b_cv_$i", x, getTerrainHeight(x, z), z, 18f, 9f, 16f, 0f, BuildingStyle.COASTAL_VILLA, RegionId.COASTAL_HIGHWAY)
        }

        // Mountain Village Chalets
        for (i in 0..4) {
            val x = 120f + (i % 3) * 38f
            val z = 885f + (i / 3) * 42f
            list += WorldBuilding("b_mv_$i", x, getTerrainHeight(x, z), z, 15f, 8f, 14f, 15f * i, BuildingStyle.MOUNTAIN_CHALET, RegionId.MOUNTAIN_REGION)
        }

        // Countryside Barns
        list += WorldBuilding("b_cs_1", 1070f, getTerrainHeight(1070f, 80f), 80f, 22f, 11f, 16f, 10f, BuildingStyle.FARM_BARN, RegionId.COUNTRYSIDE)
        list += WorldBuilding("b_cs_2", 770f, getTerrainHeight(770f, 260f), 260f, 16f, 8f, 14f, -15f, BuildingStyle.FARM_BARN, RegionId.COUNTRYSIDE)

        // Desert Industrial Refinery
        list += WorldBuilding("b_ds_1", 930f, getTerrainHeight(930f, -890f), -890f, 28f, 16f, 24f, 0f, BuildingStyle.DESERT_INDUSTRIAL, RegionId.DESERT)
        list += WorldBuilding("b_ds_2", 970f, getTerrainHeight(970f, -840f), -840f, 18f, 22f, 18f, 0f, BuildingStyle.DESERT_INDUSTRIAL, RegionId.DESERT)

        // Motorsport Grandstands
        list += WorldBuilding("b_ms_gs1", -60f, 0f, -685f, 70f, 14f, 18f, 0f, BuildingStyle.PIT_GRANDSTAND, RegionId.MOTORSPORT_DISTRICT)
        list += WorldBuilding("b_ms_gs2", 60f, 0f, -1180f, 70f, 14f, 18f, 0f, BuildingStyle.PIT_GRANDSTAND, RegionId.MOTORSPORT_DISTRICT)
        return list
    }

    private fun buildProps(segments: List<RoadSegment>, nodes: Map<String, RoadNode>): List<WorldProp> {
        val props = mutableListOf<WorldProp>()

        // 1. Mountain pine forests
        for (i in 0 until 45) {
            val angle = i * 0.72f
            val rx = -400f + ((i * 73) % 920)
            val rz = 560f + ((i * 107) % 720)
            if (getRoadInfoAt(rx, rz) == null) {
                props += WorldProp(rx, rz, if (i % 5 == 0) PropKind.ROCK_FORMATION else PropKind.PINE_TREE, 0.9f + (i % 4) * 0.25f, angle * 30f)
            }
        }

        // 2. Coastal palm trees & lighthouse
        props += WorldProp(-900f, 780f, PropKind.LIGHTHOUSE, 1.5f, 0f)
        for (i in 0 until 24) {
            val pz = -560f + i * 52f
            val px = -835f - ((i % 3) * 18f)
            if (getRoadInfoAt(px, pz) == null) {
                props += WorldProp(px, pz, PropKind.PALM_TREE, 1.0f + (i % 3) * 0.15f, (i * 41f) % 360f)
            }
        }

        // 3. Countryside oak trees
        for (i in 0 until 28) {
            val ox = 560f + ((i * 97) % 680)
            val oz = -240f + ((i * 113) % 780)
            if (getRoadInfoAt(ox, oz) == null) {
                props += WorldProp(ox, oz, PropKind.OAK_TREE, 0.9f + (i % 3) * 0.2f, (i * 25f) % 360f)
            }
        }

        // 4. Desert rocks & cacti
        for (i in 0 until 24) {
            val dx = 520f + ((i * 89) % 720)
            val dz = -1260f + ((i * 101) % 740)
            if (getRoadInfoAt(dx, dz) == null) {
                props += WorldProp(dx, dz, if (i % 2 == 0) PropKind.ROCK_FORMATION else PropKind.DESERT_CACTUS, 1.0f + (i % 3) * 0.25f, (i * 55f) % 360f)
            }
        }

        // 5. Roadside Trees, Gardens, Lawns, Planters, and Barriers along Road Segments
        for ((segIdx, seg) in segments.withIndex()) {
            val a = nodes[seg.fromId] ?: continue
            val b = nodes[seg.toId] ?: continue
            val dx = b.x - a.x
            val dz = b.z - a.z
            val len = sqrt(dx * dx + dz * dz)
            if (len < 16f) continue
            val nx = -dz / len
            val nz = dx / len
            val halfW = seg.width * 0.5f

            val stepDist = when (seg.region) {
                RegionId.MEGACITY -> 28f
                RegionId.COASTAL_HIGHWAY -> 32f
                RegionId.MOTORSPORT_DISTRICT -> 22f
                RegionId.COUNTRYSIDE -> 36f
                RegionId.MOUNTAIN_REGION -> 30f
                RegionId.DESERT -> 45f
            }
            val steps = (len / stepDist).toInt().coerceAtLeast(1)
            for (step in 1..steps) {
                val t = (step.toFloat() / (steps + 1).toFloat()).coerceIn(0.12f, 0.88f)
                val cx = a.x + dx * t
                val cz = a.z + dz * t

                // Left and right roadside offsets placed neatly outside continuous road barriers
                val leftDist = halfW + 3.2f
                val rightDist = halfW + 3.2f
                val lx = cx + nx * leftDist
                val lz = cz + nz * leftDist
                val rx = cx - nx * rightDist
                val rz = cz - nz * rightDist

                val headingDeg = MathUtils.headingFromVector(dx, dz) * 57.29578f

                when (seg.region) {
                    RegionId.MEGACITY -> {
                        if (seg.width >= 15f) {
                            if ((step + segIdx) % 3 == 0) {
                                props += WorldProp(lx, lz, PropKind.AVENUE_CYPRESS, 1.0f + (step % 2) * 0.15f, 0f)
                                props += WorldProp(rx, rz, PropKind.AVENUE_CYPRESS, 0.95f + (step % 3) * 0.1f, 180f)
                            } else if ((step + segIdx) % 3 == 1) {
                                props += WorldProp(lx, lz, PropKind.GARDEN_PLANTER, 1.0f, headingDeg)
                                props += WorldProp(rx, rz, PropKind.FLOWER_BED, 1.1f, 0f)
                            } else {
                                props += WorldProp(lx, lz, PropKind.ROADSIDE_SHRUB, 0.9f + (step % 2) * 0.2f, (step * 37f) % 360f)
                                props += WorldProp(rx, rz, PropKind.GARDEN_PLANTER, 1.0f, headingDeg)
                            }
                        } else {
                            if ((step + segIdx) % 2 == 0) {
                                props += WorldProp(lx, lz, PropKind.FLOWERING_CHERRY, 0.95f, (step * 45f) % 360f)
                            } else {
                                props += WorldProp(rx, rz, PropKind.ROADSIDE_MAPLE, 0.9f, (step * 55f) % 360f)
                            }
                        }
                    }
                    RegionId.COASTAL_HIGHWAY -> {
                        if (lx < -700f || rx < -700f) {
                            props += WorldProp(rx, rz, if (step % 2 == 0) PropKind.PALM_TREE else PropKind.ROADSIDE_SHRUB, 1.0f, 0f)
                        } else {
                            props += WorldProp(lx, lz, PropKind.PALM_TREE, 1.05f, (step * 30f) % 360f)
                            props += WorldProp(rx, rz, PropKind.FLOWER_BED, 1.0f, 0f)
                        }
                    }
                    RegionId.COUNTRYSIDE -> {
                        if (step % 2 == 0) {
                            props += WorldProp(lx, lz, PropKind.ROADSIDE_MAPLE, 1.0f + (step % 3) * 0.15f, (step * 47f) % 360f)
                            props += WorldProp(rx, rz, PropKind.ROADSIDE_SHRUB, 1.1f, (step * 61f) % 360f)
                        } else {
                            props += WorldProp(lx, lz, PropKind.FLOWER_BED, 1.0f, 0f)
                            props += WorldProp(rx, rz, PropKind.ROADSIDE_MAPLE, 0.9f, (step * 53f) % 360f)
                        }
                    }
                    RegionId.MOTORSPORT_DISTRICT -> {
                        // Continuous trackside concrete & guardrail barriers are generated in buildRoadBarriers()
                    }
                    RegionId.MOUNTAIN_REGION -> {
                        if (step % 2 == 0) {
                            props += WorldProp(rx, rz, PropKind.PINE_TREE, 1.0f, (step * 39f) % 360f)
                        }
                    }
                    RegionId.DESERT -> {
                        if (step % 2 == 0) {
                            props += WorldProp(lx, lz, PropKind.DESERT_CACTUS, 1.1f, (step * 73f) % 360f)
                        } else {
                            props += WorldProp(rx, rz, PropKind.ROCK_FORMATION, 0.85f, (step * 59f) % 360f)
                        }
                    }
                }
            }
        }
        return props
    }

    private fun buildRoadBarriers(
        segments: List<RoadSegment>,
        nodes: Map<String, RoadNode>,
        adjacency: Map<String, List<Pair<String, RoadSegment>>>,
        landmarks: List<WorldLandmark>
    ): List<RoadBarrierPiece> {
        val result = mutableListOf<RoadBarrierPiece>()
        val wallHalfThickness = 0.65f
        val serviceTypes = setOf(
            LandmarkType.FUEL_STATION,
            LandmarkType.GARAGE,
            LandmarkType.REPAIR_SERVICE,
            LandmarkType.PARKING
        )
        val serviceLandmarks = landmarks.filter { it.type in serviceTypes }

        for (seg in segments) {
            val a = nodes[seg.fromId] ?: continue
            val b = nodes[seg.toId] ?: continue
            val dx = b.x - a.x
            val dz = b.z - a.z
            val len = sqrt(dx * dx + dz * dz)
            if (len < 6f) continue

            val ux = dx / len
            val uz = dz / len
            val rx = uz
            val rz = -ux
            val yawRad = MathUtils.headingFromVector(ux, uz)
            val halfW = seg.width * 0.5f
            val latOffset = halfW + wallHalfThickness + 0.55f
            val isConcrete = seg.region == RegionId.MEGACITY ||
                seg.region == RegionId.MOTORSPORT_DISTRICT ||
                seg.isBridge ||
                seg.isTunnel

            val degA = adjacency[seg.fromId]?.size ?: 1
            val degB = adjacency[seg.toId]?.size ?: 1
            val startS = if (degA == 1) -1.2f else 0f
            val endS = if (degB == 1) len + 1.2f else len
            val sampleStep = 2.0f

            for ((sideIdx, side) in listOf(-1f, 1f).withIndex()) {
                val baseX = a.x + rx * (side * latOffset)
                val baseZ = a.z + rz * (side * latOffset)

                var spanStart: Float? = null
                var lastValidS = startS
                var spanIdx = 0

                fun flushSpan(s0: Float, s1: Float) {
                    val spanLen = s1 - s0
                    if (spanLen < 2.2f) return
                    val maxChunkLen = 16.0f
                    val chunkCount = kotlin.math.ceil((spanLen / maxChunkLen).toDouble()).toInt().coerceAtLeast(1)
                    val chunkStep = spanLen / chunkCount
                    for (ci in 0 until chunkCount) {
                        val cs = s0 + ci * chunkStep
                        val ce = cs + chunkStep
                        val mid = (cs + ce) * 0.5f
                        // Overlap slightly at interior seams so car corners cannot sneak between adjacent barriers
                        val seamPad = 0.22f
                        val halfLen = (ce - cs) * 0.5f + seamPad
                        result += RoadBarrierPiece(
                            id = "rb_${seg.id}_${sideIdx}_${spanIdx}_$ci",
                            x = baseX + ux * mid,
                            z = baseZ + uz * mid,
                            halfThickness = wallHalfThickness,
                            halfLength = halfLen,
                            yawRad = yawRad,
                            isConcreteWall = isConcrete,
                            isDeadEndCap = false,
                            isAccentAlt = (ci % 2 == 1)
                        )
                    }
                    spanIdx++
                }

                var s = startS
                while (s <= endS + 0.01f) {
                    val clampedS = s.coerceAtMost(endS)
                    val px = baseX + ux * clampedS
                    val pz = baseZ + uz * clampedS

                    var blockedByOtherRoad = false
                    for (other in segments) {
                        if (other.id == seg.id) continue
                        val oa = nodes[other.fromId] ?: continue
                        val ob = nodes[other.toId] ?: continue
                        val (distToOther, _) = MathUtils.distanceToSegmentXZ(px, pz, oa.x, oa.z, ob.x, ob.z)
                        val minClearance = other.width * 0.5f + wallHalfThickness + 0.55f
                        if (distToOther <= minClearance) {
                            blockedByOtherRoad = true
                            break
                        }
                    }

                    // Keep a clean 13m driveway apron open strictly in front of off-road fuel/garage/repair bays
                    var blockedByServiceDriveway = false
                    if (!blockedByOtherRoad) {
                        for (lm in serviceLandmarks) {
                            val relX = lm.x - a.x
                            val relZ = lm.z - a.z
                            val latDistSigned = relX * rx + relZ * rz
                            if (latDistSigned * side <= 0f) continue
                            val lateralAbs = abs(latDistSigned)
                            if (lateralAbs !in (halfW + 1.5f)..46f) continue
                            val projS = relX * ux + relZ * uz
                            if (projS in -2f..(len + 2f) && abs(clampedS - projS) < 6.5f) {
                                blockedByServiceDriveway = true
                                break
                            }
                        }
                    }

                    val isValid = !blockedByOtherRoad && !blockedByServiceDriveway
                    if (isValid) {
                        if (spanStart == null) spanStart = clampedS
                        lastValidS = clampedS
                    } else {
                        val activeStart = spanStart
                        if (activeStart != null) {
                            flushSpan(activeStart, lastValidS)
                            spanStart = null
                        }
                    }
                    s += sampleStep
                }
                val trailingStart = spanStart
                if (trailingStart != null) {
                    flushSpan(trailingStart, lastValidS)
                }
            }
        }

        // Add crisp dead-end barricade caps across degree-1 road ends
        for ((nodeId, links) in adjacency) {
            if (links.size != 1) continue
            val deadNode = nodes[nodeId] ?: continue
            val (otherId, seg) = links.first()
            val otherNode = nodes[otherId] ?: continue
            val dx = deadNode.x - otherNode.x
            val dz = deadNode.z - otherNode.z
            val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1f)
            val ux = dx / len
            val uz = dz / len
            // Cap runs perpendicular to outgoing road direction: forward along (-uz, ux)
            val capYaw = MathUtils.headingFromVector(-uz, ux)
            val capHalfLen = seg.width * 0.5f + wallHalfThickness * 2f + 0.55f
            val capCenterOffset = wallHalfThickness + 0.9f
            result += RoadBarrierPiece(
                id = "rb_cap_$nodeId",
                x = deadNode.x + ux * capCenterOffset,
                z = deadNode.z + uz * capCenterOffset,
                halfThickness = wallHalfThickness,
                halfLength = capHalfLen,
                yawRad = capYaw,
                isConcreteWall = true,
                isDeadEndCap = true,
                isAccentAlt = false
            )
        }

        return result
    }

    private fun buildColliders(
        buildings: List<WorldBuilding>,
        props: List<WorldProp>,
        roadBarriers: List<RoadBarrierPiece>
    ): List<SolidCollider> {
        val list = mutableListOf<SolidCollider>()
        for (b in buildings) {
            if (b.style == BuildingStyle.FUEL_CANOPY ||
                b.style == BuildingStyle.REPAIR_GARAGE ||
                b.style == BuildingStyle.BILLBOARD
            ) continue

            list += SolidCollider(
                id = b.id,
                x = b.x,
                z = b.z,
                halfWidth = b.width * 0.5f,
                halfDepth = b.depth * 0.5f,
                yawRad = Math.toRadians(b.yawDeg.toDouble()).toFloat(),
                height = b.height,
                isBarrier = false,
                restitution = 0.28f
            )
        }

        for ((idx, p) in props.withIndex()) {
            if (!p.kind.isSolid) continue
            val isBarrier = p.kind == PropKind.GUARDRAIL_BARRIER || p.kind == PropKind.CONCRETE_WALL_BARRIER
            val r = p.kind.collisionRadius * p.scale
            val halfW = if (isBarrier) 2.2f else r
            val halfD = if (isBarrier) 0.55f else r
            list += SolidCollider(
                id = "prop_col_${p.kind.name}_$idx",
                x = p.x,
                z = p.z,
                halfWidth = halfW,
                halfDepth = halfD,
                yawRad = Math.toRadians(p.yawDeg.toDouble()).toFloat(),
                height = if (isBarrier) 1.2f else 5.0f,
                isBarrier = isBarrier,
                restitution = if (isBarrier) 0.16f else 0.22f
            )
        }

        for (rb in roadBarriers) {
            list += SolidCollider(
                id = rb.id,
                x = rb.x,
                z = rb.z,
                halfWidth = rb.halfThickness,
                halfDepth = rb.halfLength,
                yawRad = rb.yawRad,
                height = 2.8f,
                isBarrier = true,
                restitution = 0.14f
            )
        }
        return list
    }

    private fun buildColliderGrid(colliders: List<SolidCollider>): Map<Long, List<SolidCollider>> {
        val grid = mutableMapOf<Long, MutableList<SolidCollider>>()
        val cellSize = 64f
        for (c in colliders) {
            val r = maxOf(c.halfWidth, c.halfDepth)
            val minX = kotlin.math.floor((c.x - r) / cellSize).toInt()
            val maxX = kotlin.math.floor((c.x + r) / cellSize).toInt()
            val minZ = kotlin.math.floor((c.z - r) / cellSize).toInt()
            val maxZ = kotlin.math.floor((c.z + r) / cellSize).toInt()
            for (cx in minX..maxX) {
                for (cz in minZ..maxZ) {
                    val key = (cx.toLong() shl 32) or (cz.toLong() and 0xFFFFFFFFL)
                    grid.getOrPut(key) { mutableListOf() }.add(c)
                }
            }
        }
        return grid
    }
}
