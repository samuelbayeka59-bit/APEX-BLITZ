package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.BodyStyle
import com.example.data.TrackId
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Full procedural racing audio engine:
 * - Looping atmospheric synthwave soundtrack for menus
 * - 4 distinct high-tempo gameplay soundtracks (one per circuit)
 * - Continuous per-car engine synthesis with BodyStyle-specific RPM, harmonics, turbo whine & drift tire screech
 * - Complete combat, racing, garage, and UI sound effects
 */
class AudioEngine {
    @Volatile var isMuted: Boolean = false
    @Volatile var musicMuted: Boolean = false
    @Volatile var sfxMuted: Boolean = false
    @Volatile private var appPaused: Boolean = false

    private val sampleRate = 22050

    // Music streaming state
    private enum class MusicMode { NONE, MENU, RACE }
    @Volatile private var musicMode: MusicMode = MusicMode.NONE
    @Volatile private var currentRaceTrack: TrackId = TrackId.NEON_BAY
    @Volatile private var musicIntensity: Float = 0.5f // 0..1 scaled by speed/nitro
    @Volatile private var musicThreadRunning: Boolean = false
    private var musicThread: Thread? = null
    private val musicLock = Any()

    // Continuous engine + tire screech streaming state
    @Volatile private var engineRunning: Boolean = false
    @Volatile private var engineStyle: BodyStyle = BodyStyle.COUPE_GT
    @Volatile private var engineSpeedRatio: Float = 0f // 0..1.35
    @Volatile private var engineNitro: Boolean = false
    @Volatile private var engineDrifting: Boolean = false
    @Volatile private var enginePaused: Boolean = false
    @Volatile private var engineWallScrape: Boolean = false
    private var engineThread: Thread? = null
    private val engineLock = Any()

    // Per-car acoustic signature
    private data class EngineProfile(
        val idleHz: Float,
        val maxHz: Float,
        val cylHarmonic: Float,
        val subGain: Float,
        val grit: Float,
        val turboWhine: Float,
        val shiftGears: Int
    )

    private fun engineProfile(style: BodyStyle): EngineProfile = when (style) {
        BodyStyle.COUPE_GT -> EngineProfile(58f, 215f, 2.0f, 0.45f, 1.8f, 0.25f, 6)
        BodyStyle.HYPER_WEDGE -> EngineProfile(74f, 285f, 3.0f, 0.35f, 2.1f, 0.45f, 7)
        BodyStyle.MUSCLE_BEAST -> EngineProfile(42f, 155f, 1.5f, 0.65f, 3.1f, 0.12f, 5)
        BodyStyle.PROTO_X -> EngineProfile(88f, 315f, 2.5f, 0.30f, 1.5f, 0.55f, 7)
        BodyStyle.CYBER_GT -> EngineProfile(96f, 360f, 4.0f, 0.22f, 1.3f, 0.72f, 6)
        BodyStyle.TRACK_MONSTER -> EngineProfile(64f, 250f, 2.0f, 0.50f, 2.8f, 0.38f, 6)
        BodyStyle.DRIFT_COUPE -> EngineProfile(68f, 265f, 2.5f, 0.38f, 2.3f, 0.62f, 6)
        BodyStyle.RALLY_HATCH -> EngineProfile(62f, 240f, 2.0f, 0.42f, 2.6f, 0.68f, 6)
        BodyStyle.ARMORED_SUV -> EngineProfile(38f, 142f, 1.5f, 0.72f, 3.4f, 0.18f, 5)
        BodyStyle.FORMULA_OPEN -> EngineProfile(115f, 420f, 3.5f, 0.18f, 1.4f, 0.85f, 8)
    }

    // --- MUSIC CONTROL ---

    fun startMenuMusic() {
        synchronized(musicLock) {
            if (musicMode == MusicMode.MENU && musicThreadRunning) return
            musicMode = MusicMode.MENU
            musicIntensity = 0.45f
            ensureMusicThreadLocked()
        }
    }

    fun startRaceMusic(trackId: TrackId) {
        synchronized(musicLock) {
            if (musicMode == MusicMode.RACE && currentRaceTrack == trackId && musicThreadRunning) return
            currentRaceTrack = trackId
            musicMode = MusicMode.RACE
            musicIntensity = 0.65f
            ensureMusicThreadLocked()
        }
    }

    fun stopMusic() {
        synchronized(musicLock) {
            musicMode = MusicMode.NONE
            musicThreadRunning = false
            musicThread?.interrupt()
            musicThread = null
        }
    }

    private fun ensureMusicThreadLocked() {
        if (musicThreadRunning && musicThread?.isAlive == true) return
        musicThreadRunning = true
        musicThread = thread(isDaemon = true, name = "ApexMusicThread") {
            runMusicLoop()
        }
    }

    // --- ENGINE AUDIO CONTROL ---

    fun startEngine(style: BodyStyle) {
        synchronized(engineLock) {
            engineStyle = style
            engineSpeedRatio = 0f
            engineNitro = false
            engineDrifting = false
            engineWallScrape = false
            enginePaused = false
            if (engineRunning && engineThread?.isAlive == true) return
            engineRunning = true
            engineThread = thread(isDaemon = true, name = "ApexEngineThread") {
                runEngineLoop()
            }
        }
    }

    fun updateEngine(
        speedRatio: Float,
        nitroActive: Boolean,
        drifting: Boolean,
        wallScrape: Boolean,
        paused: Boolean
    ) {
        engineSpeedRatio = speedRatio.coerceIn(0f, 1.4f)
        engineNitro = nitroActive
        engineDrifting = drifting
        engineWallScrape = wallScrape
        enginePaused = paused
        musicIntensity = (0.45f + speedRatio * 0.4f + if (nitroActive) 0.2f else 0f).coerceIn(0.3f, 1f)
    }

    fun stopEngine() {
        synchronized(engineLock) {
            engineRunning = false
            engineThread?.interrupt()
            engineThread = null
        }
    }

    fun pauseAudio() {
        appPaused = true
    }

    fun resumeAudio() {
        appPaused = false
    }

    fun release() {
        stopMusic()
        stopEngine()
    }

    // --- PROCEDURAL MUSIC STREAM ---

    private data class TrackScore(
        val bpm: Double,
        val bassNotes: DoubleArray,
        val leadNotes: DoubleArray,
        val padRoots: DoubleArray,
        val bright: Float,
        val kickPunch: Float
    )

    private fun menuScore(): TrackScore = TrackScore(
        bpm = 108.0,
        // Atmospheric Synthwave A minor: A2 F2 C3 G2
        bassNotes = doubleArrayOf(
            110.0, 110.0, 110.0, 110.0,
            87.31, 87.31, 87.31, 87.31,
            130.81, 130.81, 130.81, 130.81,
            98.0, 98.0, 98.0, 98.0
        ),
        leadNotes = doubleArrayOf(
            440.0, 523.25, 659.25, 523.25,
            349.23, 440.0, 523.25, 440.0,
            523.25, 659.25, 783.99, 659.25,
            392.0, 493.88, 587.33, 493.88
        ),
        padRoots = doubleArrayOf(220.0, 174.61, 261.63, 196.0),
        bright = 0.45f,
        kickPunch = 0.55f
    )

    private fun raceScore(trackId: TrackId): TrackScore = when (trackId) {
        TrackId.NEON_BAY -> TrackScore(
            bpm = 136.0,
            bassNotes = doubleArrayOf(
                110.0, 110.0, 130.81, 110.0, 98.0, 98.0, 110.0, 110.0,
                87.31, 87.31, 98.0, 110.0, 98.0, 98.0, 82.41, 98.0
            ),
            leadNotes = doubleArrayOf(
                440.0, 0.0, 523.25, 659.25, 587.33, 0.0, 523.25, 440.0,
                659.25, 0.0, 783.99, 659.25, 587.33, 523.25, 493.88, 440.0
            ),
            padRoots = doubleArrayOf(220.0, 196.0, 174.61, 196.0),
            bright = 0.85f,
            kickPunch = 0.90f
        )
        TrackId.CANYON_RUN -> TrackScore(
            bpm = 140.0,
            bassNotes = doubleArrayOf(
                73.42, 73.42, 87.31, 73.42, 73.42, 110.0, 98.0, 87.31,
                58.27, 58.27, 73.42, 87.31, 82.41, 82.41, 98.0, 110.0
            ),
            leadNotes = doubleArrayOf(
                587.33, 587.33, 0.0, 698.46, 659.25, 0.0, 523.25, 587.33,
                466.16, 0.0, 587.33, 698.46, 783.99, 0.0, 659.25, 587.33
            ),
            padRoots = doubleArrayOf(146.83, 146.83, 116.54, 164.81),
            bright = 0.95f,
            kickPunch = 1.0f
        )
        TrackId.MIDNIGHT_DOCKS -> TrackScore(
            bpm = 138.0,
            bassNotes = doubleArrayOf(
                82.41, 82.41, 82.41, 98.0, 82.41, 82.41, 123.47, 110.0,
                65.41, 65.41, 82.41, 98.0, 73.42, 73.42, 98.0, 110.0
            ),
            leadNotes = doubleArrayOf(
                329.63, 0.0, 392.0, 493.88, 0.0, 440.0, 392.0, 329.63,
                523.25, 0.0, 493.88, 392.0, 440.0, 0.0, 493.88, 659.25
            ),
            padRoots = doubleArrayOf(164.81, 164.81, 130.81, 146.83),
            bright = 0.78f,
            kickPunch = 1.0f
        )
        TrackId.REDLINE_GORGE -> TrackScore(
            bpm = 148.0,
            bassNotes = doubleArrayOf(
                92.5, 92.5, 110.0, 123.47, 92.5, 92.5, 138.59, 123.47,
                73.42, 73.42, 92.5, 110.0, 82.41, 82.41, 110.0, 123.47
            ),
            leadNotes = doubleArrayOf(
                739.99, 659.25, 739.99, 880.0, 739.99, 0.0, 659.25, 554.37,
                587.33, 0.0, 739.99, 880.0, 987.77, 880.0, 739.99, 659.25
            ),
            padRoots = doubleArrayOf(185.0, 185.0, 146.83, 164.81),
            bright = 1.0f,
            kickPunch = 1.0f
        )
        TrackId.METRO_TUNNEL -> TrackScore(
            bpm = 142.0,
            bassNotes = doubleArrayOf(
                65.41, 65.41, 98.0, 65.41, 77.78, 77.78, 98.0, 116.54,
                58.27, 58.27, 87.31, 58.27, 73.42, 73.42, 87.31, 98.0
            ),
            leadNotes = doubleArrayOf(
                261.63, 0.0, 392.0, 311.13, 0.0, 466.16, 392.0, 311.13,
                523.25, 0.0, 466.16, 392.0, 311.13, 0.0, 392.0, 523.25
            ),
            padRoots = doubleArrayOf(130.81, 155.56, 116.54, 146.83),
            bright = 0.88f,
            kickPunch = 1.05f
        )
        TrackId.SKY_BRIDGE -> TrackScore(
            bpm = 134.0,
            bassNotes = doubleArrayOf(
                123.47, 123.47, 146.83, 123.47, 98.0, 98.0, 123.47, 146.83,
                110.0, 110.0, 130.81, 146.83, 98.0, 98.0, 110.0, 123.47
            ),
            leadNotes = doubleArrayOf(
                493.88, 659.25, 0.0, 739.99, 659.25, 587.33, 493.88, 0.0,
                587.33, 0.0, 739.99, 880.0, 739.99, 659.25, 587.33, 493.88
            ),
            padRoots = doubleArrayOf(246.94, 196.0, 220.0, 196.0),
            bright = 0.96f,
            kickPunch = 0.88f
        )
        TrackId.SOLAR_DESERT -> TrackScore(
            bpm = 138.0,
            bassNotes = doubleArrayOf(
                110.0, 110.0, 146.83, 110.0, 130.81, 130.81, 146.83, 164.81,
                98.0, 98.0, 130.81, 98.0, 110.0, 110.0, 130.81, 146.83
            ),
            leadNotes = doubleArrayOf(
                440.0, 587.33, 659.25, 0.0, 783.99, 659.25, 587.33, 440.0,
                523.25, 0.0, 659.25, 783.99, 659.25, 587.33, 523.25, 440.0
            ),
            padRoots = doubleArrayOf(220.0, 261.63, 196.0, 220.0),
            bright = 1.0f,
            kickPunch = 0.92f
        )
        TrackId.STORM_COAST -> TrackScore(
            bpm = 146.0,
            bassNotes = doubleArrayOf(
                82.41, 82.41, 98.0, 110.0, 73.42, 73.42, 98.0, 123.47,
                65.41, 65.41, 82.41, 98.0, 73.42, 92.5, 110.0, 123.47
            ),
            leadNotes = doubleArrayOf(
                659.25, 0.0, 587.33, 493.88, 659.25, 783.99, 0.0, 659.25,
                587.33, 493.88, 440.0, 0.0, 493.88, 587.33, 659.25, 783.99
            ),
            padRoots = doubleArrayOf(164.81, 146.83, 130.81, 185.0),
            bright = 0.92f,
            kickPunch = 1.05f
        )
    }

    private fun runMusicLoop() {
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.play()

            val chunkSize = 1024
            val buffer = ShortArray(chunkSize)
            var sampleCursor = 0L
            var bassPhase = 0.0
            var leadPhase = 0.0
            var padPhase1 = 0.0
            var padPhase2 = 0.0

            while (musicThreadRunning && !Thread.currentThread().isInterrupted) {
                val mode = musicMode
                if (mode == MusicMode.NONE) break
                if (isMuted || musicMuted || appPaused) {
                    buffer.fill(0)
                    track.write(buffer, 0, chunkSize)
                    continue
                }

                val isRace = mode == MusicMode.RACE
                val score = if (isRace) raceScore(currentRaceTrack) else menuScore()
                val stepDurSamples = (sampleRate * (60.0 / score.bpm / 4.0)).toInt().coerceAtLeast(1)
                val intensity = musicIntensity
                val masterGain = if (isRace) 0.16f else 0.14f
                var bassLp = 0.0
                var hatLp = 0.0
                var leadLp = 0.0

                for (i in 0 until chunkSize) {
                    val stepIdx = ((sampleCursor / stepDurSamples) % 16L).toInt()
                    val stepPos = (sampleCursor % stepDurSamples).toDouble() / stepDurSamples
                    val barIdx = (stepIdx / 4) % 4

                    // Tight deep motorsport kick
                    var kick = 0.0
                    if (stepIdx % 4 == 0) {
                        val kFreq = 42.0 + 110.0 * exp(-stepPos * 18.0)
                        kick = tanh(sin(2.0 * PI * kFreq * stepPos * 0.15) * 1.6) * exp(-stepPos * 8.4) * score.kickPunch
                    }

                    // Filtered tight snare on 2 & 4
                    var snare = 0.0
                    if (isRace && (stepIdx == 4 || stepIdx == 12)) {
                        val rawSn = (Random.nextDouble(-1.0, 1.0) * 0.55 + sin(stepPos * 24.0) * 0.25)
                        snare = rawSn * exp(-stepPos * 13.0) * 0.42
                    }

                    // Subtle dark hi-hat groove (low-passed to avoid harsh toy hiss)
                    var hat = 0.0
                    if (stepIdx % 2 == 1 || (isRace && intensity > 0.80f)) {
                        hatLp += 0.25 * (Random.nextDouble(-1.0, 1.0) - hatLp)
                        hat = hatLp * exp(-stepPos * 28.0) * (if (isRace) 0.16 else 0.07)
                    }

                    // Dark analog saw-bass through low-pass filter
                    val bassHz = score.bassNotes[stepIdx] * 0.5
                    bassPhase += 2.0 * PI * bassHz / sampleRate
                    val sawB = (bassPhase / (2.0 * PI)).let { (it - it.toInt()) * 2.0 - 1.0 }
                    val sidechain = if (stepIdx % 4 == 0) (0.28 + 0.72 * stepPos) else 1.0
                    val rawBass = tanh((sawB * 0.65 + sin(bassPhase) * 0.55) * 1.35)
                    bassLp += (0.09 + intensity * 0.08) * (rawBass - bassLp)
                    val bass = bassLp * (1.0 - stepPos * 0.32) * sidechain * (if (isRace) 0.58 else 0.42)

                    // Warm atmospheric dark chord pad
                    val root = score.padRoots[barIdx] * 0.5
                    padPhase1 += 2.0 * PI * root / sampleRate
                    padPhase2 += 2.0 * PI * (root * 1.498) / sampleRate
                    val pad = (sin(padPhase1) * 0.5 + sin(padPhase2) * 0.4) * 0.20

                    // Warm muted cinematic synth pulse (dropped one octave to avoid toy chiptune sound)
                    var lead = 0.0
                    val leadHz = score.leadNotes[stepIdx] * 0.5
                    if (leadHz > 20.0) {
                        leadPhase += 2.0 * PI * leadHz / sampleRate
                        val sawL = (leadPhase / (2.0 * PI)).let { (it - it.toInt()) * 2.0 - 1.0 }
                        leadLp += (0.06 + intensity * 0.05) * (sawL - leadLp)
                        val leadEnv = exp(-stepPos * if (isRace) 4.4 else 3.0)
                        lead = leadLp * leadEnv * (if (isRace) 0.24 + intensity * 0.10 else 0.18)
                    }

                    val mix = (kick * 0.78 + snare * 0.46 + hat + bass + pad + lead) * masterGain
                    buffer[i] = (mix * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                    sampleCursor++
                }
                track.write(buffer, 0, chunkSize)
            }
        } catch (_: InterruptedException) {
        } catch (_: Exception) {
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Exception) {
            }
        }
    }

    // --- CONTINUOUS PER-CAR ENGINE + TIRE SCREECH ---

    private fun runEngineLoop() {
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)
            track = AudioTrack.Builder()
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
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.play()

            val chunkSize = 512
            val buffer = ShortArray(chunkSize)
            var phase1 = 0.0
            var phaseSub = 0.0
            var firePhase = 0.0
            var turboPhase = 0.0
            var smoothedHz = 52.0
            var lpExhaust = 0.0
            var lpNoise = 0.0
            var lastGear = 1
            var shiftCutSamples = 0

            while (engineRunning && !Thread.currentThread().isInterrupted) {
                if (isMuted || sfxMuted || appPaused || enginePaused) {
                    buffer.fill(0)
                    track.write(buffer, 0, chunkSize)
                    continue
                }

                val prof = engineProfile(engineStyle)
                val spd = engineSpeedRatio
                val gearFloat = (spd * prof.shiftGears).coerceIn(0f, prof.shiftGears.toFloat() - 0.01f)
                val currentGear = gearFloat.toInt() + 1
                if (currentGear > lastGear && spd > 0.14f) {
                    // Brief realistic upshift torque cut + blow-off hiss
                    shiftCutSamples = 950
                }
                lastGear = currentGear

                val inGear = gearFloat - gearFloat.toInt()
                val rpmCurve = if (spd < 0.05f) 0f else (0.30f + inGear * 0.70f).coerceIn(0f, 1.15f)
                val targetHz = (prof.idleHz * 0.72f) + ((prof.maxHz * 0.68f) - prof.idleHz * 0.72f) * (0.22f * spd + 0.78f * rpmCurve) +
                    if (engineNitro) 28f else 0f
                smoothedHz += (targetHz - smoothedHz) * 0.12

                val rpmVol = (0.14f + spd.coerceAtMost(1f) * 0.16f + if (engineNitro) 0.08f else 0f)
                val drifting = engineDrifting && spd > 0.25f
                val scraping = engineWallScrape && spd > 0.18f

                for (i in 0 until chunkSize) {
                    phase1 += 2.0 * PI * smoothedHz / sampleRate
                    phaseSub += 2.0 * PI * (smoothedHz * 0.5) / sampleRate
                    firePhase += 2.0 * PI * (smoothedHz * prof.cylHarmonic * 0.5) / sampleRate
                    turboPhase += 2.0 * PI * (smoothedHz * 6.5 + 420.0) / sampleRate

                    // Sawtooth-style exhaust pulse + firing-order sub-growl
                    val saw = ((phase1 / (2.0 * PI)).let { (it - it.toInt()) * 2.0 - 1.0 })
                    val sub = sin(phaseSub)
                    val firingMod = 0.70 + 0.30 * sin(firePhase)
                    val gritNoise = (Random.nextDouble(-1.0, 1.0) * 0.14 * (0.4 + spd))
                    val rawExhaust = tanh(((saw * 0.58 + sub * prof.subGain * 0.85) * firingMod + gritNoise) * (prof.grit * 0.85))
                    // 1-pole low-pass opens smoothly as RPM rises
                    val alpha = (0.065 + (rpmCurve * 0.14) + if (engineNitro) 0.06 else 0.0).coerceIn(0.05, 0.34)
                    lpExhaust += alpha * (rawExhaust - lpExhaust)

                    val shiftGain = if (shiftCutSamples > 0) {
                        shiftCutSamples--
                        0.45
                    } else 1.0

                    val turbo = sin(turboPhase) * prof.turboWhine * 0.16 * (spd * 0.45 + if (engineNitro) 0.55 else 0.0)
                    lpNoise += 0.18 * (Random.nextDouble(-1.0, 1.0) - lpNoise)
                    val nitroRoar = if (engineNitro) lpNoise * 0.28 else 0.0

                    // Realistic low-mid tire scrub (not piercing sine whistle)
                    val screech = if (drifting) lpNoise * 0.22 else 0.0
                    // Heavy metallic chassis crunch on guardrail scrape
                    val scrape = if (scraping) (lpNoise * 0.42 + sin(phaseSub * 7.3) * 0.12) else 0.0

                    val mix = (lpExhaust * 0.86 * shiftGain + turbo + nitroRoar) * rpmVol + screech + scrape
                    buffer[i] = (mix * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                }
                track.write(buffer, 0, chunkSize)
            }
        } catch (_: InterruptedException) {
        } catch (_: Exception) {
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Exception) {
            }
        }
    }

    // --- ONE-SHOT ACTION & UI SFX ---

    private fun canPlaySfx(): Boolean = !isMuted && !sfxMuted && !appPaused

    fun playUiClick() {
        if (!canPlaySfx()) return
        playTone(620.0, 920.0, 55, 0.14f)
    }

    fun playNavSwoosh() {
        if (!canPlaySfx()) return
        playNoiseSweep(320.0, 780.0, 95, 0.10f)
    }

    fun playPurchaseChime() {
        if (!canPlaySfx()) return
        thread(isDaemon = true) {
            playSync(587.33, 75, 0.18f)
            playSync(880.0, 90, 0.20f)
            playSync(1174.66, 170, 0.22f)
        }
    }

    fun playCarRev(style: BodyStyle) {
        if (!canPlaySfx()) return
        val prof = engineProfile(style)
        thread(isDaemon = true) {
            val count = (sampleRate * 320) / 1000
            val pcm = ShortArray(count)
            var p1 = 0.0
            var p2 = 0.0
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val curve = if (t < 0.45) t / 0.45 else 1.0 - (t - 0.45) / 0.55 * 0.65
                val hz = prof.idleHz * 1.4 + (prof.maxHz * 0.9 - prof.idleHz) * curve
                p1 += 2.0 * PI * hz / sampleRate
                p2 += 2.0 * PI * hz * prof.cylHarmonic / sampleRate
                val s = tanh((sin(p1) * prof.subGain + sin(p2) * 0.6) * prof.grit)
                val env = (1.0 - t * 0.55) * 0.22
                pcm[i] = (s * env * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playCountdown(go: Boolean) {
        if (!canPlaySfx()) return
        if (go) {
            playTone(659.25, 1318.5, 360, 0.28f)
        } else {
            playTone(440.0, 420.0, 150, 0.24f)
        }
    }

    fun playPickup() {
        if (!canPlaySfx()) return
        thread(isDaemon = true) {
            playSync(587.33, 60, 0.20f)
            playSync(1046.5, 110, 0.22f)
        }
    }

    fun playNitro() {
        if (!canPlaySfx()) return
        playNoiseSweep(240.0, 1080.0, 340, 0.25f)
    }

    fun playBolt() {
        if (!canPlaySfx()) return
        playTone(1240.0, 210.0, 130, 0.24f)
    }

    fun playShunt() {
        if (!canPlaySfx()) return
        playTone(210.0, 620.0, 260, 0.26f)
    }

    fun playBarge() {
        if (!canPlaySfx()) return
        playNoiseSweep(170.0, 52.0, 290, 0.34f)
    }

    fun playMineDrop() {
        if (!canPlaySfx()) return
        playTone(320.0, 140.0, 140, 0.22f)
    }

    fun playEmpShock() {
        if (!canPlaySfx()) return
        playNoiseSweep(950.0, 180.0, 260, 0.26f)
    }

    fun playShield() {
        if (!canPlaySfx()) return
        playTone(360.0, 820.0, 250, 0.20f)
    }

    fun playShieldDeflect() {
        if (!canPlaySfx()) return
        playTone(900.0, 1450.0, 140, 0.22f)
    }

    fun playRepair() {
        if (!canPlaySfx()) return
        thread(isDaemon = true) {
            playSync(440.0, 80, 0.16f)
            playSync(659.25, 80, 0.18f)
            playSync(880.0, 140, 0.20f)
        }
    }

    fun playImpact() {
        if (!canPlaySfx()) return
        playNoiseSweep(135.0, 34.0, 260, 0.42f)
    }

    fun playTakedown() {
        if (!canPlaySfx()) return
        playNoiseSweep(165.0, 28.0, 440, 0.48f)
    }

    fun playVictory() {
        if (!canPlaySfx()) return
        thread(isDaemon = true) {
            playSync(261.63, 140, 0.22f)
            playSync(329.63, 140, 0.22f)
            playSync(392.00, 180, 0.24f)
            playSync(523.25, 420, 0.28f)
        }
    }

    private fun playTone(fStart: Double, fEnd: Double, durationMs: Int, gain: Float) {
        thread(isDaemon = true) {
            val count = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(count)
            var phase = 0.0
            var lp = 0.0
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val freq = fStart + (fEnd - fStart) * t
                phase += 2.0 * PI * freq / sampleRate
                val raw = sin(phase) * 0.75 + sin(phase * 0.5) * 0.25
                lp += 0.18 * (raw - lp)
                val env = (1.0 - t) * gain
                pcm[i] = (lp * env * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    private fun playNoiseSweep(fStart: Double, fEnd: Double, durationMs: Int, gain: Float) {
        thread(isDaemon = true) {
            val count = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(count)
            var phase = 0.0
            var lp = 0.0
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val freq = fStart + (fEnd - fStart) * t
                phase += 2.0 * PI * freq / sampleRate
                val env = exp(-t * 2.8) * gain
                lp += 0.14 * (Random.nextDouble(-1.0, 1.0) - lp)
                val sample = tanh((sin(phase) * 0.62 + lp * 0.78) * 1.3)
                pcm[i] = (sample * env * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    private fun playSync(freq: Double, durationMs: Int, gain: Float) {
        val count = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            phase += 2.0 * PI * freq / sampleRate
            val env = (1.0 - t * 0.6) * gain
            pcm[i] = (sin(phase) * env * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    private fun writePcm(pcm: ShortArray) {
        try {
            val bufBytes = pcm.size * 2
            val track = AudioTrack.Builder()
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
                .setBufferSizeInBytes(bufBytes.coerceAtLeast(2048))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / sampleRate) + 40L)
            track.release()
        } catch (_: Exception) {
        }
    }
}
