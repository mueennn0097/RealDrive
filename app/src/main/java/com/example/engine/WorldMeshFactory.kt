package com.example.engine

import com.example.world.BuildingStyle
import com.example.world.OpenWorldData
import com.example.world.PropKind
import com.example.world.RegionId
import com.example.world.SurfaceType
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldRenderMeshes(
    val terrainMesh: GlMesh,
    val roadMesh: GlMesh,
    val oceanMesh: GlMesh,
    val buildingsStaticMesh: GlMesh,
    val propsStaticMesh: GlMesh,
    val streetLampPostMesh: GlMesh,
    val streetLampBulbMesh: GlMesh,
    val checkpointRingMesh: GlMesh
) {
    fun dispose() {
        terrainMesh.dispose()
        roadMesh.dispose()
        oceanMesh.dispose()
        buildingsStaticMesh.dispose()
        propsStaticMesh.dispose()
        streetLampPostMesh.dispose()
        streetLampBulbMesh.dispose()
        checkpointRingMesh.dispose()
    }
}

data class RawWorldMeshes(
    val terrainMesh: RawMeshData,
    val roadMesh: RawMeshData,
    val oceanMesh: RawMeshData,
    val buildingsStaticMesh: RawMeshData,
    val propsStaticMesh: RawMeshData,
    val streetLampPostMesh: RawMeshData,
    val streetLampBulbMesh: RawMeshData,
    val checkpointRingMesh: RawMeshData
)

object WorldMeshFactory {
    fun buildRawWorldMeshes(world: OpenWorldData): RawWorldMeshes {
        return RawWorldMeshes(
            terrainMesh = buildTerrainRaw(world),
            roadMesh = buildRoadRaw(world),
            oceanMesh = buildOceanRaw(),
            buildingsStaticMesh = buildBuildingsRaw(world),
            propsStaticMesh = buildPropsRaw(world),
            streetLampPostMesh = buildLampPostRaw(),
            streetLampBulbMesh = buildLampBulbRaw(),
            checkpointRingMesh = buildCheckpointRaw()
        )
    }

    fun uploadMesh(raw: RawMeshData): GlMesh = MeshBuilder.uploadPackedMesh(raw.vertices, raw.indices)

    fun buildWorldMeshes(world: OpenWorldData): WorldRenderMeshes {
        val raw = buildRawWorldMeshes(world)
        return WorldRenderMeshes(
            terrainMesh = uploadMesh(raw.terrainMesh),
            roadMesh = uploadMesh(raw.roadMesh),
            oceanMesh = uploadMesh(raw.oceanMesh),
            buildingsStaticMesh = uploadMesh(raw.buildingsStaticMesh),
            propsStaticMesh = uploadMesh(raw.propsStaticMesh),
            streetLampPostMesh = uploadMesh(raw.streetLampPostMesh),
            streetLampBulbMesh = uploadMesh(raw.streetLampBulbMesh),
            checkpointRingMesh = uploadMesh(raw.checkpointRingMesh)
        )
    }

    private fun buildTerrainRaw(world: OpenWorldData): RawMeshData {
        val mb = MeshBuilder()
        val gridMin = -1500f
        val gridMax = 1500f
        val step = 60f
        val cols = ((gridMax - gridMin) / step).toInt()

        val heights = Array(cols + 1) { ix ->
            FloatArray(cols + 1) { iz ->
                world.getTerrainHeight(gridMin + ix * step, gridMin + iz * step)
            }
        }

        fun terrainColor(x: Float, z: Float, h: Float): Triple<Float, Float, Float> {
            val region = world.regionAt(x, z)
            return when (region) {
                RegionId.MEGACITY -> Triple(0.18f, 0.19f, 0.21f)
                RegionId.MOTORSPORT_DISTRICT -> Triple(0.16f, 0.24f, 0.16f)
                RegionId.COASTAL_HIGHWAY -> if (x < -820f) Triple(0.76f, 0.68f, 0.48f) else Triple(0.24f, 0.40f, 0.22f)
                RegionId.COUNTRYSIDE -> Triple(0.24f, 0.44f, 0.19f)
                RegionId.DESERT -> Triple(0.78f, 0.58f, 0.34f)
                RegionId.MOUNTAIN_REGION -> if (h > 42f) Triple(0.45f, 0.46f, 0.49f) else Triple(0.22f, 0.35f, 0.20f)
            }
        }

        for (ix in 0 until cols) {
            for (iz in 0 until cols) {
                val x0 = gridMin + ix * step
                val x1 = x0 + step
                val z0 = gridMin + iz * step
                val z1 = z0 + step

                val h00 = heights[ix][iz]
                val h10 = heights[ix + 1][iz]
                val h11 = heights[ix + 1][iz + 1]
                val h01 = heights[ix][iz + 1]

                val (r, g, b) = terrainColor((x0 + x1) * 0.5f, (z0 + z1) * 0.5f, (h00 + h11) * 0.5f)
                val p00 = Vec3(x0, h00 - 0.18f, z0)
                val p10 = Vec3(x1, h10 - 0.18f, z0)
                val p11 = Vec3(x1, h11 - 0.18f, z1)
                val p01 = Vec3(x0, h01 - 0.18f, z1)
                mb.addQuad(p00, p01, p11, p10, r, g, b, metallic = 0.02f, roughness = 0.92f)
            }
        }
        return mb.buildRawData()
    }

    private fun buildRoadRaw(world: OpenWorldData): RawMeshData {
        val mb = MeshBuilder()
        for (seg in world.segments) {
            val a = world.nodes[seg.fromId] ?: continue
            val b = world.nodes[seg.toId] ?: continue
            val dx = b.x - a.x
            val dz = b.z - a.z
            val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1f)
            val ux = dx / len
            val uz = dz / len
            val rx = -uz
            val rz = ux
            val halfW = seg.width * 0.5f

            val steps = (len / 24f).toInt().coerceIn(2, 24)
            val (sr, sg, sb) = when (seg.surface) {
                SurfaceType.ASPHALT, SurfaceType.WET_ASPHALT -> Triple(0.13f, 0.14f, 0.16f)
                SurfaceType.CONCRETE -> Triple(0.36f, 0.37f, 0.39f)
                SurfaceType.GRAVEL -> Triple(0.42f, 0.38f, 0.32f)
                SurfaceType.SAND -> Triple(0.72f, 0.56f, 0.36f)
                else -> Triple(0.20f, 0.20f, 0.22f)
            }
            val roughness = if (seg.surface == SurfaceType.ASPHALT) 0.45f else 0.80f

            for (s in 0 until steps) {
                val t0 = s.toFloat() / steps
                val t1 = (s + 1).toFloat() / steps
                val x0 = a.x + dx * t0; val z0 = a.z + dz * t0
                val x1 = a.x + dx * t1; val z1 = a.z + dz * t1
                val y0 = world.getTerrainHeight(x0, z0) + 0.06f
                val y1 = world.getTerrainHeight(x1, z1) + 0.06f

                val p0L = Vec3(x0 - rx * halfW, y0, z0 - rz * halfW)
                val p0R = Vec3(x0 + rx * halfW, y0, z0 + rz * halfW)
                val p1R = Vec3(x1 + rx * halfW, y1, z1 + rz * halfW)
                val p1L = Vec3(x1 - rx * halfW, y1, z1 - rz * halfW)
                mb.addQuad(p0L, p1L, p1R, p0R, sr, sg, sb, metallic = 0.08f, roughness = roughness, customNormal = Vec3.UP)

                // Dashed center line on paved roads
                if (seg.surface == SurfaceType.ASPHALT || seg.surface == SurfaceType.CONCRETE) {
                    if (s % 2 == 0) {
                        val lw = 0.22f
                        val c0L = Vec3(x0 - rx * lw, y0 + 0.02f, z0 - rz * lw)
                        val c0R = Vec3(x0 + rx * lw, y0 + 0.02f, z0 + rz * lw)
                        val c1R = Vec3(x1 + rx * lw, y1 + 0.02f, z1 + rz * lw)
                        val c1L = Vec3(x1 - rx * lw, y1 + 0.02f, z1 - rz * lw)
                        mb.addQuad(c0L, c1L, c1R, c0R, 0.92f, 0.78f, 0.22f, metallic = 0.05f, roughness = 0.5f, customNormal = Vec3.UP)
                    }
                    // Shoulder edge lines
                    for (side in listOf(-1f, 1f)) {
                        val ew = halfW - 0.55f
                        val e0L = Vec3(x0 + rx * (side * ew - 0.12f), y0 + 0.02f, z0 + rz * (side * ew - 0.12f))
                        val e0R = Vec3(x0 + rx * (side * ew + 0.12f), y0 + 0.02f, z0 + rz * (side * ew + 0.12f))
                        val e1R = Vec3(x1 + rx * (side * ew + 0.12f), y1 + 0.02f, z1 + rz * (side * ew + 0.12f))
                        val e1L = Vec3(x1 + rx * (side * ew - 0.12f), y1 + 0.02f, z1 + rz * (side * ew - 0.12f))
                        mb.addQuad(e0L, e1L, e1R, e0R, 0.88f, 0.90f, 0.92f, metallic = 0.05f, roughness = 0.5f, customNormal = Vec3.UP)
                    }
                }
            }
        }
        return mb.buildRawData()
    }

    private fun buildOceanRaw(): RawMeshData {
        val mb = MeshBuilder()
        val y = -1.2f
        val p0 = Vec3(-2200f, y, -1600f)
        val p1 = Vec3(-2200f, y, 1600f)
        val p2 = Vec3(-950f, y, 1600f)
        val p3 = Vec3(-950f, y, -1600f)
        mb.addQuad(p0, p1, p2, p3, 0.04f, 0.24f, 0.42f, a = 0.92f, metallic = 0.85f, roughness = 0.10f, customNormal = Vec3.UP)
        return mb.buildRawData()
    }

    private fun buildBuildingsRaw(world: OpenWorldData): RawMeshData {
        val mb = MeshBuilder()
        for (b in world.buildings) {
            val baseY = b.y
            when (b.style) {
                BuildingStyle.SKYSCRAPER_GLASS -> {
                    // Podium + main glass tower + rooftop crown + lit window strips
                    mb.addBox(b.x, baseY + 4f, b.z, b.width * 1.08f, 8f, b.depth * 1.08f, 0.22f, 0.24f, 0.28f, metallic = 0.4f, roughness = 0.5f)
                    mb.addBox(b.x, baseY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.14f, 0.22f, 0.32f, metallic = 0.88f, roughness = 0.15f)
                    mb.addBox(b.x, baseY + b.height + 2.2f, b.z, b.width * 0.72f, 4.4f, b.depth * 0.72f, 0.18f, 0.25f, 0.34f, metallic = 0.7f, roughness = 0.2f)
                    // Lit window bands
                    var wy = 12f
                    while (wy < b.height - 4f) {
                        mb.addBox(b.x, baseY + wy, b.z, b.width + 0.15f, 1.4f, b.depth + 0.15f, 0.75f, 0.85f, 0.95f, metallic = 0.2f, roughness = 0.2f, emissive = 0.48f)
                        wy += 9f
                    }
                }
                BuildingStyle.HIGHRISE_APARTMENT -> {
                    mb.addBox(b.x, baseY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.46f, 0.44f, 0.41f, metallic = 0.12f, roughness = 0.75f)
                    var wy = 6f
                    while (wy < b.height - 3f) {
                        mb.addBox(b.x, baseY + wy, b.z, b.width + 0.12f, 1.2f, b.depth + 0.12f, 0.95f, 0.82f, 0.55f, emissive = 0.42f)
                        wy += 7f
                    }
                }
                BuildingStyle.COMMERCIAL_PLAZA, BuildingStyle.PARKING_DECK -> {
                    mb.addBox(b.x, baseY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.38f, 0.40f, 0.44f, metallic = 0.2f, roughness = 0.65f)
                    mb.addBox(b.x, baseY + b.height - 1.5f, b.z, b.width + 0.4f, 1.0f, b.depth + 0.4f, 0.0f, 0.75f, 0.95f, emissive = 0.55f)
                }
                BuildingStyle.FUEL_CANOPY -> {
                    // Canopy roof + 4 pillars + illuminated cyan/amber fascia + 2 fuel islands
                    mb.addBox(b.x, baseY + 5.6f, b.z, b.width, 1.0f, b.depth, 0.92f, 0.94f, 0.96f, metallic = 0.4f, roughness = 0.3f)
                    mb.addBox(b.x, baseY + 5.6f, b.z, b.width + 0.2f, 0.4f, b.depth + 0.2f, 0.0f, 0.90f, 1.0f, emissive = 0.8f)
                    for (px in listOf(-b.width * 0.38f, b.width * 0.38f)) {
                        for (pz in listOf(-b.depth * 0.34f, b.depth * 0.34f)) {
                            mb.addBox(b.x + px, baseY + 2.8f, b.z + pz, 0.5f, 5.6f, 0.5f, 0.30f, 0.32f, 0.35f)
                        }
                    }
                    mb.addBox(b.x - 3.5f, baseY + 1.0f, b.z, 1.2f, 2.0f, 3.5f, 0.85f, 0.25f, 0.15f, emissive = 0.25f)
                    mb.addBox(b.x + 3.5f, baseY + 1.0f, b.z, 1.2f, 2.0f, 3.5f, 0.85f, 0.25f, 0.15f, emissive = 0.25f)
                }
                BuildingStyle.REPAIR_GARAGE -> {
                    mb.addBox(b.x, baseY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.25f, 0.28f, 0.33f, metallic = 0.4f, roughness = 0.5f)
                    mb.addBox(b.x, baseY + b.height - 1.0f, b.z, b.width + 0.2f, 0.8f, b.depth + 0.2f, 1.0f, 0.65f, 0.0f, emissive = 0.7f)
                    mb.addBox(b.x, baseY + 2.5f, b.z + b.depth * 0.5f + 0.05f, 8f, 4.5f, 0.2f, 0.08f, 0.10f, 0.12f)
                }
                BuildingStyle.COASTAL_VILLA, BuildingStyle.MOUNTAIN_CHALET -> {
                    val wallR = if (b.style == BuildingStyle.COASTAL_VILLA) 0.90f else 0.48f
                    val wallG = if (b.style == BuildingStyle.COASTAL_VILLA) 0.86f else 0.34f
                    val wallB = if (b.style == BuildingStyle.COASTAL_VILLA) 0.78f else 0.22f
                    mb.addBox(b.x, baseY + b.height * 0.45f, b.z, b.width, b.height * 0.9f, b.depth, wallR, wallG, wallB)
                    mb.addBox(b.x, baseY + b.height * 0.95f, b.z, b.width + 1.2f, 1.4f, b.depth + 1.2f, 0.60f, 0.25f, 0.18f)
                }
                BuildingStyle.FARM_BARN -> {
                    mb.addBox(b.x, baseY + b.height * 0.45f, b.z, b.width, b.height * 0.9f, b.depth, 0.68f, 0.16f, 0.14f)
                    mb.addBox(b.x, baseY + b.height * 0.95f, b.z, b.width + 1.0f, 1.6f, b.depth + 1.0f, 0.30f, 0.28f, 0.26f)
                }
                BuildingStyle.DESERT_INDUSTRIAL -> {
                    mb.addBox(b.x, baseY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.52f, 0.48f, 0.42f, metallic = 0.55f, roughness = 0.55f)
                    mb.addCylinderY(b.x - 6f, baseY, b.z + 6f, 4f, 4f, b.height * 1.1f, 12, 0.65f, 0.66f, 0.68f, metallic = 0.7f, roughness = 0.35f)
                }
                BuildingStyle.PIT_GRANDSTAND -> {
                    for (tier in 0..3) {
                        val ty = baseY + tier * 2.5f + 1.2f
                        mb.addBox(b.x, ty, b.z + tier * 2.5f, b.width, 2.5f, 4.0f, 0.32f, 0.34f, 0.38f)
                    }
                    mb.addBox(b.x, baseY + b.height, b.z + 3f, b.width + 2f, 0.8f, 14f, 0.86f, 0.88f, 0.90f, metallic = 0.5f, roughness = 0.3f)
                }
                BuildingStyle.BILLBOARD -> {
                    mb.addBox(b.x, baseY + 3f, b.z, 1.2f, 6f, 1.2f, 0.25f, 0.26f, 0.28f)
                    mb.addBox(b.x, baseY + 7.5f, b.z, b.width, 4.5f, 0.6f, 0.0f, 0.78f, 0.96f, emissive = 0.65f)
                }
            }
        }
        return mb.buildRawData()
    }

    private fun buildPropsRaw(world: OpenWorldData): RawMeshData {
        val mb = MeshBuilder()
        for (p in world.props) {
            val y = world.getTerrainHeight(p.x, p.z)
            val s = p.scale
            when (p.kind) {
                PropKind.PINE_TREE -> {
                    mb.addCylinderY(p.x, y, p.z, 0.45f * s, 0.35f * s, 4.5f * s, 7, 0.32f, 0.20f, 0.12f)
                    mb.addCylinderY(p.x, y + 3.5f * s, p.z, 3.2f * s, 0.2f, 6.5f * s, 8, 0.10f, 0.30f, 0.14f)
                    mb.addCylinderY(p.x, y + 7.5f * s, p.z, 2.2f * s, 0.1f, 5.0f * s, 8, 0.12f, 0.34f, 0.16f)
                }
                PropKind.PALM_TREE -> {
                    mb.addCylinderY(p.x, y, p.z, 0.4f * s, 0.28f * s, 9.5f * s, 7, 0.45f, 0.34f, 0.22f)
                    mb.addCylinderY(p.x, y + 8.5f * s, p.z, 3.6f * s, 0.4f, 2.4f * s, 7, 0.16f, 0.46f, 0.18f)
                }
                PropKind.OAK_TREE -> {
                    mb.addCylinderY(p.x, y, p.z, 0.55f * s, 0.4f * s, 4.5f * s, 7, 0.34f, 0.22f, 0.14f)
                    mb.addBox(p.x, y + 6.5f * s, p.z, 5.0f * s, 4.8f * s, 5.0f * s, 0.18f, 0.42f, 0.16f)
                }
                PropKind.ROCK_FORMATION -> {
                    mb.addCylinderY(p.x, y, p.z, 3.6f * s, 1.8f * s, 3.2f * s, 6, 0.44f, 0.41f, 0.38f, roughness = 0.9f)
                }
                PropKind.DESERT_CACTUS -> {
                    mb.addCylinderY(p.x, y, p.z, 0.42f * s, 0.38f * s, 4.2f * s, 7, 0.20f, 0.48f, 0.20f)
                }
                PropKind.LIGHTHOUSE -> {
                    mb.addCylinderY(p.x, y, p.z, 3.4f, 2.2f, 24f, 12, 0.92f, 0.92f, 0.92f)
                    mb.addCylinderY(p.x, y + 24f, p.z, 2.4f, 2.4f, 3.0f, 12, 1.0f, 0.90f, 0.55f, emissive = 1.0f)
                }
                PropKind.GRANDSTAND_TOWER -> {
                    mb.addBox(p.x, y + 10f, p.z, 6f, 20f, 6f, 0.8f, 0.2f, 0.2f)
                }
                PropKind.ROADSIDE_MAPLE -> {
                    // Medium leafy deciduous roadside tree
                    mb.addCylinderY(p.x, y, p.z, 0.38f * s, 0.28f * s, 3.8f * s, 7, 0.32f, 0.22f, 0.14f)
                    mb.addBox(p.x, y + 4.8f * s, p.z, 4.2f * s, 3.2f * s, 4.2f * s, 0.20f, 0.46f, 0.16f)
                    mb.addBox(p.x, y + 7.2f * s, p.z, 2.8f * s, 2.4f * s, 2.8f * s, 0.24f, 0.52f, 0.18f)
                }
                PropKind.AVENUE_CYPRESS -> {
                    // Slender elegant urban boulevard cypress / columnar tree
                    mb.addCylinderY(p.x, y, p.z, 0.25f * s, 0.20f * s, 2.0f * s, 6, 0.28f, 0.20f, 0.12f)
                    mb.addCylinderY(p.x, y + 1.8f * s, p.z, 1.4f * s, 0.25f * s, 7.5f * s, 8, 0.14f, 0.36f, 0.18f)
                }
                PropKind.FLOWERING_CHERRY -> {
                    // Ornamental pink blossom tree
                    mb.addCylinderY(p.x, y, p.z, 0.30f * s, 0.22f * s, 2.8f * s, 6, 0.30f, 0.22f, 0.16f)
                    mb.addBox(p.x, y + 4.2f * s, p.z, 3.4f * s, 2.6f * s, 3.4f * s, 0.88f, 0.44f, 0.58f)
                }
                PropKind.ROADSIDE_SHRUB -> {
                    // Dense green hedge / bush cluster
                    mb.addBox(p.x, y + 0.6f * s, p.z, 1.8f * s, 1.2f * s, 1.8f * s, 0.18f, 0.48f, 0.16f)
                }
                PropKind.FLOWER_BED -> {
                    // Raised dark garden bed with colorful flowers
                    mb.addBox(p.x, y + 0.15f * s, p.z, 2.8f * s, 0.3f * s, 1.4f * s, 0.22f, 0.18f, 0.14f)
                    mb.addBox(p.x - 0.7f * s, y + 0.45f * s, p.z, 0.8f * s, 0.35f * s, 0.8f * s, 0.92f, 0.25f, 0.25f)
                    mb.addBox(p.x + 0.7f * s, y + 0.45f * s, p.z, 0.8f * s, 0.35f * s, 0.8f * s, 0.95f, 0.80f, 0.20f)
                }
                PropKind.GARDEN_PLANTER -> {
                    // Modern urban architectural concrete planter box with embedded greenery
                    mb.addBox(p.x, y + 0.45f * s, p.z, 2.2f * s, 0.9f * s, 1.2f * s, 0.72f, 0.74f, 0.76f, roughness = 0.5f)
                    mb.addBox(p.x, y + 1.1f * s, p.z, 1.8f * s, 0.6f * s, 0.9f * s, 0.16f, 0.44f, 0.16f)
                }
                PropKind.GUARDRAIL_BARRIER -> {
                    // Sturdy crash barrier: vertical posts + silver W-beam
                    mb.addBox(p.x, y + 0.4f * s, p.z, 0.18f * s, 0.8f * s, 0.18f * s, 0.55f, 0.58f, 0.62f, metallic = 0.8f)
                    mb.addBox(p.x, y + 0.65f * s, p.z, 3.4f * s, 0.38f * s, 0.22f * s, 0.75f, 0.78f, 0.82f, metallic = 0.7f)
                }
                PropKind.CONCRETE_WALL_BARRIER -> {
                    // Heavy solid concrete barrier wall
                    mb.addBox(p.x, y + 0.55f * s, p.z, 3.4f * s, 1.1f * s, 0.7f * s, 0.65f, 0.66f, 0.68f, roughness = 0.8f)
                }
            }
        }

        // Continuous road-edge barriers, jersey walls, and dead-end barricade caps
        for (rb in world.roadBarriers) {
            val fx = sin(rb.yawRad)
            val fz = cos(rb.yawRad)
            val rx = cos(rb.yawRad)
            val rz = -sin(rb.yawRad)

            val x0 = rb.x - fx * rb.halfLength
            val z0 = rb.z - fz * rb.halfLength
            val x1 = rb.x + fx * rb.halfLength
            val z1 = rb.z + fz * rb.halfLength
            val y0 = world.getTerrainHeight(x0, z0) - 0.04f
            val y1 = world.getTerrainHeight(x1, z1) - 0.04f

            when {
                rb.isDeadEndCap -> {
                    // Solid heavy dead-end concrete block + high-visibility red hazard beam
                    addOrientedPrism(mb, x0, y0, z0, x1, y1, z1, rx, rz, fx, fz, rb.halfThickness, 0f, 0.85f, 0.76f, 0.78f, 0.81f, metallic = 0.08f, roughness = 0.75f)
                    addOrientedPrism(mb, x0, y0, z0, x1, y1, z1, rx, rz, fx, fz, rb.halfThickness * 1.05f, 0.85f, 1.24f, 0.94f, 0.22f, 0.16f, metallic = 0.15f, roughness = 0.45f)
                }
                rb.isConcreteWall -> {
                    // Concrete jersey barrier + alternating motorsport red/white top safety stripe
                    addOrientedPrism(mb, x0, y0, z0, x1, y1, z1, rx, rz, fx, fz, rb.halfThickness, 0f, 0.92f, 0.66f, 0.69f, 0.73f, metallic = 0.06f, roughness = 0.78f)
                    val (cr, cg, cb) = if (rb.isAccentAlt) Triple(0.88f, 0.22f, 0.20f) else Triple(0.94f, 0.95f, 0.97f)
                    addOrientedPrism(mb, x0, y0, z0, x1, y1, z1, rx, rz, fx, fz, rb.halfThickness * 0.82f, 0.92f, 1.14f, cr, cg, cb, metallic = 0.10f, roughness = 0.50f)
                }
                else -> {
                    // Galvanized steel highway guardrail beam + support posts + amber reflectors
                    addOrientedPrism(mb, x0, y0, z0, x1, y1, z1, rx, rz, fx, fz, rb.halfThickness * 0.52f, 0.48f, 0.94f, 0.76f, 0.80f, 0.85f, metallic = 0.76f, roughness = 0.30f)
                    val midY = world.getTerrainHeight(rb.x, rb.z)
                    mb.addBox(x0, y0 + 0.50f, z0, 0.28f, 1.00f, 0.28f, 0.34f, 0.38f, 0.44f, metallic = 0.70f, roughness = 0.42f)
                    mb.addBox(rb.x, midY + 0.50f, rb.z, 0.28f, 1.00f, 0.28f, 0.34f, 0.38f, 0.44f, metallic = 0.70f, roughness = 0.42f)
                    mb.addBox(x1, y1 + 0.50f, z1, 0.28f, 1.00f, 0.28f, 0.34f, 0.38f, 0.44f, metallic = 0.70f, roughness = 0.42f)
                    mb.addBox(rb.x, midY + 0.98f, rb.z, 0.18f, 0.12f, 0.18f, 1.0f, 0.72f, 0.12f, emissive = 0.35f)
                }
            }
        }
        return mb.buildRawData()
    }

    private fun addOrientedPrism(
        mb: MeshBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        rx: Float, rz: Float,
        fx: Float, fz: Float,
        halfThick: Float,
        botOffset: Float,
        topOffset: Float,
        r: Float, g: Float, b: Float,
        metallic: Float,
        roughness: Float
    ) {
        val ox = rx * halfThick
        val oz = rz * halfThick
        val b0L = Vec3(x0 - ox, y0 + botOffset, z0 - oz)
        val b0R = Vec3(x0 + ox, y0 + botOffset, z0 + oz)
        val t0L = Vec3(x0 - ox, y0 + topOffset, z0 - oz)
        val t0R = Vec3(x0 + ox, y0 + topOffset, z0 + oz)
        val b1L = Vec3(x1 - ox, y1 + botOffset, z1 - oz)
        val b1R = Vec3(x1 + ox, y1 + botOffset, z1 + oz)
        val t1L = Vec3(x1 - ox, y1 + topOffset, z1 - oz)
        val t1R = Vec3(x1 + ox, y1 + topOffset, z1 + oz)

        mb.addQuad(b0L, b1L, t1L, t0L, r, g, b, metallic = metallic, roughness = roughness, customNormal = Vec3(-rx, 0f, -rz))
        mb.addQuad(b1R, b0R, t0R, t1R, r, g, b, metallic = metallic, roughness = roughness, customNormal = Vec3(rx, 0f, rz))
        mb.addQuad(t0L, t1L, t1R, t0R, r * 1.04f, g * 1.04f, b * 1.04f, metallic = metallic, roughness = roughness, customNormal = Vec3.UP)
        mb.addQuad(b0R, b0L, t0L, t0R, r * 0.88f, g * 0.88f, b * 0.88f, metallic = metallic, roughness = roughness, customNormal = Vec3(-fx, 0f, -fz))
        mb.addQuad(b1L, b1R, t1R, t1L, r * 0.88f, g * 0.88f, b * 0.88f, metallic = metallic, roughness = roughness, customNormal = Vec3(fx, 0f, fz))
    }

    private fun buildLampPostRaw(): RawMeshData {
        val mb = MeshBuilder()
        mb.addCylinderY(0f, 0f, 0f, 0.14f, 0.10f, 6.2f, 6, 0.22f, 0.24f, 0.27f, metallic = 0.7f, roughness = 0.4f)
        mb.addBox(0.8f, 6.1f, 0f, 1.8f, 0.14f, 0.22f, 0.22f, 0.24f, 0.27f, metallic = 0.7f, roughness = 0.4f)
        return mb.buildRawData()
    }

    private fun buildLampBulbRaw(): RawMeshData {
        val mb = MeshBuilder()
        mb.addBox(1.5f, 5.95f, 0f, 0.5f, 0.12f, 0.32f, 1.0f, 0.86f, 0.56f, emissive = 1.0f)
        return mb.buildRawData()
    }

    private fun buildCheckpointRaw(): RawMeshData {
        val mb = MeshBuilder()
        mb.addBox(-4.5f, 2.5f, 0f, 0.45f, 5.0f, 0.45f, 0.0f, 0.90f, 1.0f, emissive = 0.9f)
        mb.addBox(4.5f, 2.5f, 0f, 0.45f, 5.0f, 0.45f, 0.0f, 0.90f, 1.0f, emissive = 0.9f)
        mb.addBox(0f, 5.0f, 0f, 9.6f, 0.55f, 0.55f, 0.0f, 0.90f, 1.0f, emissive = 0.95f)
        return mb.buildRawData()
    }
}
