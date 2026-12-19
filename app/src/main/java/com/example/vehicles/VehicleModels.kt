package com.example.vehicles

import com.squareup.moshi.JsonClass

enum class VehicleCategory(val displayName: String) {
    DAILY_DRIVER("Daily Drivers"),
    SPORTS("Sports Cars"),
    HYPERCAR("Hypercars"),
    MUSCLE("Muscle Cars"),
    LUXURY("Luxury Cars"),
    OFF_ROAD("Off-Road")
}

enum class Drivetrain(val label: String, val frontSplit: Float, val rearSplit: Float) {
    FWD("FWD", 1.0f, 0.0f),
    RWD("RWD", 0.0f, 1.0f),
    AWD("AWD", 0.38f, 0.62f)
}

enum class EngineAudioProfile {
    I4_TURBO,
    V6_TWIN_TURBO,
    V8_MUSCLE,
    V8_EXOTIC,
    V10_SCREAMER,
    V12_TRACK,
    HYBRID_HYPER
}

enum class BodySilhouette {
    HATCHBACK,
    SEDAN,
    COUPE_SPORTS,
    SUPERCAR_MID,
    HYPERCAR_AERO,
    MUSCLE_COUP,
    LUXURY_SUV,
    OFFROAD_4X4,
    PICKUP_BAJA,
    DESERT_BUGGY
}

@JsonClass(generateAdapter = true)
data class VehicleSpec(
    val id: String,
    val name: String,
    val manufacturerStyle: String,
    val category: VehicleCategory,
    val silhouette: BodySilhouette,
    val price: Int,
    val unlockLevel: Int,
    val massKg: Float,
    val horsepower: Float,
    val torqueNm: Float,
    val engineConfig: String,
    val audioProfile: EngineAudioProfile,
    val drivetrain: Drivetrain,
    val gearRatios: List<Float>,
    val finalDrive: Float,
    val redlineRpm: Float,
    val idleRpm: Float,
    val topSpeedKmh: Float,
    val zeroToHundredSec: Float,
    val brakingPower: Float,
    val steeringResponse: Float,
    val suspensionStiffness: Float,
    val suspensionDamping: Float,
    val rideHeight: Float,
    val tireGrip: Float,
    val dragCoefficient: Float,
    val downforceFactor: Float,
    val fuelCapacityLiters: Float,
    val fuelBurnRate: Float,
    val wheelbase: Float,
    val trackWidth: Float,
    val bodyLength: Float,
    val bodyWidth: Float,
    val bodyHeight: Float,
    val defaultColorHex: Long,
    val assetPath: String = "vehicles/${id}.glb",
    val wheelRadius: Float = 0.35f,
    val isOffroadTires: Boolean = false
)

enum class PaintFinish(val label: String, val metallic: Float, val roughness: Float) {
    METALLIC("Metallic", 0.85f, 0.18f),
    PEARL("Pearl", 0.72f, 0.12f),
    MATTE("Matte", 0.10f, 0.68f),
    SATIN("Satin", 0.42f, 0.38f),
    GLOSS("Gloss", 0.25f, 0.14f)
}

enum class WheelStyle(val label: String) {
    FIVE_SPOKE("5-Spoke Alloy"),
    MESH_FORGED("Forged Mesh"),
    DEEP_DISH("Deep Dish"),
    TURBOFAN("Aero Turbofan"),
    RALLY_BEADLOCK("Rally Beadlock")
}

enum class TireCompound(val label: String, val gripBonus: Float, val priceDc: Int) {
    STREET("Street Sport", 0.0f, 0),
    SPORT("Semi-Slick Pro", 0.06f, 950),
    TRACK_SLICK("Apex Track Slick", 0.13f, 1850),
    ALL_TERRAIN("Baja All-Terrain", 0.05f, 1100)
}

enum class ExhaustStyle(val label: String, val hpBonus: Float, val priceDc: Int) {
    STOCK("Factory Twin", 0.0f, 0),
    DUAL_TITANIUM("Dual Titanium", 0.015f, 750),
    QUAD_CARBON("Quad Carbon Race", 0.03f, 1450)
}

enum class SpoilerType(val label: String, val downforceBonus: Float) {
    NONE("Stock / Clean", 0f),
    LIP("Carbon Lip", 0.08f),
    GT_WING("GT Track Wing", 0.22f),
    CARBON_SWAN("Swan-Neck Aero", 0.34f)
}

enum class AeroKitType(val label: String) {
    STOCK("Factory Trim"),
    STREET("Street Sport"),
    TRACK("Widebody Track")
}

enum class HeadlightStyle(val label: String, val r: Float, val g: Float, val b: Float) {
    HALOGEN("Warm Halogen", 1.0f, 0.92f, 0.76f),
    XENON("Ice Xenon", 0.82f, 0.95f, 1.0f),
    MATRIX_LASER("Matrix Cyan", 0.65f, 0.92f, 1.0f)
}

enum class DecalStyle(val label: String) {
    NONE("None"),
    RACING_STRIPES("Twin Racing Stripes"),
    SIDE_LIVERY("Motorsport Side Stripe")
}

@JsonClass(generateAdapter = true)
data class VehicleCustomization(
    val paintColorHex: Long = 0xFF1E88E5L,
    val paintFinish: PaintFinish = PaintFinish.METALLIC,
    val wheelStyle: WheelStyle = WheelStyle.FIVE_SPOKE,
    val wheelColorHex: Long = 0xFFD0D7E2L,
    val tireCompound: TireCompound = TireCompound.STREET,
    val exhaustStyle: ExhaustStyle = ExhaustStyle.STOCK,
    val windowTint: Float = 0.45f,
    val spoiler: SpoilerType = SpoilerType.NONE,
    val bumperKit: AeroKitType = AeroKitType.STOCK,
    val sideSkirts: AeroKitType = AeroKitType.STOCK,
    val headlightStyle: HeadlightStyle = HeadlightStyle.XENON,
    val smokedTaillights: Boolean = false,
    val decalStyle: DecalStyle = DecalStyle.NONE,
    val licensePlate: String = "REAL-01"
)

enum class UpgradeSlot(val displayName: String, val baseCost: Int) {
    ENGINE("Engine Internals", 1800),
    TURBO("Turbo / Supercharger", 2200),
    EXHAUST("Titanium Exhaust", 1100),
    ECU("ECU Remap", 1400),
    TRANSMISSION("Race Transmission", 1600),
    DIFFERENTIAL("Limited-Slip Diff", 1300),
    BRAKES("Carbon-Ceramic Brakes", 1400),
    SUSPENSION("Coilover Suspension", 1500),
    TIRES("Performance Tires", 1200),
    WEIGHT_REDUCTION("Carbon Weight Reduction", 1700);

    fun costForNextStage(currentStage: Int): Int = baseCost * (currentStage + 1)
}

@JsonClass(generateAdapter = true)
data class VehicleUpgrades(
    val engineStage: Int = 0,
    val turboStage: Int = 0,
    val exhaustStage: Int = 0,
    val ecuStage: Int = 0,
    val transmissionStage: Int = 0,
    val differentialStage: Int = 0,
    val brakesStage: Int = 0,
    val suspensionStage: Int = 0,
    val tiresStage: Int = 0,
    val weightStage: Int = 0
) {
    fun stageOf(slot: UpgradeSlot): Int = when (slot) {
        UpgradeSlot.ENGINE -> engineStage
        UpgradeSlot.TURBO -> turboStage
        UpgradeSlot.EXHAUST -> exhaustStage
        UpgradeSlot.ECU -> ecuStage
        UpgradeSlot.TRANSMISSION -> transmissionStage
        UpgradeSlot.DIFFERENTIAL -> differentialStage
        UpgradeSlot.BRAKES -> brakesStage
        UpgradeSlot.SUSPENSION -> suspensionStage
        UpgradeSlot.TIRES -> tiresStage
        UpgradeSlot.WEIGHT_REDUCTION -> weightStage
    }

    fun withStage(slot: UpgradeSlot, stage: Int): VehicleUpgrades {
        val s = stage.coerceIn(0, 3)
        return when (slot) {
            UpgradeSlot.ENGINE -> copy(engineStage = s)
            UpgradeSlot.TURBO -> copy(turboStage = s)
            UpgradeSlot.EXHAUST -> copy(exhaustStage = s)
            UpgradeSlot.ECU -> copy(ecuStage = s)
            UpgradeSlot.TRANSMISSION -> copy(transmissionStage = s)
            UpgradeSlot.DIFFERENTIAL -> copy(differentialStage = s)
            UpgradeSlot.BRAKES -> copy(brakesStage = s)
            UpgradeSlot.SUSPENSION -> copy(suspensionStage = s)
            UpgradeSlot.TIRES -> copy(tiresStage = s)
            UpgradeSlot.WEIGHT_REDUCTION -> copy(weightStage = s)
        }
    }

    fun totalStages(): Int = engineStage + turboStage + exhaustStage + ecuStage +
        transmissionStage + differentialStage + brakesStage + suspensionStage + tiresStage + weightStage
}

data class EffectiveVehicleStats(
    val horsepower: Float,
    val torqueNm: Float,
    val massKg: Float,
    val topSpeedKmh: Float,
    val zeroToHundredSec: Float,
    val brakingPower: Float,
    val tireGrip: Float,
    val suspensionStiffness: Float,
    val downforceFactor: Float,
    val shiftTimeSec: Float,
    val differentialLock: Float,
    val performanceIndex: Int
)

@JsonClass(generateAdapter = true)
data class OwnedVehicleRecord(
    val vehicleId: String,
    val customization: VehicleCustomization,
    val upgrades: VehicleUpgrades = VehicleUpgrades(),
    val fuelLiters: Float,
    val tireWear: Float = 1.0f,
    val bodyCondition: Float = 1.0f,
    val engineCondition: Float = 1.0f,
    val odometerKm: Float = 0f,
    val upgradeHistory: List<String> = emptyList(),
    val purchasedAtEpochMs: Long = System.currentTimeMillis()
)
