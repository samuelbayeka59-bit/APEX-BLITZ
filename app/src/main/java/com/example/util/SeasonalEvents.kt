package com.example.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.temporal.TemporalAdjusters

enum class SeasonalEventId {
    NEW_YEAR,
    VALENTINE,
    WOMENS_DAY,
    APRIL_FOOLS,
    EASTER,
    LABOR_DAY,
    SUMMER_SOLSTICE,
    BASTILLE_DAY,
    HALLOWEEN,
    THANKSGIVING,
    CHRISTMAS
}

enum class SeasonalParticleStyle {
    CONFETTI,
    HEARTS,
    PETALS,
    SPARKS,
    SNOW,
    PUMPKINS,
    SUNRAYS
}

data class ActiveSeasonalEvent(
    val id: SeasonalEventId,
    val title: String,
    val subtitle: String,
    val badge: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val particleStyle: SeasonalParticleStyle
)

/**
 * Year-agnostic automatic 2-day seasonal event calendar.
 * Uses the Gregorian Anonymous algorithm (Computus) for Easter Sunday
 * and the 4th Thursday of November for Thanksgiving.
 */
object SeasonalEvents {

    fun getActiveEvent(date: LocalDate = LocalDate.now()): ActiveSeasonalEvent? {
        val month = date.month
        val day = date.dayOfMonth
        val year = date.year

        // 31 Dec -> 1 Jan (Bonne année {year})
        if (month == Month.DECEMBER && day == 31) {
            val nextYear = year + 1
            return ActiveSeasonalEvent(
                id = SeasonalEventId.NEW_YEAR,
                title = "BONNE ANNÉE $nextYear",
                subtitle = "Nuit néon explosive sur Apex Blitz !",
                badge = "RÉVEILLON",
                accentHex = 0xFFFFD54FL,
                secondaryHex = 0xFF00E5FFL,
                particleStyle = SeasonalParticleStyle.CONFETTI
            )
        }
        if (month == Month.JANUARY && day == 1) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.NEW_YEAR,
                title = "BONNE ANNÉE $year",
                subtitle = "À fond vers une nouvelle saison néon !",
                badge = "NOUVEL AN",
                accentHex = 0xFFFFD54FL,
                secondaryHex = 0xFF00E5FFL,
                particleStyle = SeasonalParticleStyle.CONFETTI
            )
        }

        // 25–26 Dec (Noël)
        if (month == Month.DECEMBER && (day == 25 || day == 26)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.CHRISTMAS,
                title = "JOYEUX NOËL",
                subtitle = "Courses hivernales sous les lumières néon",
                badge = "NOËL",
                accentHex = 0xFFFF3D5EL,
                secondaryHex = 0xFF69F0AEL,
                particleStyle = SeasonalParticleStyle.SNOW
            )
        }

        // 14–15 Feb (Saint-Valentin)
        if (month == Month.FEBRUARY && (day == 14 || day == 15)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.VALENTINE,
                title = "SAINT-VALENTIN",
                subtitle = "Vitesse & néons rose électrique",
                badge = "LOVE BLITZ",
                accentHex = 0xFFFF4081L,
                secondaryHex = 0xFFFF80ABL,
                particleStyle = SeasonalParticleStyle.HEARTS
            )
        }

        // 8–9 Mar (Journée des droits des femmes)
        if (month == Month.MARCH && (day == 8 || day == 9)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.WOMENS_DAY,
                title = "8 MARS • CÉLÉBRATION",
                subtitle = "Hommage aux pilotes d'exception",
                badge = "ÉVÉNEMENT",
                accentHex = 0xFFE040FBL,
                secondaryHex = 0xFF7C4DFFL,
                particleStyle = SeasonalParticleStyle.PETALS
            )
        }

        // Easter Sunday & Monday (dynamic Computus)
        val easterSunday = computeEasterSunday(year)
        if (date == easterSunday || date == easterSunday.plusDays(1)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.EASTER,
                title = "WEEK-END DE PÂQUES",
                subtitle = "Chasse aux raccourcis & bonus sur la piste",
                badge = "PÂQUES",
                accentHex = 0xFFFFD54FL,
                secondaryHex = 0xFF69F0AEL,
                particleStyle = SeasonalParticleStyle.CONFETTI
            )
        }

        // 1–2 Apr (Poisson d'Avril)
        if (month == Month.APRIL && (day == 1 || day == 2)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.APRIL_FOOLS,
                title = "AVRIL EN FOLIE",
                subtitle = "Pluie d'éclairs plasma & pièges surprises",
                badge = "SURPRISE",
                accentHex = 0xFF00E5FFL,
                secondaryHex = 0xFFFFEA00L,
                particleStyle = SeasonalParticleStyle.SPARKS
            )
        }

        // 1–2 May
        if (month == Month.MAY && (day == 1 || day == 2)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.LABOR_DAY,
                title = "FÊTE DU 1ER MAI",
                subtitle = "Pause turbo & courses à plein régime",
                badge = "1ER MAI",
                accentHex = 0xFF69F0AEL,
                secondaryHex = 0xFFE0F7FAL,
                particleStyle = SeasonalParticleStyle.PETALS
            )
        }

        // 21–22 Jun (Fête de la musique / Solstice)
        if (month == Month.JUNE && (day == 21 || day == 22)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.SUMMER_SOLSTICE,
                title = "NUIT D'ÉTÉ & SON",
                subtitle = "Solstice électro à fond sur l'asphalte",
                badge = "SOLSTICE",
                accentHex = 0xFFFFAB00L,
                secondaryHex = 0xFFFF4081L,
                particleStyle = SeasonalParticleStyle.SUNRAYS
            )
        }

        // 14–15 Jul
        if (month == Month.JULY && (day == 14 || day == 15)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.BASTILLE_DAY,
                title = "FEU D'ARTIFICE",
                subtitle = "Édition spéciale bleu-blanc-rouge néon",
                badge = "14 JUILLET",
                accentHex = 0xFF2979FFL,
                secondaryHex = 0xFFFF1744L,
                particleStyle = SeasonalParticleStyle.SPARKS
            )
        }

        // 31 Oct – 1 Nov (Halloween)
        if ((month == Month.OCTOBER && day == 31) || (month == Month.NOVEMBER && day == 1)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.HALLOWEEN,
                title = "HALLOWEEN BLITZ",
                subtitle = "Sous-sols hantés & turbo citrouille",
                badge = "HALLOWEEN",
                accentHex = 0xFFFF6D00L,
                secondaryHex = 0xFFAA00FFL,
                particleStyle = SeasonalParticleStyle.PUMPKINS
            )
        }

        // Thanksgiving (4th Thursday + Friday of November)
        val thanksgiving = computeThanksgiving(year)
        if (date == thanksgiving || date == thanksgiving.plusDays(1)) {
            return ActiveSeasonalEvent(
                id = SeasonalEventId.THANKSGIVING,
                title = "THANKSGIVING",
                subtitle = "Week-end spécial vitesse & gratitude",
                badge = "SPÉCIAL",
                accentHex = 0xFFFF9100L,
                secondaryHex = 0xFFFFD54FL,
                particleStyle = SeasonalParticleStyle.PETALS
            )
        }

        return null
    }

    /**
     * Anonymous Gregorian algorithm (Meeus/Jones/Butcher) for Easter Sunday.
     */
    fun computeEasterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }

    /**
     * Returns the 4th Thursday of November for the given year.
     */
    fun computeThanksgiving(year: Int): LocalDate {
        val novFirst = LocalDate.of(year, Month.NOVEMBER, 1)
        return novFirst.with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY))
    }
}
