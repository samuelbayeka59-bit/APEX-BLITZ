package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-arms internet-triggered background notification jobs after device reboot or app update
 * so notifications continue arriving when the phone connects to internet even before opening the game.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            EngagementJobService.schedule(context.applicationContext)
        }
    }
}
