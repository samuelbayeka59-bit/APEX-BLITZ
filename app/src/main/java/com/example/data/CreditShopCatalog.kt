package com.example.data

import android.content.Context

data class CreditPackOffer(
    val id: String,
    val title: String,
    val priceDisplay: String,
    val credits: Long,
    val creditsFormatted: String,
    val badge: String? = null,
    val isWelcomeOffer: Boolean = false,
    val accentHex: Long = 0xFF00E5FFL
)

object CreditShopCatalog {
    private const val PREFS_NAME = "apex_blitz_shop_prefs"
    private const val KEY_WELCOME_EXPIRES_AT = "welcome_offer_expires_at_ms"
    private const val WELCOME_DURATION_MS = 72L * 60L * 60L * 1000L

    val WELCOME_OFFER = CreditPackOffer(
        id = "welcome_first_purchase",
        title = "OFFRE DE BIENVENUE - PREMIER ACHAT",
        priceDisplay = "1,99 $",
        credits = 50_000L,
        creditsFormatted = "50 000 CR",
        badge = "OFFRE 72H",
        isWelcomeOffer = true,
        accentHex = 0xFFFFD54FL
    )

    val STANDARD_PACKS: List<CreditPackOffer> = listOf(
        CreditPackOffer(
            id = "pack_pilote",
            title = "PACK PILOTE",
            priceDisplay = "1,99 $",
            credits = 25_000L,
            creditsFormatted = "25 000 CR",
            accentHex = 0xFF00E5FFL
        ),
        CreditPackOffer(
            id = "pack_combat",
            title = "PACK COMBAT",
            priceDisplay = "4,99 $",
            credits = 75_000L,
            creditsFormatted = "75 000 CR",
            accentHex = 0xFF69F0AEL
        ),
        CreditPackOffer(
            id = "pack_apex",
            title = "PACK APEX",
            priceDisplay = "9,99 $",
            credits = 180_000L,
            creditsFormatted = "180 000 CR",
            badge = "LE PLUS POPULAIRE",
            accentHex = 0xFFFF4081L
        ),
        CreditPackOffer(
            id = "pack_legende",
            title = "PACK LÉGENDE",
            priceDisplay = "19,99 $",
            credits = 420_000L,
            creditsFormatted = "420 000 CR",
            accentHex = 0xFF7C4DFFL
        ),
        CreditPackOffer(
            id = "pack_behemoth",
            title = "PACK BEHEMOTH",
            priceDisplay = "29,99 $",
            credits = 750_000L,
            creditsFormatted = "750 000 CR",
            badge = "MEILLEURE VALEUR",
            accentHex = 0xFFFFAB00L
        ),
        CreditPackOffer(
            id = "pack_f1x",
            title = "PACK F1-X",
            priceDisplay = "49,99 $",
            credits = 1_450_000L,
            creditsFormatted = "1 450 000 CR",
            accentHex = 0xFFFF1744L
        ),
        CreditPackOffer(
            id = "pack_titan",
            title = "PACK TITAN",
            priceDisplay = "69,99 $",
            credits = 2_150_000L,
            creditsFormatted = "2 150 000 CR",
            badge = "PRO",
            accentHex = 0xFF00E676L
        ),
        CreditPackOffer(
            id = "pack_hyperion",
            title = "PACK HYPERION",
            priceDisplay = "99,99 $",
            credits = 3_400_000L,
            creditsFormatted = "3 400 000 CR",
            badge = "ULTRAMAX",
            accentHex = 0xFFFFD600L
        )
    )

    fun getWelcomeOfferExpiryMs(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getLong(KEY_WELCOME_EXPIRES_AT, 0L)
        if (existing > 0L) return existing
        val expiry = System.currentTimeMillis() + WELCOME_DURATION_MS
        prefs.edit().putLong(KEY_WELCOME_EXPIRES_AT, expiry).apply()
        return expiry
    }

    fun formatCountdown(remainingMs: Long): String {
        val clamped = remainingMs.coerceAtLeast(0L)
        val totalSeconds = clamped / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format("%02dh %02dm %02ds", hours, minutes, seconds)
    }
}
