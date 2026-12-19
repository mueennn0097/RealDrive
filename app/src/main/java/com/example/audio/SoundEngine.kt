package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.vehicles.EngineAudioProfile
import com.example.world.SurfaceType
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class UiSfx {
    CLICK,
    NAVIGATE,
    CONFIRM,
    ERROR,
    LEVEL_UP,
    ACHIEVEMENT,
    COUNTDOWN_TICK,
    RACE_GO
}

data class AudioTelemetry(
    val rpm: Float = 850f,
    val redlineRpm: Float = 7200f,
    val throttle: Float = 0f,
    val speedKmh: Float = 0f,
    val tireSlip: Float = 0f,
    val surface: SurfaceType = SurfaceType.ASPHALT,
    val rainIntensity: Float = 0f,
    val braking: Boolean = false,
    val profile: EngineAudioProfile = EngineAudioProfile.I4_TURBO,
    val masterVolume: Float = 0.8f,
    val engineVolume: Float = 0.85f,
    val sfxVolume: Float = 0.8f,
    val environmentVolume: Float = 0.75f,
    val uiAudioEnabled: Boolean = true,
    val isDriving: Boolean = false,
    val hornActive: Boolean = false,
    val indicatorActive: Boolean = false
)

private data class ActiveUiTone(
    val freqHz: Float,
    val freqEndHz: Float,
    val durationSamples: Int,
    var cursor: Int = 0,
    val amplitude: Float = 0.25f,
    var phase: Double = 0.0
)

class SoundEngine {
    private val sampleRate = 22050
    private var track: AudioTrack? = null
    private var worker: Thread? = null

    @Volatile
    private var running = false

    @Volatile
    var telemetry = AudioTelemetry()

    @Volatile
    private var collisionImpulse = 0f

    @Volatile
    private var shiftPopImpulse = 0f

    private val uiQueue = ConcurrentLinkedQueue<ActiveUiTone>()

    fun triggerCollision(intensity: Float) {
        collisionImpulse = (collisionImpulse + intensity).coerceAtMost(1.0f)
    }

    fun triggerGearShift() {
        shiftPopImpulse = 0.8f
    }

    fun triggerUiSound(sfx: UiSfx) {
        if (!telemetry.uiAudioEnabled || telemetry.masterVolume <= 0.01f) return
        when (sfx) {
            UiSfx.CLICK -> uiQueue.add(ActiveUiTone(780f, 920f, (sampleRate * 0.040f).toInt(), amplitude = 0.16f))
            UiSfx.NAVIGATE -> uiQueue.add(ActiveUiTone(520f, 680f, (sampleRate * 0.055f).toInt(), amplitude = 0.15f))
            UiSfx.CONFIRM -> {
                uiQueue.add(ActiveUiTone(620f, 880f, (sampleRate * 0.075f).toInt(), amplitude = 0.20f))
                uiQueue.add(ActiveUiTone(880f, 1180f, (sampleRate * 0.095f).toInt(), cursor = -(sampleRate * 0.05f).toInt(), amplitude = 0.18f))
            }
            UiSfx.ERROR -> uiQueue.add(ActiveUiTone(320f, 210f, (sampleRate * 0.12f).toInt(), amplitude = 0.22f))
            UiSfx.LEVEL_UP -> {
                uiQueue.add(ActiveUiTone(523f, 659f, (sampleRate * 0.11f).toInt(), amplitude = 0.22f))
                uiQueue.add(ActiveUiTone(784f, 1046f, (sampleRate * 0.18f).toInt(), cursor = -(sampleRate * 0.08f).toInt(), amplitude = 0.24f))
            }
            UiSfx.ACHIEVEMENT -> {
                uiQueue.add(ActiveUiTone(659f, 987f, (sampleRate * 0.14f).toInt(), amplitude = 0.20f))
            }
            UiSfx.COUNTDOWN_TICK -> uiQueue.add(ActiveUiTone(540f, 540f, (sampleRate * 0.12f).toInt(), amplitude = 0.26f))
            UiSfx.RACE_GO -> uiQueue.add(ActiveUiTone(880f, 1175f, (sampleRate * 0.24f).toInt(), amplitude = 0.30f))
        }
    }

    fun start() {
        if (running) return
        running = true
        worker = Thread {
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track = audioTrack
                audioTrack.play()

                val buffer = ShortArray(512)
                var phase1 = 0.0
                var phase2 = 0.0
                var phaseTurbo = 0.0
                var phaseHorn = 0.0
                var indicatorTimer = 0f
                val activeTones = mutableListOf<ActiveUiTone>()

                while (running) {
                    while (true) {
                        val next = uiQueue.poll() ?: break
                        if (activeTones.size < 6) activeTones.add(next)
                    }

                    val t = telemetry
                    if ((!t.isDriving && activeTones.isEmpty()) || t.masterVolume <= 0.01f) {
                        activeTones.clear()
                        buffer.fill(0)
                        audioTrack.write(buffer, 0, buffer.size)
                        Thread.sleep(20)
                        continue
                    }

                    val rpmNorm = (t.rpm / t.redlineRpm).coerceIn(0.08f, 1.0f)
                    val baseHz = when (t.profile) {
                        EngineAudioProfile.I4_TURBO -> 28f + rpmNorm * 145f
                        EngineAudioProfile.V6_TWIN_TURBO -> 32f + rpmNorm * 165f
                        EngineAudioProfile.V8_MUSCLE -> 22f + rpmNorm * 115f
                        EngineAudioProfile.V8_EXOTIC -> 36f + rpmNorm * 185f
                        EngineAudioProfile.V10_SCREAMER -> 42f + rpmNorm * 225f
                        EngineAudioProfile.V12_TRACK -> 46f + rpmNorm * 255f
                        EngineAudioProfile.HYBRID_HYPER -> 38f + rpmNorm * 200f
                    }

                    val twoPi = 2.0 * PI
                    val invSr = 1.0 / sampleRate
                    val engGain = t.masterVolume * t.engineVolume * (0.28f + 0.35f * t.throttle + 0.25f * rpmNorm)
                    val sfxGain = t.masterVolume * t.sfxVolume
                    val envGain = t.masterVolume * t.environmentVolume

                    for (i in buffer.indices) {
                        var sample = 0.0
                        if (t.isDriving) {
                            phase1 = (phase1 + twoPi * baseHz * invSr) % twoPi
                            phase2 = (phase2 + twoPi * (baseHz * 2.0) * invSr) % twoPi
                            phaseTurbo = (phaseTurbo + twoPi * (1400f + rpmNorm * 3200f) * invSr) % twoPi

                            var eng = sin(phase1) * 0.55 + sin(phase2) * 0.30 + sin(phase1 * 3.0) * 0.15
                            if (t.profile == EngineAudioProfile.V8_MUSCLE) {
                                eng += sin(phase1 * 0.5) * 0.38
                            }
                            if (t.profile == EngineAudioProfile.I4_TURBO ||
                                t.profile == EngineAudioProfile.V6_TWIN_TURBO ||
                                t.profile == EngineAudioProfile.HYBRID_HYPER
                            ) {
                                eng += sin(phaseTurbo) * (0.08 * t.throttle * rpmNorm)
                            }
                            sample += eng * engGain

                            val noise = Random.nextDouble(-1.0, 1.0)
                            if (t.tireSlip > 0.15f && (t.surface == SurfaceType.ASPHALT || t.surface == SurfaceType.CONCRETE || t.surface == SurfaceType.WET_ASPHALT || t.surface == SurfaceType.SIDEWALK)) {
                                val screech = sin(phaseTurbo * 1.4) * 0.35 + noise * 0.25
                                sample += screech * t.tireSlip * sfxGain * 0.35
                            }

                            if ((t.surface == SurfaceType.GRAVEL || t.surface == SurfaceType.SAND || t.surface == SurfaceType.MUD || t.surface == SurfaceType.GRASS || t.surface == SurfaceType.DIRT) && t.speedKmh > 6f) {
                                sample += noise * (t.speedKmh / 140f).coerceAtMost(0.4f) * envGain * 0.30
                            }

                            val windLevel = (t.speedKmh / 280f).coerceIn(0f, 0.35f) + t.rainIntensity * 0.22f
                            sample += noise * windLevel * envGain * 0.22

                            if (t.braking && t.speedKmh > 18f) {
                                sample += sin(phaseTurbo * 2.1) * 0.03 * sfxGain
                            }

                            if (t.hornActive) {
                                phaseHorn = (phaseHorn + twoPi * 410.0 * invSr) % twoPi
                                sample += (sin(phaseHorn) * 0.5 + sin(phaseHorn * 1.25) * 0.5) * sfxGain * 0.45
                            }

                            if (t.indicatorActive) {
                                indicatorTimer += invSr.toFloat()
                                if (indicatorTimer % 0.65f < 0.014f) {
                                    sample += 0.22 * sfxGain
                                }
                            }

                            if (shiftPopImpulse > 0.01f) {
                                sample += noise * shiftPopImpulse * engGain * 0.55
                                shiftPopImpulse *= 0.992f
                            }

                            if (collisionImpulse > 0.01f) {
                                sample += (sin(phase1 * 0.4) * 0.5 + noise * 0.5) * collisionImpulse * sfxGain * 0.95
                                collisionImpulse *= 0.996f
                            }
                        }

                        // Mix subtle UI/event tones
                        val it = activeTones.iterator()
                        while (it.hasNext()) {
                            val tone = it.next()
                            if (tone.cursor < 0) {
                                tone.cursor++
                                continue
                            }
                            if (tone.cursor >= tone.durationSamples) {
                                it.remove()
                                continue
                            }
                            val frac = tone.cursor.toFloat() / tone.durationSamples.toFloat()
                            val env = (1f - frac) * (frac * 10f).coerceAtMost(1f)
                            val f = tone.freqHz + (tone.freqEndHz - tone.freqHz) * frac
                            tone.phase = (tone.phase + twoPi * f * invSr) % twoPi
                            sample += sin(tone.phase) * tone.amplitude * env * sfxGain
                            tone.cursor++
                        }

                        val pcm = (sample * 18000.0).toInt().coerceIn(-32767, 32767)
                        buffer[i] = pcm.toShort()
                    }
                    audioTrack.write(buffer, 0, buffer.size)
                }
            } catch (_: Throwable) {
                // Gracefully degrade if audio hardware is unavailable (e.g. JVM unit tests)
            }
        }.apply {
            isDaemon = true
            name = "RealDriveAudio"
            start()
        }
    }

    fun stop() {
        running = false
        try {
            track?.pause()
            track?.flush()
            track?.release()
        } catch (_: Throwable) {
        }
        track = null
        worker = null
    }
}
