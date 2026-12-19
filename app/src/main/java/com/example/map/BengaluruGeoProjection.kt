package com.example.map

import com.example.world.GpsRoute
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot

data class GeoPoint(
    val lat: Double,
    val lon: Double
)

/**
 * Local tangent-plane projection anchoring the 3D driving world (1 world unit = 1 meter)
 * onto central Bengaluru (Mahatma Gandhi Road near Cubbon Park & Brigade Road).
 *
 * World axes:
 *  +X = East (meters)
 *  +Z = North (meters)
 *  Car start (0, 28) sits on Mahatma Gandhi Road (12.975588 N, 77.605850 E).
 */
object BengaluruGeoProjection {
    const val DEFAULT_ORIGIN_LAT = 12.975335
    const val DEFAULT_ORIGIN_LON = 77.605850
    const val METERS_PER_DEG_LAT = 110574.0

    fun metersPerDegLon(originLat: Double = DEFAULT_ORIGIN_LAT): Double =
        111320.0 * cos(Math.toRadians(originLat))

    fun worldToGeo(
        x: Float,
        z: Float,
        originLat: Double = DEFAULT_ORIGIN_LAT,
        originLon: Double = DEFAULT_ORIGIN_LON
    ): GeoPoint {
        val lat = originLat + z.toDouble() / METERS_PER_DEG_LAT
        val lon = originLon + x.toDouble() / metersPerDegLon(originLat)
        return GeoPoint(lat, lon)
    }

    fun geoToWorld(
        lat: Double,
        lon: Double,
        originLat: Double = DEFAULT_ORIGIN_LAT,
        originLon: Double = DEFAULT_ORIGIN_LON
    ): Pair<Float, Float> {
        val x = ((lon - originLon) * metersPerDegLon(originLat)).toFloat()
        val z = ((lat - originLat) * METERS_PER_DEG_LAT).toFloat()
        return x to z
    }

    fun findNearestStreetName(
        data: BengaluruMapData,
        wx: Float,
        wz: Float,
        maxRadiusMeters: Float = 85f
    ): String {
        var bestDist = maxRadiusMeters
        var bestName = ""
        val minX = wx - maxRadiusMeters
        val maxX = wx + maxRadiusMeters
        val minZ = wz - maxRadiusMeters
        val maxZ = wz + maxRadiusMeters

        for (road in data.roads) {
            if (road.name.isBlank()) continue
            if (!road.intersects(minX, minZ, maxX, maxZ)) continue
            val pts = road.points
            var i = 0
            while (i + 3 < pts.size) {
                val d = distPointToSegment(wx, wz, pts[i], pts[i + 1], pts[i + 2], pts[i + 3])
                if (d < bestDist) {
                    bestDist = d
                    bestName = road.name
                }
                i += 2
            }
        }
        return bestName.ifBlank { "Bengaluru Urban Road" }
    }

    fun findNearestGraphNode(data: BengaluruMapData, wx: Float, wz: Float): Int {
        val count = data.nodeCount
        if (count == 0) return -1
        var bestIdx = 0
        var bestDist2 = Float.POSITIVE_INFINITY
        val nodes = data.graphNodes
        for (i in 0 until count) {
            val nx = nodes[i * 2]
            val nz = nodes[i * 2 + 1]
            val dx = nx - wx
            val dz = nz - wz
            val d2 = dx * dx + dz * dz
            if (d2 < bestDist2) {
                bestDist2 = d2
                bestIdx = i
            }
        }
        return bestIdx
    }

    /**
     * Shortest-path A* over the real Bengaluru OSM road graph, respecting one-way streets.
     * Falls back to undirected connectivity only if an isolated one-way stub blocks any directed path.
     */
    fun calculateOsmRoute(
        data: BengaluruMapData,
        fromX: Float,
        fromZ: Float,
        toX: Float,
        toZ: Float,
        destName: String
    ): GpsRoute {
        val startIdx = findNearestGraphNode(data, fromX, fromZ)
        val goalIdx = findNearestGraphNode(data, toX, toZ)
        if (startIdx < 0 || goalIdx < 0) {
            val directDist = hypot(toX - fromX, toZ - fromZ)
            return GpsRoute(
                nodeIds = emptyList(),
                waypoints = listOf(fromX to fromZ, toX to toZ),
                totalDistanceMeters = directDist,
                estimatedMinutes = (directDist / 14f) / 60f,
                destinationName = destName
            )
        }

        val directedPath = runAStar(data, startIdx, goalIdx, respectOneway = true)
        val nodePath = directedPath ?: runAStar(data, startIdx, goalIdx, respectOneway = false)

        if (nodePath == null || nodePath.isEmpty()) {
            val directDist = hypot(toX - fromX, toZ - fromZ)
            return GpsRoute(
                nodeIds = emptyList(),
                waypoints = listOf(fromX to fromZ, toX to toZ),
                totalDistanceMeters = directDist,
                estimatedMinutes = (directDist / 14f) / 60f,
                destinationName = destName
            )
        }

        val waypoints = ArrayList<Pair<Float, Float>>(nodePath.size + 2)
        waypoints.add(fromX to fromZ)
        val nodes = data.graphNodes
        for (idx in nodePath) {
            waypoints.add(nodes[idx * 2] to nodes[idx * 2 + 1])
        }
        waypoints.add(toX to toZ)

        var totalDist = 0f
        for (i in 0 until waypoints.size - 1) {
            totalDist += hypot(
                waypoints[i + 1].first - waypoints[i].first,
                waypoints[i + 1].second - waypoints[i].second
            )
        }

        return GpsRoute(
            nodeIds = nodePath.map { "osm_$it" },
            waypoints = waypoints,
            totalDistanceMeters = totalDist,
            estimatedMinutes = (totalDist / 13.5f) / 60f,
            destinationName = destName
        )
    }

    fun distanceToRouteMeters(route: GpsRoute, px: Float, pz: Float): Float {
        val wps = route.waypoints
        if (wps.isEmpty()) return Float.POSITIVE_INFINITY
        if (wps.size == 1) return hypot(px - wps[0].first, pz - wps[0].second)
        var best = Float.POSITIVE_INFINITY
        for (i in 0 until wps.size - 1) {
            val d = distPointToSegment(
                px, pz,
                wps[i].first, wps[i].second,
                wps[i + 1].first, wps[i + 1].second
            )
            if (d < best) best = d
        }
        return best
    }

    private fun runAStar(
        data: BengaluruMapData,
        startIdx: Int,
        goalIdx: Int,
        respectOneway: Boolean
    ): List<Int>? {
        val n = data.nodeCount
        if (startIdx == goalIdx) return listOf(startIdx)
        val nodes = data.graphNodes
        val gx = nodes[goalIdx * 2]
        val gz = nodes[goalIdx * 2 + 1]

        val gScore = FloatArray(n) { Float.POSITIVE_INFINITY }
        val parent = IntArray(n) { -1 }
        val closed = BooleanArray(n)
        gScore[startIdx] = 0f

        data class Entry(val node: Int, val f: Float) : Comparable<Entry> {
            override fun compareTo(other: Entry): Int = f.compareTo(other.f)
        }

        val pq = PriorityQueue<Entry>()
        val h0 = hypot(nodes[startIdx * 2] - gx, nodes[startIdx * 2 + 1] - gz)
        pq.add(Entry(startIdx, h0))

        var expansions = 0
        val maxExpansions = 28000

        while (pq.isNotEmpty() && expansions < maxExpansions) {
            val cur = pq.poll() ?: break
            val u = cur.node
            if (closed[u]) continue
            if (u == goalIdx) {
                val rev = ArrayList<Int>()
                var k = goalIdx
                while (k != -1) {
                    rev.add(k)
                    k = parent[k]
                }
                rev.reverse()
                return rev
            }
            closed[u] = true
            expansions++

            val forwardEdges = data.graphAdjacency[u]
            for (e in forwardEdges) {
                val v = e.to
                if (closed[v]) continue
                val classPenalty = when (e.roadClass) {
                    'm', 't' -> 0.85f
                    'p' -> 0.90f
                    's' -> 0.96f
                    'r' -> 1.02f
                    else -> 1.15f
                }
                val ng = gScore[u] + e.distMeters * classPenalty
                if (ng < gScore[v]) {
                    gScore[v] = ng
                    parent[v] = u
                    val h = hypot(nodes[v * 2] - gx, nodes[v * 2 + 1] - gz)
                    pq.add(Entry(v, ng + h))
                }
            }

            if (!respectOneway) {
                for (e in data.reverseAdjacency[u]) {
                    val v = e.to
                    if (closed[v]) continue
                    val ng = gScore[u] + e.distMeters * 1.25f
                    if (ng < gScore[v]) {
                        gScore[v] = ng
                        parent[v] = u
                        val h = hypot(nodes[v * 2] - gx, nodes[v * 2 + 1] - gz)
                        pq.add(Entry(v, ng + h))
                    }
                }
            }
        }
        return null
    }

    fun distPointToSegment(px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = bx - ax
        val dz = bz - az
        val len2 = dx * dx + dz * dz
        if (len2 < 1e-6f) return hypot(px - ax, pz - az)
        val t = (((px - ax) * dx + (pz - az) * dz) / len2).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), pz - (az + t * dz))
    }

    fun pickNiceScaleBarMeters(pixelsPerMeter: Float, maxWidthPx: Float): Pair<Float, String> {
        val candidates = floatArrayOf(25f, 50f, 100f, 200f, 250f, 500f, 1000f, 2000f)
        var bestMeters = 100f
        var bestPx = bestMeters * pixelsPerMeter
        for (m in candidates) {
            val px = m * pixelsPerMeter
            if (px in 36f..maxWidthPx) {
                bestMeters = m
                bestPx = px
            }
        }
        if (abs(bestPx - bestMeters * pixelsPerMeter) < 1f && bestPx > maxWidthPx) {
            bestMeters = candidates.first()
            bestPx = (bestMeters * pixelsPerMeter).coerceAtMost(maxWidthPx)
        }
        val label = if (bestMeters >= 1000f) {
            "${(bestMeters / 1000f).toInt()} km"
        } else {
            "${bestMeters.toInt()} m"
        }
        return bestPx to label
    }
}
