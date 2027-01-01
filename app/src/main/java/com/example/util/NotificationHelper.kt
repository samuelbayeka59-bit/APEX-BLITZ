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
    private const val ENGAGE_CHANNEL_ID = "apex_blitz_engagement"
    private const val PREFS = "apex_blitz_notifications"
    private const val KEY_PENDING_MSG = "pending_msg_title_body"
    private const val KEY_LAST_ENGAGE_MS = "last_engage_ms"
    private const val KEY_LAST_INDEX = "last_engage_index"

    // 12 distinct varied messages per language (anti-repeat via KEY_LAST_INDEX)
    val engagementMessagesFr: List<Pair<String, String>> = listOf(
        "🏁 La piste vous attend !" to "Une nouvelle épreuve Carrière vous attend. Prenez la 1re place dès maintenant !",
        "⚡ Vos rivaux chauffent la gomme !" to "Connectez-vous pour défendre votre classement mondial sur Apex Blitz.",
        "🚫 Mode Sans Pouvoirs !" to "Prouvez votre vrai talent de pilote : seuls les 3 premiers se qualifient !",
        "🏎️ Nouveaux bolides au Garage" to "Cumulez des crédits pour débloquer les hypercars de Classe S !",
        "💥 Grille 30 Pilotes !" to "Tunnels, viaducs, nitro et 29 rivaux : lancez un sprint explosif maintenant !",
        "🧊 Pouvoir Gel Total 3s !" to "Découvrez les 10 pouvoirs légendaires dans la Boutique du Garage.",
        "⚡ Panne Élec. 5s !" to "Déstabilisez vos adversaires avec le nouveau pouvoir légendaire !",
        "🌧️ Orage sur la Côte !" to "Pouvez-vous maîtriser le dérapage sous pluie battante ?",
        "👥 Défiez vos amis !" to "Générez un code ami et lancez un salon privé instantanément.",
        "🏆 Objectif : 3 Étoiles" to "Chaque secteur vous rapproche des Légendes Apex. En piste !",
        "🔥 Bonus d'aspiration !" to "Collez le pare-chocs adverse pour déclencher un dépassement éclair.",
        "💎 Améliorez vos pouvoirs" to "Montez vos 5 pouvoirs de Base et vos Légendaires jusqu'au niveau 5 !"
    )

    val engagementMessagesEn: List<Pair<String, String>> = listOf(
        "🏁 The track is waiting!" to "Your next Career event is ready. Grab 1st place now!",
        "⚡ Rivals are warming up!" to "Jump back in to defend your Apex Blitz global ranking.",
        "🚫 No Power-Ups Challenge!" to "Prove your pure driving skill: only the Top 3 qualify!",
        "🏎️ New cars in the Garage" to "Earn credits to unlock lightning-fast Class S machines!",
        "💥 30-Racer Grid!" to "Tunnels, viaducts, nitro and 29 rivals — launch an explosive sprint now!",
        "🧊 Cryo Lock 3s!" to "Discover all 10 Legendary power-ups inside the Garage Shop.",
        "⚡ Power Cut 5s!" to "Cut your rival's power and watch them skid out wildly!",
        "🌧️ Storm Coast awaits!" to "Can you master wet-asphalt drifting at full nitro speed?",
        "👥 Challenge your friends!" to "Generate a friend code and race in a private room now.",
        "🏆 Chase 3 Stars!" to "Every sector moves you closer to Apex Legends. Hit the gas!",
        "🔥 Slipstream Boost!" to "Draft behind rivals for a blazing high-speed overtake.",
        "💎 Upgrade your Power-Ups" to "Level up all 5 Base and 10 Legendary powers up to Level 5!"
    )

    val engagementMessagesEs: List<Pair<String, String>> = listOf(
        "🏁 ¡La pista te espera!" to "Tu próximo evento de Carrera está listo. ¡Consigue el 1.º puesto!",
        "⚡ ¡Tus rivales calientan motores!" to "Vuelve a entrar para defender tu ranking mundial en Apex Blitz.",
        "🚫 ¡Desafío Sin Poderes!" to "Demuestra tu verdadera habilidad al volante en duelos 1.º obligatorio.",
        "🏎️ Nuevos autos en el Garaje" to "Gana créditos para desbloquear máquinas increíbles de Clase S.",
        "💥 ¡Parrilla de 30 Pilotos!" to "Túneles, viaductos, nitro y 29 rivales: ¡lanza un sprint explosivo!",
        "🧊 ¡Hielo Total 3s!" to "Descubre los 10 poderes Legendarios en la Tienda del Garaje.",
        "⚡ ¡Corte Eléctrico 5s!" to "Corta la electricidad de tu rival y míralo derrapar sin control.",
        "🌧️ ¡Costa Tormenta!" to "¿Podrás dominar el derrape bajo lluvia torrencial?",
        "👥 ¡Reta a tus amigos!" to "Genera un código de amigo y crea una sala privada ahora.",
        "🏆 ¡Por las 3 Estrellas!" to "Cada sector te acerca a las Leyendas Apex. ¡Acelera!",
        "🔥 ¡Impulso de rebufo!" to "Pégate al rival delante de ti para un adelantamiento relámpago.",
        "💎 Mejora tus poderes" to "Sube tus 5 poderes Base y 10 Legendarios hasta el nivel 5."
    )

    fun poolFor(langCode: String): List<Pair<String, String>> =
        NotificationPoolsExtra.poolFor(langCode) ?: when (langCode.lowercase()) {
            "fr" -> engagementMessagesFr
            "es" -> engagementMessagesEs
            else -> engagementMessagesEn
        }

    /** Picks an index strictly different from [lastIndex] so consecutive notifications never repeat. */
    fun pickNextIndex(poolSize: Int, lastIndex: Int, seed: Long): Int {
        if (poolSize <= 1) return 0
        val raw = ((seed.ushr(0)) % poolSize.toLong()).toInt().coerceIn(0, poolSize - 1)
        return if (raw == lastIndex) (raw + 1) % poolSize else raw
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val lang = AppLocale.getSavedLanguageCode(context)
            val raceChannelName = NotificationPoolsExtra.raceChannelName(lang)
            val engageChannelName = NotificationPoolsExtra.engageChannelName(lang)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, raceChannelName, NotificationManager.IMPORTANCE_HIGH).apply {
                        enableVibration(true)
                    }
                )
            }
            if (nm.getNotificationChannel(ENGAGE_CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(ENGAGE_CHANNEL_ID, engageChannelName, NotificationManager.IMPORTANCE_DEFAULT).apply {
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

    fun showOpponentQuitNotification(
        context: Context,
        opponentName: String,
        langCode: String = AppLocale.getSavedLanguageCode(context)
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val msg = NotificationPoolsExtra.opponentQuitText(langCode, opponentName)
        try {
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Apex Blitz")
                .setContentText(msg)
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

    fun enqueuePendingNotification(context: Context, title: String, body: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_MSG, "$title||$body")
            .apply()
    }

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

    fun remainingCooldownMs(context: Context): Long {
        val lastMs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_ENGAGE_MS, 0L)
        val elapsed = System.currentTimeMillis() - lastMs
        return (4L * 3600_000L - elapsed).coerceAtLeast(0L)
    }

    /** Picks a fresh non-repeating localized notification; queues if offline, posts if online. */
    fun triggerOrQueueEngagement(
        context: Context,
        isOnline: Boolean,
        langCode: String = AppLocale.getSavedLanguageCode(context),
        force: Boolean = false
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastMs = prefs.getLong(KEY_LAST_ENGAGE_MS, 0L)
        val now = System.currentTimeMillis()
        if (!force && now - lastMs < 4L * 3600_000L) return

        val pool = poolFor(langCode)
        val lastIdx = prefs.getInt(KEY_LAST_INDEX, -1)
        val nextIdx = pickNextIndex(pool.size, lastIdx, now / 1000L + kotlin.random.Random.nextInt(1, 7))
        val (title, body) = pool[nextIdx]

        if (!isOnline) {
            enqueuePendingNotification(context, title, body)
        } else if (hasNotificationPermission(context)) {
            prefs.edit()
                .putLong(KEY_LAST_ENGAGE_MS, now)
                .putInt(KEY_LAST_INDEX, nextIdx)
                .apply()
            postEngagement(context, title, body, 7200 + nextIdx)
        }
    }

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
