package com.example.map

import kotlin.math.max
import kotlin.math.min

enum class OsmRoadClass(val code: Char, val zOrder: Int) {
    SERVICE('v', 0),
    RESIDENTIAL('u', 1),
    TERTIARY('r', 2),
    SECONDARY('s', 3),
    PRIMARY('p', 4),
    TRUNK('t', 5),
    MOTORWAY('m', 6);

    companion object {
        fun fromCode(ch: Char): OsmRoadClass =
            entries.firstOrNull { it.code == ch } ?: RESIDENTIAL
    }
}

class OsmRoad(
    val roadClass: OsmRoadClass,
    val widthMeters: Float,
    val name: String,
    val oneway: Int,
    val points: FloatArray
) {
    val minX: Float
    val maxX: Float
    val minZ: Float
    val maxZ: Float

    init {
        var x0 = Float.POSITIVE_INFINITY
        var x1 = Float.NEGATIVE_INFINITY
        var z0 = Float.POSITIVE_INFINITY
        var z1 = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 1 < points.size) {
            val x = points[i]
            val z = points[i + 1]
            x0 = min(x0, x)
            x1 = max(x1, x)
            z0 = min(z0, z)
            z1 = max(z1, z)
            i += 2
        }
        minX = x0
        maxX = x1
        minZ = z0
        maxZ = z1
    }

    fun intersects(vx0: Float, vz0: Float, vx1: Float, vz1: Float): Boolean =
        maxX >= vx0 && minX <= vx1 && maxZ >= vz0 && minZ <= vz1
}

class OsmPolygon(
    val name: String,
    val points: FloatArray
) {
    val minX: Float
    val maxX: Float
    val minZ: Float
    val maxZ: Float

    init {
        var x0 = Float.POSITIVE_INFINITY
        var x1 = Float.NEGATIVE_INFINITY
        var z0 = Float.POSITIVE_INFINITY
        var z1 = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 1 < points.size) {
            val x = points[i]
            val z = points[i + 1]
            x0 = min(x0, x)
            x1 = max(x1, x)
            z0 = min(z0, z)
            z1 = max(z1, z)
            i += 2
        }
        minX = x0
        maxX = x1
        minZ = z0
        maxZ = z1
    }
}

class OsmRail(
    val railType: String,
    val name: String,
    val points: FloatArray
)

data class BengaluruLandmark(
    val name: String,
    val category: String,
    val x: Float,
    val z: Float,
    val lat: Double,
    val lon: Double
)

data class OsmGraphEdge(
    val to: Int,
    val distMeters: Float,
    val roadClass: Char
)

class BengaluruMapData(
    val attribution: String,
    val originLat: Double,
    val originLon: Double,
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val roads: List<OsmRoad>,
    val parks: List<OsmPolygon>,
    val waters: List<OsmPolygon>,
    val waterways: List<FloatArray>,
    val rails: List<OsmRail>,
    val buildings: List<FloatArray>,
    val landmarks: List<BengaluruLandmark>,
    val graphNodes: FloatArray,
    val graphAdjacency: Array<List<OsmGraphEdge>>,
    val reverseAdjacency: Array<List<OsmGraphEdge>>
) {
    val nodeCount: Int get() = graphNodes.size / 2
}

sealed interface BengaluruMapLoadState {
    data object Loading : BengaluruMapLoadState
    data class Ready(val data: BengaluruMapData) : BengaluruMapLoadState
    data class Error(val message: String) : BengaluruMapLoadState
}
