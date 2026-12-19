package com.example.weather

import com.example.engine.MathUtils
import com.example.engine.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class WeatherType(
    val displayName: String,
    val gripMultiplier: Float,
    val visibilityFogDensity: Float,
    val rainIntensity: Float,
    val cloudFactor: Float,
    val windGain: Float
) {
    CLEAR("Clear", 1.00f, 0.00055f, 0.0f, 0.05f, 0.15f),
    CLOUDY("Cloudy", 0.98f, 0.00095f, 0.0f, 0.55f, 0.28f),
    RAIN("Rain", 0.80f, 0.00175f, 0.55f, 0.80f, 0.48f),
    HEAVY_RAIN("Heavy Rain", 0.68f, 0.00280f, 0.95f, 0.95f, 0.72f),
    FOG("Dense Fog", 0.90f, 0.00520f, 0.0f, 0.85f, 0.22f),
    THUNDERSTORM("Thunderstorm", 0.64f, 0.00330f, 1.0f, 1.0f, 0.90f)
}

enum class TimePhase(val label: String) {
    SUNRISE("Sunrise"),
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    SUNSET("Sunset"),
    NIGHT("Night")
}

data class EnvironmentState(
    val timeOfDayHours: Float = 14.0f, // Bright daytime window (10.0..16.0)
    val autoTimeCycle: Boolean = false,
    val weather: WeatherType = WeatherType.CLEAR,
    val targetWeather: WeatherType = WeatherType.CLEAR,
    val weatherTransition: Float = 1f,
    val autoWeather: Boolean = false,
    val roadWetness: Float = 0f,
    val lightningFlash: Float = 0f,
    val wiperPhase: Float = 0f
) {
    private fun safeDayHour(): Float = timeOfDayHours.takeIf { it in 10.0f..16.0f } ?: 14.0f

    fun timePhase(): TimePhase = if (safeDayHour() < 12.0f) TimePhase.MORNING else TimePhase.AFTERNOON

    fun nightFactor(): Float = 0f

    fun isStreetlightsActive(): Boolean = false

    fun effectiveGripMultiplier(): Float = 1.0f

    fun effectiveRainIntensity(): Float = 0f

    fun effectiveFogDensity(): Float = 0.00038f

    fun effectiveCloudFactor(): Float = 0.05f

    fun sunDirection(): Vec3 {
        val h = safeDayHour()
        val angle = ((h - 6f) / 24f) * 2f * PI.toFloat()
        val sy = sin(angle).coerceAtLeast(0.55f)
        val sx = cos(angle)
        return Vec3(sx, sy, 0.35f).normalized()
    }

    fun sunColor(): Vec3 = Vec3(1.06f, 1.02f, 0.95f)

    fun skyZenithColor(): Vec3 = Vec3(0.18f, 0.48f, 0.88f)

    fun skyHorizonColor(): Vec3 = Vec3(0.64f, 0.80f, 0.95f)

    fun formattedTime(): String {
        val safe = safeDayHour()
        val h = safe.toInt().coerceIn(10, 16)
        val m = ((safe - h) * 60f).toInt().coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }
}

class EnvironmentController {
    fun update(state: EnvironmentState, dt: Float): EnvironmentState {
        var nextTime = state.timeOfDayHours.takeIf { it in 10.0f..16.0f } ?: 14.0f
        if (state.autoTimeCycle) {
            nextTime += dt * 0.015f
            if (nextTime > 15.8f) nextTime = 10.2f
        }

        return state.copy(
            timeOfDayHours = nextTime,
            autoTimeCycle = state.autoTimeCycle,
            weather = WeatherType.CLEAR,
            targetWeather = WeatherType.CLEAR,
            weatherTransition = 1f,
            autoWeather = false,
            roadWetness = 0f,
            lightningFlash = 0f,
            wiperPhase = 0f
        )
    }
}
