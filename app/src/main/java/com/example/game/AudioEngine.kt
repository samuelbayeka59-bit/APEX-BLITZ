package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.BodyStyle
import com.example.data.TrackId
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Full procedural racing audio engine:
 * - Looping atmospheric synthwave soundtrack for menus
 * - Distinct high-tempo gameplay soundtracks per circuit
 * - Continuous per-car engine synthesis with BodyStyle-specific RPM, harmonics, turbo whine & drift tire screech
 * - Complete combat, racing, overtake, garage, and UI sound effects with anti-spam throttling & volume controls
 */
class AudioEngine {
    @Volatile var isMuted: Boolean = false
    @Volatile var musicMuted: Boolean = false
    @Volatile var sfxMuted: Boolean = false
    @Volatile var masterVolume: Float = 1.0f
    @Volatile var musicVolume: Float = 1.0f
    @Volatile var sfxVolume: Float = 1.0f
    @Volatile private var appPaused: Boolean = false

    private val sfxCooldowns = ConcurrentHashMap<String, Long>()
    private val sampleRate = 22050

    // Music streaming state
    enum class MenuMusicTrack { HOME, CAREER, GARAGE, MULTIPLAYER }
    private enum class MusicMode { NONE, MENU, RACE }
    @Volatile private var musicMode: MusicMode = MusicMode.NONE
    @Volatile private var currentMenuTrack: MenuMusicTrack = MenuMusicTrack.HOME
    @Volatile private var currentRaceTrack: TrackId = TrackId.NEON_BAY
    @Volatile private var musicIntensity: Float = 0.72f // 0..1 scaled by speed/nitro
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

    fun startMenuMusic(track: MenuMusicTrack = MenuMusicTrack.HOME) {
        synchronized(musicLock) {
            if (musicMode == MusicMode.MENU && currentMenuTrack == track && musicThreadRunning) return
            currentMenuTrack = track
            musicMode = MusicMode.MENU
            musicIntensity = 0.78f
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

    private fun menuScore(menuTrack: MenuMusicTrack = currentMenuTrack): TrackScore = when (menuTrack) {
        MenuMusicTrack.HOME -> TrackScore(
            bpm = 142.0,
            bassNotes = doubleArrayOf(
                73.42, 73.42, 87.31, 73.42, 58.27, 58.27, 73.42, 58.27,
                65.41, 65.41, 82.41, 65.41, 55.00, 65.41, 73.42, 82.41
            ),
            leadNotes = doubleArrayOf(
                587.33, 0.0, 698.46, 659.25, 523.25, 0.0, 587.33, 440.0,
                659.25, 0.0, 783.99, 698.46, 659.25, 587.33, 523.25, 440.0
            ),
            padRoots = doubleArrayOf(146.83, 116.54, 130.81, 110.0),
            bright = 1.0f,
            kickPunch = 1.15f
        )
        MenuMusicTrack.CAREER -> TrackScore(
            bpm = 146.0,
            bassNotes = doubleArrayOf(
                82.41, 82.41, 98.00, 110.00, 82.41, 82.41, 123.47, 110.00,
                65.41, 65.41, 82.41, 98.00, 73.42, 73.42, 98.00, 110.00
            ),
            leadNotes = doubleArrayOf(
                659.25, 659.25, 0.0, 783.99, 739.99, 0.0, 659.25, 587.33,
                523.25, 0.0, 659.25, 783.99, 880.00, 0.0, 739.99, 659.25
            ),
            padRoots = doubleArrayOf(164.81, 164.81, 130.81, 146.83),
            bright = 1.05f,
            kickPunch = 1.20f
        )
        MenuMusicTrack.GARAGE -> TrackScore(
            bpm = 134.0,
            bassNotes = doubleArrayOf(
                65.41, 65.41, 77.78, 98.00, 65.41, 65.41, 87.31, 77.78,
                58.27, 58.27, 73.42, 87.31, 55.00, 65.41, 77.78, 98.00
            ),
            leadNotes = doubleArrayOf(
                523.25, 0.0, 622.25, 783.99, 0.0, 698.46, 622.25, 523.25,
                466.16, 0.0, 587.33, 698.46, 783.99, 0.0, 622.25, 523.25
            ),
            padRoots = doubleArrayOf(130.81, 130.81, 116.54, 146.83),
            bright = 0.96f,
            kickPunch = 1.12f
        )
        MenuMusicTrack.MULTIPLAYER -> TrackScore(
            bpm = 148.0,
            bassNotes = doubleArrayOf(
                92.50, 92.50, 110.00, 123.47, 92.50, 92.50, 138.59, 123.47,
                73.42, 73.42, 92.50, 110.00, 82.41, 98.00, 110.00, 123.47
            ),
            leadNotes = doubleArrayOf(
                739.99, 659.25, 739.99, 880.00, 739.99, 0.0, 659.25, 554.37,
                587.33, 739.99, 880.00, 0.0, 987.77, 880.00, 739.99, 659.25
            ),
            padRoots = doubleArrayOf(185.00, 185.00, 146.83, 164.81),
            bright = 1.10f,
            kickPunch = 1.25f
        )
    }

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
        TrackId.SAKURA_PASS -> TrackScore(
            bpm = 132.0,
            // Uplifting Japanese pentatonic dawn progression
            bassNotes = doubleArrayOf(
                110.0, 110.0, 130.81, 110.0, 146.83, 146.83, 130.81, 110.0,
                98.0, 98.0, 110.0, 130.81, 82.41, 98.0, 110.0, 130.81
            ),
            leadNotes = doubleArrayOf(
                523.25, 587.33, 659.25, 0.0, 783.99, 659.25, 587.33, 523.25,
                440.0, 523.25, 0.0, 659.25, 587.33, 523.25, 440.0, 392.0
            ),
            padRoots = doubleArrayOf(220.0, 261.63, 196.0, 220.0),
            bright = 0.88f,
            kickPunch = 0.82f
        )
        TrackId.EMERALD_JUNGLE -> TrackScore(
            bpm = 144.0,
            // Driving rhythmic jungle adventure groove
            bassNotes = doubleArrayOf(
                98.0, 98.0, 116.54, 98.0, 130.81, 98.0, 116.54, 146.83,
                87.31, 87.31, 103.83, 87.31, 116.54, 130.81, 116.54, 98.0
            ),
            leadNotes = doubleArrayOf(
                392.0, 466.16, 0.0, 587.33, 523.25, 0.0, 466.16, 392.0,
                698.46, 0.0, 587.33, 523.25, 466.16, 523.25, 587.33, 0.0
            ),
            padRoots = doubleArrayOf(196.0, 174.61, 155.56, 174.61),
            bright = 0.94f,
            kickPunch = 1.02f
        )
        TrackId.HIGHWAY_SIERRA -> TrackScore(
            bpm = 138.0,
            bassNotes = doubleArrayOf(
                82.41, 82.41, 98.0, 110.0, 82.41, 98.0, 123.47, 110.0,
                73.42, 73.42, 92.50, 98.0, 110.0, 98.0, 92.50, 82.41
            ),
            leadNotes = doubleArrayOf(
                329.63, 392.0, 440.0, 0.0, 493.88, 440.0, 392.0, 329.63,
                587.33, 0.0, 493.88, 440.0, 392.0, 440.0, 493.88, 0.0
            ),
            padRoots = doubleArrayOf(164.81, 146.83, 196.0, 164.81),
            bright = 0.96f,
            kickPunch = 0.98f
        )
        TrackId.ALPINE_SNOW -> TrackScore(
            bpm = 136.0,
            bassNotes = doubleArrayOf(
                110.0, 110.0, 130.81, 146.83, 110.0, 130.81, 164.81, 146.83,
                98.0, 98.0, 123.47, 130.81, 146.83, 130.81, 123.47, 110.0
            ),
            leadNotes = doubleArrayOf(
                659.25, 0.0, 587.33, 523.25, 493.88, 523.25, 659.25, 0.0,
                783.99, 659.25, 587.33, 523.25, 440.0, 493.88, 523.25, 0.0
            ),
            padRoots = doubleArrayOf(220.0, 196.0, 174.61, 196.0),
            bright = 1.0f,
            kickPunch = 0.90f
        )
        TrackId.REDWOOD_FOREST -> TrackScore(
            bpm = 140.0,
            bassNotes = doubleArrayOf(
                92.50, 92.50, 110.0, 92.50, 123.47, 92.50, 110.0, 138.59,
                82.41, 82.41, 98.0, 82.41, 110.0, 123.47, 110.0, 98.0
            ),
            leadNotes = doubleArrayOf(
                440.0, 493.88, 0.0, 554.37, 659.25, 554.37, 493.88, 440.0,
                392.0, 440.0, 493.88, 0.0, 554.37, 493.88, 440.0, 0.0
            ),
            padRoots = doubleArrayOf(185.0, 164.81, 146.83, 164.81),
            bright = 0.92f,
            kickPunch = 0.96f
        )
        TrackId.CONTAINER_PORT -> TrackScore(
            bpm = 146.0,
            bassNotes = doubleArrayOf(
                65.41, 65.41, 77.78, 65.41, 98.0, 87.31, 77.78, 65.41,
                73.42, 73.42, 87.31, 73.42, 110.0, 98.0, 87.31, 73.42
            ),
            leadNotes = doubleArrayOf(
                261.63, 311.13, 0.0, 392.0, 349.23, 0.0, 311.13, 293.66,
                523.25, 0.0, 466.16, 392.0, 349.23, 392.0, 466.16, 0.0
            ),
            padRoots = doubleArrayOf(130.81, 146.83, 116.54, 130.81),
            bright = 0.90f,
            kickPunch = 1.08f
        )
        TrackId.SUNSET_SUBURBS -> TrackScore(
            bpm = 132.0,
            bassNotes = doubleArrayOf(
                110.0, 110.0, 130.81, 146.83, 164.81, 146.83, 130.81, 110.0,
                98.0, 98.0, 123.47, 130.81, 146.83, 130.81, 123.47, 98.0
            ),
            leadNotes = doubleArrayOf(
                523.25, 659.25, 0.0, 587.33, 523.25, 440.0, 493.88, 523.25,
                659.25, 783.99, 659.25, 0.0, 587.33, 523.25, 493.88, 0.0
            ),
            padRoots = doubleArrayOf(220.0, 196.0, 174.61, 220.0),
            bright = 0.98f,
            kickPunch = 0.88f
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
                .setBufferSizeInBytes(minBuf * 3)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.play()

            val twoPi = 2.0 * PI
            val chunkSize = 2048
            val buffer = ShortArray(chunkSize)
            var sampleCursor = 0L

            // Persistent oscillator & filter states (NEVER reset per chunk — eliminates crackling!)
            var kickPhase = 0.0
            var bassPhase = 0.0
            var bassSubPhase = 0.0
            var leadPhase = 0.0
            var leadPhase2 = 0.0
            var arpPhase = 0.0
            var padPhase1 = 0.0
            var padPhase2 = 0.0
            var padPhase3 = 0.0
            var padPhase4 = 0.0
            var bassLp = 0.0
            var hatLp = 0.0
            var snareLp = 0.0
            var leadLp = 0.0
            var arpLp = 0.0
            var padLp = 0.0
            var riserLp = 0.0
            var lastStepIdx = -1
            var lastLeadHz = 220.0
            var smoothedPadHz = 110.0
            var smoothedThirdRatio = 1.1892

            // Epic 64-step (4 full bars) cinematic motorsport menu soundtrack in A minor: Am -> F -> C -> G
            val menuRoots = doubleArrayOf(110.0, 87.31, 130.81, 98.0)
            val menuThirdRatios = doubleArrayOf(1.1892, 1.2599, 1.2599, 1.2599) // minor, major, major, major
            val menuArpNotes = doubleArrayOf(
                // Bar 0: Am9 shimmer
                220.0, 329.63, 440.0, 493.88, 329.63, 440.0, 523.25, 440.0,
                220.0, 329.63, 440.0, 493.88, 523.25, 493.88, 440.0, 329.63,
                // Bar 1: Fmaj7 drive
                174.61, 261.63, 349.23, 440.0, 261.63, 349.23, 523.25, 440.0,
                174.61, 261.63, 349.23, 440.0, 523.25, 440.0, 349.23, 261.63,
                // Bar 2: Cadd9 horizon
                261.63, 329.63, 392.0, 523.25, 329.63, 392.0, 587.33, 523.25,
                261.63, 329.63, 392.0, 523.25, 659.25, 587.33, 523.25, 392.0,
                // Bar 3: Gsus4 -> G tension
                196.0, 293.66, 392.0, 493.88, 293.66, 392.0, 523.25, 493.88,
                196.0, 293.66, 392.0, 493.88, 587.33, 493.88, 392.0, 293.66
            )
            // Memorable anthemic synth lead across 4 full bars (0 = rest/sustain)
            val menuLead = doubleArrayOf(
                // Bar 0: Am
                659.25, 0.0, 0.0, 587.33, 523.25, 0.0, 440.0, 0.0,
                0.0, 0.0, 523.25, 0.0, 587.33, 0.0, 659.25, 0.0,
                // Bar 1: F
                698.46, 0.0, 0.0, 659.25, 523.25, 0.0, 440.0, 0.0,
                0.0, 0.0, 440.0, 523.25, 659.25, 0.0, 587.33, 0.0,
                // Bar 2: C
                783.99, 0.0, 0.0, 659.25, 523.25, 0.0, 392.0, 0.0,
                0.0, 0.0, 523.25, 659.25, 783.99, 0.0, 880.0, 0.0,
                // Bar 3: G resolve
                783.99, 0.0, 659.25, 0.0, 587.33, 0.0, 493.88, 0.0,
                587.33, 0.0, 0.0, 523.25, 493.88, 0.0, 0.0, 0.0
            )

            while (musicThreadRunning && !Thread.currentThread().isInterrupted) {
                val mode = musicMode
                if (mode == MusicMode.NONE) break
                if (isMuted || musicMuted || appPaused) {
                    buffer.fill(0)
                    track.write(buffer, 0, chunkSize)
                    continue
                }

                val isRace = mode == MusicMode.RACE
                val score = if (isRace) raceScore(currentRaceTrack) else menuScore(currentMenuTrack)
                val bpm = score.bpm
                val stepDurSamples = (sampleRate * (60.0 / bpm / 4.0)).toInt().coerceAtLeast(1)
                val intensity = musicIntensity.coerceIn(0f, 1f)
                val mVol = (masterVolume * musicVolume).coerceIn(0f, 1.5f)
                // High-energy, punchy loud volume matching arcade combat racers
                val masterGain = (if (isRace) 0.34 else 0.38) * mVol

                for (i in 0 until chunkSize) {
                    val globalStep = ((sampleCursor / stepDurSamples) % 64L).toInt()
                    val stepIdx = globalStep % 16
                    val barIdx = if (isRace) (stepIdx / 4) % 4 else (globalStep / 16) % 4
                    val stepPos = (sampleCursor % stepDurSamples).toDouble() / stepDurSamples

                    // Punchy motorsport kick (warmer & cleaner without harsh overdrive)
                    val isKickStep = (stepIdx % 4 == 0) || (!isRace && stepIdx == 10)
                    if (globalStep != lastStepIdx) {
                        lastStepIdx = globalStep
                        if (isKickStep) {
                            kickPhase = 0.0
                        }
                    }
                    var kick = 0.0
                    if (isKickStep) {
                        val kAttack = (stepPos / 0.016).coerceIn(0.0, 1.0)
                        val kTail = (1.0 - stepPos).coerceIn(0.0, 1.0)
                        val kFreq = 46.0 + 110.0 * exp(-stepPos * 16.0)
                        kickPhase += twoPi * kFreq / sampleRate
                        if (kickPhase >= twoPi) kickPhase -= twoPi
                        kick = sin(kickPhase) * kAttack * kTail * exp(-stepPos * 6.5) * (if (isRace) 0.78 else 0.72)
                    }

                    // Softened snare/clap on beats 2 & 4 (no harsh crackling white noise)
                    var snare = 0.0
                    val isSnare = (stepIdx == 4 || stepIdx == 12)
                    if (isSnare) {
                        val rawSn = Random.nextDouble(-1.0, 1.0) * 0.55
                        snareLp += (if (isRace) 0.20 else 0.14) * (rawSn - snareLp)
                        val snAtk = (stepPos / 0.012).coerceIn(0.0, 1.0)
                        val snGain = if (isRace) 0.36 else 0.22
                        snare = snareLp * snAtk * exp(-stepPos * 13.5) * snGain
                    }

                    // Silky subtle hi-hats with gentle low-pass smoothing
                    var hat = 0.0
                    if (isRace) {
                        if (stepIdx % 2 == 1) {
                            val rawH = Random.nextDouble(-1.0, 1.0)
                            hatLp += 0.14 * (rawH - hatLp)
                            val hAtk = (stepPos / 0.012).coerceIn(0.0, 1.0)
                            hat = (rawH - hatLp) * hAtk * exp(-stepPos * 34.0) * 0.075
                        }
                    } else {
                        val isOpenHat = stepIdx % 4 == 2
                        val rawH = Random.nextDouble(-1.0, 1.0)
                        hatLp += 0.12 * (rawH - hatLp)
                        val hAtk = (stepPos / 0.014).coerceIn(0.0, 1.0)
                        val hDecay = if (isOpenHat) 13.0 else 42.0
                        val hGain = if (isOpenHat) 0.042 else if (stepIdx % 2 == 1) 0.024 else 0.010
                        hat = (rawH - hatLp) * hAtk * exp(-stepPos * hDecay) * hGain
                    }

                    // Smooth warm bass (pure sine sub + filtered gentle sawtooth — ZERO rasping distortion on menu!)
                    val baseBassHz = if (isRace) {
                        score.bassNotes[stepIdx] * 0.5
                    } else {
                        val octMult = if (stepIdx % 2 == 1 && stepIdx % 4 != 3) 1.0 else 0.5
                        menuRoots[barIdx] * 0.667 * octMult
                    }
                    bassPhase += twoPi * baseBassHz / sampleRate
                    bassSubPhase += twoPi * (baseBassHz * 0.5) / sampleRate
                    if (bassPhase >= twoPi) bassPhase -= twoPi
                    if (bassSubPhase >= twoPi) bassSubPhase -= twoPi
                    val sawB = (bassPhase / twoPi) * 2.0 - 1.0
                    val rawBass = if (isRace) {
                        sin(bassSubPhase) * 0.45 + sawB * 0.25 + sin(bassPhase) * 0.35
                    } else {
                        sin(bassSubPhase) * 0.52 + sin(bassPhase) * 0.42 + sawB * 0.10
                    }
                    val filterSweep = if (isRace) (0.12 + intensity * 0.05) else (0.09 + 0.03 * (barIdx / 3.0))
                    bassLp += filterSweep * (rawBass - bassLp)
                    val sidechain = if (stepIdx % 4 == 0) (0.30 + 0.70 * stepPos) else 1.0
                    val bEnv = (0.25 + 0.75 * (stepPos / 0.030).coerceIn(0.0, 1.0)) * (1.0 - stepPos * 0.18)
                    val bass = bassLp * bEnv * sidechain * (if (isRace) 0.46 else 0.42)

                    // Lush wide chord pad (warm chorus shimmer)
                    val targetPadHz = if (isRace) score.padRoots[barIdx] * 0.5 else menuRoots[barIdx]
                    val targetThird = if (isRace) 1.1892 else menuThirdRatios[barIdx]
                    smoothedPadHz += (targetPadHz - smoothedPadHz) * 0.0018
                    smoothedThirdRatio += (targetThird - smoothedThirdRatio) * 0.0020
                    padPhase1 += twoPi * smoothedPadHz / sampleRate
                    padPhase2 += twoPi * (smoothedPadHz * smoothedThirdRatio) / sampleRate
                    padPhase3 += twoPi * (smoothedPadHz * 1.4983) / sampleRate
                    padPhase4 += twoPi * (smoothedPadHz * 1.003 * 2.0) / sampleRate
                    if (padPhase1 >= twoPi) padPhase1 -= twoPi
                    if (padPhase2 >= twoPi) padPhase2 -= twoPi
                    if (padPhase3 >= twoPi) padPhase3 -= twoPi
                    if (padPhase4 >= twoPi) padPhase4 -= twoPi
                    val rawPad = sin(padPhase1) * 0.42 + sin(padPhase2) * 0.28 + sin(padPhase3) * 0.28 + sin(padPhase4) * 0.12
                    val padAlpha = if (isRace) 0.05 else (0.045 + 0.030 * sin((globalStep / 64.0) * PI))
                    padLp += padAlpha * (rawPad - padLp)
                    val padSidechain = if (isRace) 1.0 else (0.65 + 0.35 * sidechain)
                    val pad = padLp * padSidechain * (if (isRace) 0.22 else 0.34)

                    // Smooth 16th-note crystalline arpeggio
                    val arpHz = if (isRace) score.bassNotes[stepIdx] * 2.0 else menuArpNotes[globalStep]
                    arpPhase += twoPi * arpHz / sampleRate
                    if (arpPhase >= twoPi) arpPhase -= twoPi
                    val arpRaw = sin(arpPhase) * 0.72 + (2.0 / PI) * kotlin.math.asin(sin(arpPhase)) * 0.28
                    arpLp += (if (isRace) 0.14 else 0.10 + 0.03 * (barIdx / 3.0)) * (arpRaw - arpLp)
                    val arpEnv = (stepPos / 0.032).coerceIn(0.0, 1.0) * exp(-stepPos * (if (isRace) 5.0 else 4.0))
                    val arp = arpLp * arpEnv * (if (isRace) 0.20 else 0.21)

                    // Bold, high-energy dual sawtooth + sine lead synth per screen!
                    val candidateHz = if (isRace) score.leadNotes[stepIdx] * 0.5 else score.leadNotes[stepIdx] * 0.5
                    if (candidateHz > 20.0) lastLeadHz = candidateHz
                    leadPhase += twoPi * lastLeadHz / sampleRate
                    leadPhase2 += twoPi * (lastLeadHz * 1.005) / sampleRate
                    if (leadPhase >= twoPi) leadPhase -= twoPi
                    if (leadPhase2 >= twoPi) leadPhase2 -= twoPi
                    val activeGain = if (candidateHz > 20.0) {
                        (stepPos / 0.024).coerceIn(0.0, 1.0) * exp(-stepPos * (if (isRace) 3.4 else 2.8))
                    } else {
                        0.0
                    }
                    val sawL = (leadPhase / twoPi) * 2.0 - 1.0
                    val rawLead = (sin(leadPhase) * 0.42 + sin(leadPhase2) * 0.28 + sawL * 0.30)
                    leadLp += (if (isRace) 0.16 else 0.18 * score.bright.toDouble()) * (rawLead * activeGain - leadLp)
                    val lead = leadLp * (if (isRace) (0.30 + intensity * 0.10) else 0.34)

                    // Gentle airy shimmer sweep in menu bar 4 (removed harsh white-noise rasp)
                    var riser = 0.0
                    if (!isRace && globalStep >= 56) {
                        val rNorm = ((globalStep - 56) + stepPos) / 8.0
                        val rRaw = Random.nextDouble(-1.0, 1.0)
                        riserLp += (0.025 + rNorm * 0.06) * (rRaw - riserLp)
                        riser = riserLp * (rNorm * rNorm) * 0.035
                    }

                    val rawMix = (kick + snare + hat + bass + pad + arp + lead + riser) * masterGain
                    val softLimited = tanh(rawMix * 0.92)
                    buffer[i] = (softLimited * 28500.0).toInt().coerceIn(-31000, 31000).toShort()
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

                val sVol = (masterVolume * sfxVolume).coerceIn(0f, 1.5f)
                val rpmVol = (0.14f + spd.coerceAtMost(1f) * 0.16f + if (engineNitro) 0.08f else 0f) * sVol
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

    private fun canPlaySfx(): Boolean = !isMuted && !sfxMuted && !appPaused && (masterVolume * sfxVolume) > 0.01f

    private fun allowSfx(key: String, minGapMs: Long): Boolean {
        if (!canPlaySfx()) return false
        val now = System.currentTimeMillis()
        val prev = sfxCooldowns[key] ?: 0L
        if (now - prev < minGapMs) return false
        sfxCooldowns[key] = now
        return true
    }

    private fun scaledGain(base: Float): Float = (base * masterVolume * sfxVolume).coerceIn(0f, 0.95f)

    fun playUiClick() {
        if (!allowSfx("ui_click", 45L)) return
        playTone(620.0, 920.0, 55, scaledGain(0.14f))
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
        // Intentionally silent per user preference (no chime when grabbing pickups).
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

    /** Crackling high-voltage electric bolt sound when an enemy PLASMA_LANCE is chasing the player. */
    fun playPlasmaPursuit(proximity01: Float) {
        val gap = (420L - (proximity01.coerceIn(0f, 1f) * 240f).toLong()).coerceIn(150L, 420L)
        if (!allowSfx("plasma_pursuit", gap)) return
        thread(isDaemon = true) {
            val durMs = 155
            val count = (sampleRate * durMs) / 1000
            val pcm = ShortArray(count)
            var p1 = 0.0
            var p2 = 0.0
            val gain = scaledGain(0.18f + 0.18f * proximity01.coerceIn(0f, 1f))
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val crackle = if (Random.nextFloat() < 0.08f) Random.nextDouble(-1.0, 1.0) else 0.0
                val f1 = 160.0 + 480.0 * sin(t * PI * 3.0) * sin(t * PI * 3.0)
                val f2 = 980.0 + 620.0 * (1.0 - t)
                p1 += 2.0 * PI * f1 / sampleRate
                p2 += 2.0 * PI * f2 / sampleRate
                val hum = sin(p1) * 0.45 + sin(p2) * 0.30
                val env = (1.0 - t * 0.45) * (if (t < 0.06) t / 0.06 else 1.0)
                val s = tanh((hum + crackle * 0.9) * 1.45) * env * gain
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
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

    fun playImpact(heavy: Boolean = false) {
        if (!allowSfx(if (heavy) "impact_heavy" else "impact_light", 110L)) return
        if (heavy) {
            playNoiseSweep(155.0, 28.0, 320, scaledGain(0.48f))
        } else {
            playNoiseSweep(220.0, 62.0, 175, scaledGain(0.28f))
        }
    }

    fun playOvertakeWhoosh() {
        if (!allowSfx("overtake", 650L)) return
        playNoiseSweep(920.0, 240.0, 210, scaledGain(0.20f))
    }

    fun playBestLap() {
        if (!allowSfx("best_lap", 1500L)) return
        thread(isDaemon = true) {
            playSync(587.33, 85, scaledGain(0.20f))
            playSync(880.00, 110, scaledGain(0.22f))
            playSync(1174.66, 200, scaledGain(0.24f))
        }
    }

    fun playTakedown() {
        if (!allowSfx("takedown", 280L)) return
        playNoiseSweep(165.0, 28.0, 440, scaledGain(0.48f))
    }

    fun playStarEarned(starIndex: Int) {
        if (!canPlaySfx()) return
        val base = when (starIndex.coerceIn(0, 2)) {
            0 -> 523.25
            1 -> 659.25
            else -> 783.99
        }
        thread(isDaemon = true) {
            playSync(base, 85, scaledGain(0.20f))
            playSync(base * 1.25, 160, scaledGain(0.24f))
        }
    }

    fun playVictory() {
        if (!allowSfx("finish_fanfare", 2000L)) return
        thread(isDaemon = true) {
            playSync(261.63, 140, scaledGain(0.22f))
            playSync(329.63, 140, scaledGain(0.22f))
            playSync(392.00, 180, scaledGain(0.24f))
            playSync(523.25, 420, scaledGain(0.28f))
        }
    }

    fun playDefeat() {
        if (!allowSfx("finish_fanfare", 2000L)) return
        thread(isDaemon = true) {
            playSync(293.66, 170, scaledGain(0.22f))
            playSync(261.63, 170, scaledGain(0.21f))
            playSync(220.00, 220, scaledGain(0.20f))
            playSync(174.61, 420, scaledGain(0.22f))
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
