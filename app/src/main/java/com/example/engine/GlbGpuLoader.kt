package com.example.engine

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils

data class GpuPrimitive(
    val mesh: GlMesh,
    val material: GlbMaterialInfo,
    val baseTexGlId: Int,
    val ormTexGlId: Int,
    val normalTexGlId: Int
) {
    fun disposeMesh() {
        mesh.dispose()
    }
}

data class WheelAnchor(
    val name: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val scaleX: Float,
    val scaleY: Float,
    val scaleZ: Float,
    val embeddedPrimitives: List<GpuPrimitive>
)

data class GpuVehicleAsset(
    val assetPath: String,
    val bodyPaint: List<GpuPrimitive>,
    val bodyTrim: List<GpuPrimitive>,
    val glass: List<GpuPrimitive>,
    val headlights: List<GpuPrimitive>,
    val taillights: List<GpuPrimitive>,
    val wheels: List<WheelAnchor>,
    val steeringWheel: List<GpuPrimitive>,
    val steeringPivot: GlbVec3,
    val dashboardAnchor: GlbVec3?,
    val dashboardScale: GlbVec3,
    val minBounds: GlbVec3,
    val maxBounds: GlbVec3,
    val isOffroadWheels: Boolean,
    val textureIds: IntArray
) {
    val boundWidth: Float get() = (maxBounds.x - minBounds.x).coerceAtLeast(1.4f)
    val boundHeight: Float get() = (maxBounds.y - minBounds.y).coerceAtLeast(1.1f)
    val boundLength: Float get() = (maxBounds.z - minBounds.z).coerceAtLeast(3.2f)

    fun hasEmbeddedWheels(): Boolean = wheels.any { it.embeddedPrimitives.isNotEmpty() }

    fun dispose() {
        (bodyPaint + bodyTrim + glass + headlights + taillights + steeringWheel).forEach { it.disposeMesh() }
        wheels.forEach { w -> w.embeddedPrimitives.forEach { it.disposeMesh() } }
        if (textureIds.isNotEmpty()) {
            GLES30.glDeleteTextures(textureIds.size, textureIds, 0)
        }
    }
}

class GlbVehicleCache(private val context: Context) {
    private val cache = LinkedHashMap<String, GpuVehicleAsset>(8, 0.75f, true)
    private val failedPaths = mutableMapOf<String, String>()
    private var wheelStreet: GpuVehicleAsset? = null
    private var wheelOffroad: GpuVehicleAsset? = null
    private var steeringStreet: GpuVehicleAsset? = null
    private var steeringRacing: GpuVehicleAsset? = null
    private var dashboardAsset: GpuVehicleAsset? = null

    fun clearFailure(assetPath: String) {
        failedPaths.remove(assetPath)
        cache.remove(assetPath)?.dispose()
    }

    fun getLastError(assetPath: String): String? = failedPaths[assetPath]

    fun getCached(assetPath: String): GpuVehicleAsset? = cache[assetPath]

    fun getVehicleSafe(assetPath: String, isOffroadWheels: Boolean = false): Result<GpuVehicleAsset> {
        cache[assetPath]?.let { return Result.success(it) }
        failedPaths[assetPath]?.let { return Result.failure(IllegalStateException(it)) }
        return runCatching {
            // Evict oldest player car if more than 6 active GPU vehicles cached to keep VRAM bounded
            if (cache.size >= 6) {
                val eldestKey = cache.keys.firstOrNull { !it.contains("traffic_") && !it.contains("ai_racer") }
                if (eldestKey != null) {
                    cache.remove(eldestKey)?.dispose()
                }
            }
            val loaded = loadFromAssets(assetPath, isOffroadWheels)
            cache[assetPath] = loaded
            failedPaths.remove(assetPath)
            loaded
        }.onFailure { err ->
            failedPaths[assetPath] = err.message ?: "Failed to load $assetPath"
        }
    }

    fun getVehicle(assetPath: String, isOffroadWheels: Boolean = false): GpuVehicleAsset {
        cache[assetPath]?.let { return it }
        if (cache.size >= 6) {
            val eldestKey = cache.keys.firstOrNull { !it.contains("traffic_") && !it.contains("ai_racer") }
            if (eldestKey != null) {
                cache.remove(eldestKey)?.dispose()
            }
        }
        val loaded = loadFromAssets(assetPath, isOffroadWheels)
        cache[assetPath] = loaded
        return loaded
    }

    fun getSharedWheel(offroad: Boolean): GpuVehicleAsset {
        return if (offroad) {
            wheelOffroad ?: loadFromAssets("vehicles/parts/wheel_offroad.glb", true).also { wheelOffroad = it }
        } else {
            wheelStreet ?: loadFromAssets("vehicles/parts/wheel_street.glb", false).also { wheelStreet = it }
        }
    }

    fun getSharedSteeringWheel(racing: Boolean): GpuVehicleAsset {
        return if (racing) {
            steeringRacing ?: loadFromAssets("vehicles/parts/steering_racing.glb", false).also { steeringRacing = it }
        } else {
            steeringStreet ?: loadFromAssets("vehicles/parts/steering_street.glb", false).also { steeringStreet = it }
        }
    }

    fun getSharedDashboard(): GpuVehicleAsset {
        return dashboardAsset ?: loadFromAssets("vehicles/parts/dashboard.glb", false).also { dashboardAsset = it }
    }

    private fun loadFromAssets(assetPath: String, isOffroad: Boolean): GpuVehicleAsset {
        val parsed = context.assets.open(assetPath).use { GlbParser.parse(it) }
        val texIds = IntArray(parsed.images.size) { -1 }
        if (parsed.images.isNotEmpty()) {
            GLES30.glGenTextures(parsed.images.size, texIds, 0)
            for (i in parsed.images.indices) {
                val raw = parsed.images[i]
                if (raw.isEmpty()) continue
                val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: continue
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texIds[i])
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
                GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
                GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
                bmp.recycle()
            }
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        }

        fun uploadNodePrims(node: GlbNodeData): List<GpuPrimitive> {
            return node.primitives.map { prim ->
                val mat = parsed.materials.getOrElse(prim.materialIndex) {
                    GlbMaterialInfo("default", floatArrayOf(1f, 1f, 1f, 1f), 0.25f, 0.45f, 0f, false, -1, -1, -1)
                }
                val baseId = if (mat.baseTexIndex in texIds.indices) texIds[mat.baseTexIndex] else 0
                val ormId = if (mat.ormTexIndex in texIds.indices) texIds[mat.ormTexIndex] else 0
                val normId = if (mat.normalTexIndex in texIds.indices) texIds[mat.normalTexIndex] else 0
                GpuPrimitive(
                    mesh = MeshBuilder.uploadPackedMesh(prim.packedVertices, prim.indices),
                    material = mat,
                    baseTexGlId = baseId,
                    ormTexGlId = ormId,
                    normalTexGlId = normId
                )
            }
        }

        val bodyPaint = mutableListOf<GpuPrimitive>()
        val bodyTrim = mutableListOf<GpuPrimitive>()
        val glass = mutableListOf<GpuPrimitive>()
        val headlights = mutableListOf<GpuPrimitive>()
        val taillights = mutableListOf<GpuPrimitive>()
        val wheels = mutableListOf<WheelAnchor>()
        val steeringWheel = mutableListOf<GpuPrimitive>()
        var steeringPivot = GlbVec3(-0.34f, 0.78f, 0.42f)
        var dashboardAnchor: GlbVec3? = null
        var dashboardScale = GlbVec3(1f, 1f, 1f)

        for (node in parsed.nodes) {
            when (node.name) {
                "BodyPaint" -> bodyPaint += uploadNodePrims(node)
                "BodyTrim", "WheelTire" -> bodyTrim += uploadNodePrims(node)
                "WheelRim" -> bodyPaint += uploadNodePrims(node)
                "Glass" -> glass += uploadNodePrims(node)
                "Headlights" -> headlights += uploadNodePrims(node)
                "Taillights" -> taillights += uploadNodePrims(node)
                "SteeringWheel" -> {
                    steeringWheel += uploadNodePrims(node)
                    steeringPivot = node.translation
                }
                "Dashboard" -> {
                    bodyTrim += uploadNodePrims(node)
                    dashboardAnchor = node.translation
                    dashboardScale = node.scale
                }
                "WheelFL", "WheelFR", "WheelRL", "WheelRR" -> {
                    wheels += WheelAnchor(
                        name = node.name,
                        x = node.translation.x,
                        y = node.translation.y,
                        z = node.translation.z,
                        scaleX = node.scale.x,
                        scaleY = node.scale.y,
                        scaleZ = node.scale.z,
                        embeddedPrimitives = uploadNodePrims(node)
                    )
                }
                else -> {
                    bodyTrim += uploadNodePrims(node)
                }
            }
        }

        return GpuVehicleAsset(
            assetPath = assetPath,
            bodyPaint = bodyPaint,
            bodyTrim = bodyTrim,
            glass = glass,
            headlights = headlights,
            taillights = taillights,
            wheels = wheels,
            steeringWheel = steeringWheel,
            steeringPivot = steeringPivot,
            dashboardAnchor = dashboardAnchor,
            dashboardScale = dashboardScale,
            minBounds = parsed.minBounds,
            maxBounds = parsed.maxBounds,
            isOffroadWheels = isOffroad,
            textureIds = texIds.filter { it > 0 }.toIntArray()
        )
    }

    fun disposeAll() {
        cache.values.forEach { it.dispose() }
        cache.clear()
        failedPaths.clear()
        wheelStreet?.dispose(); wheelStreet = null
        wheelOffroad?.dispose(); wheelOffroad = null
        steeringStreet?.dispose(); steeringStreet = null
        steeringRacing?.dispose(); steeringRacing = null
        dashboardAsset?.dispose(); dashboardAsset = null
    }
}
