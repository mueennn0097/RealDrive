package com.example.engine

import com.example.vehicles.SpoilerType
import com.example.vehicles.VehicleCustomization
import com.example.vehicles.VehicleSpec

data class VehicleAddonMeshes(
    val spoiler: GlMesh?,
    val headlightGlow: GlMesh,
    val taillightGlow: GlMesh
) {
    fun dispose() {
        spoiler?.dispose()
        headlightGlow.dispose()
        taillightGlow.dispose()
    }
}

object VehicleMeshFactory {
    fun buildAddonMeshes(spec: VehicleSpec, custom: VehicleCustomization): VehicleAddonMeshes {
        val l = spec.bodyLength
        val w = spec.bodyWidth
        val h = spec.bodyHeight
        val hl = l * 0.5f

        val rearDeckY = h * 0.64f
        val spoilerMesh = when (custom.spoiler) {
            SpoilerType.NONE -> null
            SpoilerType.LIP -> MeshBuilder().apply {
                addBox(0f, rearDeckY + 0.02f, -hl + 0.14f, w * 0.68f, 0.035f, 0.12f, 0.07f, 0.07f, 0.09f, metallic = 0.45f, roughness = 0.25f)
            }.buildGlMesh()
            SpoilerType.GT_WING -> MeshBuilder().apply {
                addBox(-w * 0.22f, rearDeckY + 0.11f, -hl + 0.18f, 0.035f, 0.20f, 0.12f, 0.07f, 0.07f, 0.08f, metallic = 0.55f, roughness = 0.30f)
                addBox(w * 0.22f, rearDeckY + 0.11f, -hl + 0.18f, 0.035f, 0.20f, 0.12f, 0.07f, 0.07f, 0.08f, metallic = 0.55f, roughness = 0.30f)
                addBox(0f, rearDeckY + 0.22f, -hl + 0.14f, w * 0.78f, 0.035f, 0.22f, 0.09f, 0.09f, 0.11f, metallic = 0.65f, roughness = 0.22f)
            }.buildGlMesh()
            SpoilerType.CARBON_SWAN -> MeshBuilder().apply {
                addBox(-w * 0.18f, rearDeckY + 0.15f, -hl + 0.20f, 0.035f, 0.28f, 0.15f, 0.06f, 0.06f, 0.08f, metallic = 0.4f, roughness = 0.35f)
                addBox(w * 0.18f, rearDeckY + 0.15f, -hl + 0.20f, 0.035f, 0.28f, 0.15f, 0.06f, 0.06f, 0.08f, metallic = 0.4f, roughness = 0.35f)
                addBox(0f, rearDeckY + 0.30f, -hl + 0.10f, w * 0.84f, 0.04f, 0.26f, 0.08f, 0.08f, 0.10f, metallic = 0.5f, roughness = 0.24f)
            }.buildGlMesh()
        }

        // Professionally recessed multi-element headlight assemblies (Projector lens + DRL accent)
        val hlColor = custom.headlightStyle
        val hlMb = MeshBuilder().apply {
            val hy = (spec.wheelRadius + h * 0.26f).coerceIn(0.45f, h * 0.7f)
            for (sx in listOf(-1f, 1f)) {
                // Main projector beam housing inset flush into front fascia
                addBox(sx * w * 0.31f, hy, hl - 0.035f, 0.20f, 0.065f, 0.045f, hlColor.r, hlColor.g, hlColor.b, metallic = 0.85f, roughness = 0.12f, emissive = 1.0f)
                // DRL LED strip accent
                addBox(sx * w * 0.31f, hy + 0.04f, hl - 0.03f, 0.18f, 0.015f, 0.02f, 0.95f, 0.96f, 1.0f, metallic = 0.90f, roughness = 0.10f, emissive = 1.2f)
            }
        }

        // Professionally recessed multi-element taillight assemblies (Brake/running red LED + indicator)
        val tlShade = if (custom.smokedTaillights) 0.45f else 1.0f
        val tlMb = MeshBuilder().apply {
            val ty = (spec.wheelRadius + h * 0.32f).coerceIn(0.50f, h * 0.78f)
            for (sx in listOf(-1f, 1f)) {
                // Main red translucent running & brake light module
                addBox(sx * w * 0.31f, ty, -hl + 0.035f, 0.22f, 0.06f, 0.045f, 1.0f * tlShade, 0.08f * tlShade, 0.06f * tlShade, metallic = 0.20f, roughness = 0.18f, emissive = 0.95f)
                // Amber turn signal / clear reverse strip
                addBox(sx * w * 0.31f, ty - 0.035f, -hl + 0.038f, 0.18f, 0.018f, 0.03f, 0.98f, 0.65f, 0.10f, metallic = 0.25f, roughness = 0.20f, emissive = 0.80f)
            }
        }

        return VehicleAddonMeshes(
            spoiler = spoilerMesh,
            headlightGlow = hlMb.buildGlMesh(),
            taillightGlow = tlMb.buildGlMesh()
        )
    }
}
