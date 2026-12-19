package com.example.save

import com.example.economy.CoinTransaction
import com.example.economy.PlayerStatsRecord
import com.example.physics.DrivingMode
import com.example.physics.TransmissionMode
import com.example.vehicles.OwnedVehicleRecord
import com.example.vehicles.VehicleCatalog
import com.example.vehicles.VehicleCustomization
import com.squareup.moshi.JsonClass

enum class AppThemeMode(val label: String, val subtitle: String) {
    PREMIUM_DARK("Premium Dark", "Graphite & metallic charcoal with luminous highlights"),
    PREMIUM_LIGHT("Premium Light", "Pearl white & titanium silver with crisp contrast")
}

enum class ShowroomEnvironment(val label: String, val subtitle: String) {
    LUXURY_INDOOR("Luxury Indoor Showroom", "Warm studio softboxes & polished floor"),
    GLASS_PAVILION("Glass Automotive Pavilion", "Sunlit glass atrium & bright reflections"),
    MOTORSPORT_WORKSHOP("Motorsport Workshop", "Precision race bay & pit lighting"),
    UNDERGROUND_GARAGE("Underground Garage", "Architectural vault & accent light bars"),
    OUTDOOR_DISPLAY("Outdoor Automotive Display", "Open-air sunlit concourse & sky")
}

enum class GarageCameraPreset(
    val label: String,
    val yawRad: Float,
    val pitchRad: Float,
    val distMultiplier: Float
) {
    THREE_QUARTER("3/4 View", 0.68f, 0.21f, 1.00f),
    FRONT("Front", 0.0f, 0.14f, 0.90f),
    REAR("Rear", 3.14159f, 0.18f, 0.92f),
    SIDE("Side", 1.5708f, 0.12f, 1.06f),
    INTERIOR("Interior", 0.32f, 0.06f, 0.42f)
}

enum class GraphicsPreset(
    val label: String,
    val resolutionScale: Float,
    val drawDistance: Float,
    val enableShadows: Boolean,
    val enableReflections: Boolean,
    val enableMotionBlur: Boolean,
    val enableAntiAliasing: Boolean
) {
    LOW("Low", 0.65f, 360f, false, false, false, false),
    MEDIUM("Medium", 0.80f, 520f, true, false, false, false),
    HIGH("High", 0.95f, 750f, true, true, true, true),
    ULTRA("Ultra", 1.00f, 1050f, true, true, true, true)
}

enum class TouchControlStyle(val label: String) {
    BUTTONS("Touch Pedals & Arrows"),
    STEERING_WHEEL("Virtual Steering Wheel")
}

enum class SpeedUnit(val label: String, val shortLabel: String, val multiplierFromKmh: Float) {
    KMH("Kilometers / Hour", "KM/H", 1.0f),
    MPH("Miles / Hour", "MPH", 0.621371f)
}

enum class HudLayoutMode(val label: String, val description: String) {
    FULL("Full Telemetry", "All telemetry, minimap & quick assists"),
    PRO("Track Pro", "Speed, RPM, gear & race timing focus"),
    MINIMAL("Minimalist", "Clean windshield view with essentials")
}

enum class InputControlMode(val label: String) {
    AUTO("Auto Detect"),
    TOUCH("Touchscreen"),
    GAMEPAD("Controller"),
    KEYBOARD("Keyboard")
}

@JsonClass(generateAdapter = true)
data class GameSettings(
    val themeMode: AppThemeMode = AppThemeMode.PREMIUM_DARK,
    val highContrastUi: Boolean = false,
    val showroomEnvironment: ShowroomEnvironment = ShowroomEnvironment.LUXURY_INDOOR,
    val graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    val resolutionScale: Float = 0.95f,
    val fpsLimit: Int = 60,
    val shadowsEnabled: Boolean = true,
    val reflectionsEnabled: Boolean = true,
    val motionBlurEnabled: Boolean = true,
    val antiAliasingEnabled: Boolean = true,
    val masterVolume: Float = 0.80f,
    val musicVolume: Float = 0.55f,
    val engineVolume: Float = 0.85f,
    val sfxVolume: Float = 0.80f,
    val environmentVolume: Float = 0.75f,
    val uiAudioEnabled: Boolean = true,
    val touchControlStyle: TouchControlStyle = TouchControlStyle.BUTTONS,
    val inputControlMode: InputControlMode = InputControlMode.AUTO,
    val steeringSensitivity: Float = 1.0f,
    val steeringAssistance: Float = 0.25f,
    val cameraSensitivity: Float = 1.0f,
    val cameraDistance: Float = 1.0f,
    val cameraShakeEnabled: Boolean = true,
    val cameraFovOffset: Float = 0f,
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val hudLayoutMode: HudLayoutMode = HudLayoutMode.FULL,
    val hudScale: Float = 1.0f,
    val hudShowMinimap: Boolean = true,
    val hudShowTelemetry: Boolean = true,
    val hudShowAssists: Boolean = true,
    val fullscreenMode: Boolean = true,
    val language: String = "English",
    val drivingMode: DrivingMode = DrivingMode.SIMULATION,
    val transmissionMode: TransmissionMode = TransmissionMode.AUTOMATIC,
    val absEnabled: Boolean = true,
    val tcsEnabled: Boolean = true,
    val escEnabled: Boolean = true
)

@JsonClass(generateAdapter = true)
data class SaveGamePayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val savedAtEpochMs: Long = System.currentTimeMillis(),
    val playerLevel: Int = 1,
    val totalXp: Int = 0,
    val coins: Int = 18000,
    val selectedVehicleId: String = "urban_pulse_hatch",
    val ownedVehicles: List<OwnedVehicleRecord> = listOf(
        VehicleCatalog.byId("urban_pulse_hatch").let { spec ->
            OwnedVehicleRecord(
                vehicleId = spec.id,
                customization = VehicleCustomization(paintColorHex = spec.defaultColorHex),
                fuelLiters = spec.fuelCapacityLiters
            )
        }
    ),
    val completedEventIds: Set<String> = emptySet(),
    val personalBestTimesSec: Map<String, Float> = emptyMap(),
    val discoveredRegions: Set<String> = setOf("MEGACITY", "COASTAL_HIGHWAY", "COUNTRYSIDE", "MOTORSPORT_DISTRICT", "MOUNTAIN_REGION", "DESERT"),
    val discoveredLandmarks: Set<String> = setOf("lm_mc_garage", "lm_mc_fuel", "lm_mc_repair", "lm_mc_parking", "lm_mc_race"),
    val unlockedAchievements: Set<String> = emptySet(),
    val claimedDailyChallengeIds: Set<String> = emptySet(),
    val lastDailyRewardEpochDay: Long = 0L,
    val lastDailyRewardDate: String = "",
    val missionStatuses: Map<String, String> = emptyMap(),
    val missionProgress: Map<String, Float> = emptyMap(),
    val claimedMissionIds: Set<String> = emptySet(),
    val activeMissionId: String? = null,
    val stats: PlayerStatsRecord = PlayerStatsRecord(),
    val transactions: List<CoinTransaction> = listOf(
        CoinTransaction("tx_init", "Welcome Career Grant", 18000, 18000)
    ),
    val playerX: Float = 0f,
    val playerZ: Float = 28f,
    val playerYawRad: Float = 0f,
    val timeOfDayHours: Float = 14.2f,
    val settings: GameSettings = GameSettings()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
