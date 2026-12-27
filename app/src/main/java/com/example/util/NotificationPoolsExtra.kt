package com.example.util

/**
 * Generates 12 distinct localized engagement notifications, channel names, and
 * opponent-quit alerts for all 17 additional languages beyond FR/EN/ES so every
 * language in [AppLocale.supportedLanguages] receives native notifications.
 */
internal object NotificationPoolsExtra {

    fun poolFor(langCode: String): List<Pair<String, String>>? {
        val code = langCode.lowercase()
        if (code == "fr" || code == "en" || code == "es") return null
        val s = AppStrings.forCode(code)
        val cryo = com.example.data.GameCatalog.powerUpName(com.example.data.PowerUpType.CRYO_LOCK, code)
        val cut = com.example.data.GameCatalog.powerUpName(com.example.data.PowerUpType.POWER_CUT, code)
        val storm = com.example.data.GameCatalog.powerUpName(com.example.data.PowerUpType.VOLT_STORM, code)
        val phase = com.example.data.GameCatalog.powerUpName(com.example.data.PowerUpType.PHASE_SHIFT, code)
        val grav = com.example.data.GameCatalog.powerUpName(com.example.data.PowerUpType.GRAVITY_WELL, code)
        return listOf(
            "🏁 ${s.careerHeader} • ${s.play}!" to "${s.careerNext} — ${s.homeQuickRaceDesc}",
            "⚡ ${s.mpLeaderboardTitle}!" to "${s.mpTitle}: ${s.homeLeaderboard}",
            "🚫 ${s.careerPureRaceBadge}!" to "${s.careerMustWin} • ${s.careerNoPowerUps}",
            "🏎️ ${s.garageTitle}" to "${s.credits} — ${s.homeSelectedCar}",
            "💥 ${s.careerModeGrid30}!" to "${s.homeTracksLabel} • ${s.homeHeroBadge}",
            "🧊 $cryo!" to "${s.shopTitle}: ${s.shopSubtitle}",
            "⚡ $cut!" to com.example.data.GameCatalog.powerUpDescription(com.example.data.PowerUpType.POWER_CUT, code),
            "🌩️ $storm!" to com.example.data.GameCatalog.powerUpDescription(com.example.data.PowerUpType.VOLT_STORM, code),
            "👥 ${s.friends}!" to ExtraUiStrings.friendCodeExpiryNote(code),
            "🏆 ${s.careerStars} x3!" to "${s.careerModeLegends} • ${s.careerPlay}",
            "👻 $phase!" to com.example.data.GameCatalog.powerUpDescription(com.example.data.PowerUpType.PHASE_SHIFT, code),
            "💎 $grav • ${s.shopUpgrade}!" to s.shopCapRuleNote
        )
    }

    fun raceChannelName(langCode: String): String = when (langCode.lowercase()) {
        "fr" -> "Événements de course"; "es" -> "Eventos de carrera"; "pt" -> "Eventos de corrida"
        "de" -> "Rennereignisse"; "it" -> "Eventi di gara"; "ar" -> "أحداث السباق"
        "hi" -> "रेस इवेंट्स"; "zh" -> "比赛事件"; "ja" -> "レースイベント"
        "ko" -> "레이스 이벤트"; "ru" -> "События гонки"; "tr" -> "Yarış etkinlikleri"
        "nl" -> "Race-events"; "pl" -> "Wydarzenia wyścigu"; "sv" -> "Tävlingshändelser"
        "id" -> "Acara balapan"; "vi" -> "Sự kiện đua"; "sw" -> "Matukio ya mbio"
        "ro" -> "Evenimente de cursă"
        else -> "Race events"
    }

    fun engageChannelName(langCode: String): String = when (langCode.lowercase()) {
        "fr" -> "Défis & rappels Apex Blitz"; "es" -> "Retos y avisos Apex Blitz"; "pt" -> "Desafios Apex Blitz"
        "de" -> "Apex Blitz Herausforderungen"; "it" -> "Sfide Apex Blitz"; "ar" -> "تحديات Apex Blitz"
        "hi" -> "Apex Blitz चुनौतियाँ"; "zh" -> "Apex Blitz 挑战提醒"; "ja" -> "Apex Blitz チャレンジ"
        "ko" -> "Apex Blitz 챌린지"; "ru" -> "Испытания Apex Blitz"; "tr" -> "Apex Blitz görevleri"
        "nl" -> "Apex Blitz uitdagingen"; "pl" -> "Wyzwania Apex Blitz"; "sv" -> "Apex Blitz utmaningar"
        "id" -> "Tantangan Apex Blitz"; "vi" -> "Thử thách Apex Blitz"; "sw" -> "Changamoto za Apex Blitz"
        "ro" -> "Provocări Apex Blitz"
        else -> "Apex Blitz challenges & alerts"
    }

    fun opponentQuitText(langCode: String, name: String): String = when (langCode.lowercase()) {
        "fr" -> "$name a quitté la course."; "es" -> "$name abandonó la carrera."; "pt" -> "$name saiu da corrida."
        "de" -> "$name hat das Rennen verlassen."; "it" -> "$name ha lasciato la gara."; "ar" -> "غادر $name السباق."
        "hi" -> "$name रेस से बाहर हो गया।"; "zh" -> "$name 退出了比赛。"; "ja" -> "$name がレースを退出しました。"
        "ko" -> "$name 님이 레이스를 떠났습니다."; "ru" -> "$name покинул гонку."; "tr" -> "$name yarıştan ayrıldı."
        "nl" -> "$name heeft de race verlaten."; "pl" -> "$name opuścił wyścig."; "sv" -> "$name lämnade loppet."
        "id" -> "$name meninggalkan balapan."; "vi" -> "$name đã rời cuộc đua."; "sw" -> "$name ameondoka kwenye mbio."
        "ro" -> "$name a părăsit cursa."
        else -> "$name left the race."
    }
}
