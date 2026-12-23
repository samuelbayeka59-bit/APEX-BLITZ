package com.example.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class HapticKind(val durationMs: Long, val amplitude: Int) {
    PICKUP(28L, 120),
    FIRE(42L, 175),
    HIT(68L, 210),
    COLLISION(52L, 185),
    WRECK(180L, 255),
    NITRO(36L, 150),
    SHIELD(48L, 160),
    REPAIR(40L, 130),
    COUNTDOWN_TICK(22L, 100),
    COUNTDOWN_GO(95L, 240)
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
                val effect = if (kind == HapticKind.WRECK) {
                    VibrationEffect.createWaveform(longArrayOf(0, 70, 35, 110), intArrayOf(0, 240, 0, 255), -1)
                } else {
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
