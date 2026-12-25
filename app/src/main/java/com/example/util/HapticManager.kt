package com.example.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class HapticKind(val durationMs: Long, val amplitude: Int) {
    PICKUP(16L, 55),          // Small gentle tap on pickup
    FIRE(62L, 225),           // Strong kick when attacking
    HIT(110L, 255),           // Hard punch when hit
    COLLISION(88L, 240),      // Heavy jolt on collision
    WRECK(240L, 255),         // Intense triple rumble on wreck
    NITRO(44L, 165),
    SHIELD(48L, 150),
    REPAIR(32L, 100),
    COUNTDOWN_TICK(20L, 90),
    COUNTDOWN_GO(105L, 245)
}

class HapticManager(context: Context) {
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(VibratorManager::class.java)
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    @Volatile
    var enabled: Boolean = true

    fun trigger(kind: HapticKind) {
        if (!enabled) return
        val vib = vibrator ?: return
        try {
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (kind) {
                    HapticKind.WRECK ->
                        VibrationEffect.createWaveform(longArrayOf(0, 90, 35, 130, 40, 120), intArrayOf(0, 255, 0, 255, 0, 230), -1)
                    HapticKind.HIT ->
                        VibrationEffect.createWaveform(longArrayOf(0, 68, 28, 72), intArrayOf(0, 255, 0, 245), -1)
                    HapticKind.COLLISION ->
                        VibrationEffect.createWaveform(longArrayOf(0, 56, 22, 54), intArrayOf(0, 245, 0, 215), -1)
                    HapticKind.FIRE ->
                        VibrationEffect.createWaveform(longArrayOf(0, 46, 18, 36), intArrayOf(0, 235, 0, 190), -1)
                    else ->
                        VibrationEffect.createOneShot(kind.durationMs, kind.amplitude.coerceIn(1, 255))
                }
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(kind.durationMs)
            }
        } catch (_: Exception) {
        }
    }
}
