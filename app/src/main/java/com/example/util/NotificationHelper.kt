package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    private const val CHANNEL_ID = "apex_blitz_race_events"
    private const val CHANNEL_NAME = "Événements de course"
    private const val ENGAGE_CHANNEL_ID = "apex_blitz_engagement"
    private const val ENGAGE_CHANNEL_NAME = "Défis & rappels Apex Blitz"
    private const val PREFS = "apex_blitz_notifications"
    private const val KEY_PENDING_MSG = "pending_msg_title_body"
    private const val KEY_LAST_ENGAGE_MS = "last_engage_ms"

    private val engagementMessagesFr = listOf(
        "🏁 La piste vous attend !" to "🔥 Une nouvelle épreuve Carrière vous attend. Prenez la 1re place dès maintenant !",
        "⚡ Vos rivaux chauffent la gomme !" to "🌍 Connectez-vous pour défendre votre classement mondial sur Apex Blitz.",
        "🚫 Mode Sans Pouvoirs !" to "🏆 Testez votre vrai talent de pilote sur les nouveaux duels 1er obligatoire !",
        "🏎️ Nouvelles voitures au Garage" to "💰 Cumulez des crédits pour débloquer les bolides de Classe S !",
        "💥 Grille 30 Pilotes !" to "🚗 Tunnels, viaducs, nitro et 29 rivaux : lancez un sprint explosif maintenant !"
    )

    private val engagementMessagesEn = listOf(
        "🏁 The track is waiting!" to "🔥 Your next Career event is ready. Grab 1st place now!",
        "⚡ Rivals are warming up!" to "🌍 Jump back in to defend your Apex Blitz global ranking.",
        "🚫 No Power-Ups Challenge!" to "🏆 Prove your pure driving skill in 1st-place-only duels!",
        "🏎️ New cars in the Garage" to "💰 Earn credits to unlock lightning-fast Class S machines!",
        "💥 30-Racer Grid!" to "🚗 Tunnels, viaducts, nitro and 29 rivals — launch an explosive sprint now!"
    )

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "Alertes en direct pendant les courses en ligne et amicales."
                        enableVibration(true)
                    }
                )
            }
            if (nm.getNotificationChannel(ENGAGE_CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(ENGAGE_CHANNEL_ID, ENGAGE_CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "Rappels de défis, nouveautés et courses Apex Blitz."
                        enableVibration(true)
                    }
                )
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun launchIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showOpponentQuitNotification(context: Context, opponentName: String) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        try {
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Apex Blitz")
                .setContentText("$opponentName a démissionné de la course.")
                .setContentIntent(launchIntent(context))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context)
                .notify((opponentName.hashCode() and 0x7FFF) + 4000, notif)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    /** Queues an engagement notification when offline so it is delivered immediately once internet returns. */
    fun enqueuePendingNotification(context: Context, title: String, body: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_MSG, "$title||$body")
            .apply()
    }

    /** Fires any queued offline notification right when connectivity is restored. */
    fun flushPendingNotifications(context: Context) {
        if (!hasNotificationPermission(context)) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PENDING_MSG, null) ?: return
        prefs.edit().remove(KEY_PENDING_MSG).apply()
        val parts = raw.split("||", limit = 2)
        if (parts.size == 2) {
            postEngagement(context, parts[0], parts[1], 7100)
        }
    }

    /** Picks a fresh varied notification; if offline, queues it to fire as soon as internet reconnects. */
    fun triggerOrQueueEngagement(context: Context, isOnline: Boolean, langCode: String = AppLocale.getSavedLanguageCode(context)) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastMs = prefs.getLong(KEY_LAST_ENGAGE_MS, 0L)
        val now = System.currentTimeMillis()
        // Avoid spamming more than once every 4 hours
        if (now - lastMs < 4L * 3600_000L) return
        val pool = if (langCode == "fr") engagementMessagesFr else engagementMessagesEn
        val (title, body) = pool[((now / 1000L) % pool.size).toInt().coerceIn(0, pool.lastIndex)]
        if (!isOnline) {
            enqueuePendingNotification(context, title, body)
        } else if (hasNotificationPermission(context)) {
            prefs.edit().putLong(KEY_LAST_ENGAGE_MS, now).apply()
            postEngagement(context, title, body, 7200 + ((now / 1000L) % 20).toInt())
        }
    }

    /** Shows a remote announcement published from Firebase Console (games/apex_blitz/announcements). */
    fun showBroadcastNotification(context: Context, title: String, body: String, notifId: Int = 8801) {
        if (body.isBlank()) return
        if (!hasNotificationPermission(context)) {
            enqueuePendingNotification(context, title, body)
            return
        }
        postEngagement(context, title.ifBlank { "📢 Apex Blitz" }, body, notifId)
    }

    private fun postEngagement(context: Context, title: String, body: String, notifId: Int) {
        ensureChannel(context)
        try {
            val notif = NotificationCompat.Builder(context, ENGAGE_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(launchIntent(context))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(notifId, notif)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }
}
