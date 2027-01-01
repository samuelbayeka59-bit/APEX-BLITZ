package com.example

import com.example.data.AdMobManager
import com.example.data.AppUpdateManager
import com.example.data.CareerMode
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.RaceConfig
import com.example.data.RaceOutcome
import com.example.data.TrackId
import com.example.util.SeasonalEventId
import com.example.util.SeasonalEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class V1025SystemsTest {

    @Test
    fun seasonalEventsWorkYearAgnostically() {
        // New Year's Eve & Day across different years
        val dec31 = SeasonalEvents.getActiveEvent(LocalDate.of(2026, 12, 31))
        val jan01 = SeasonalEvents.getActiveEvent(LocalDate.of(2027, 1, 1))
        assertNotNull("Dec 31 must trigger New Year event", dec31)
        assertNotNull("Jan 1 must trigger New Year event", jan01)
        assertEquals(SeasonalEventId.NEW_YEAR, dec31?.id)
        assertEquals(SeasonalEventId.NEW_YEAR, jan01?.id)

        // Easter 2026 (April 5) & 2027 (March 28) via Computus
        val easter2026 = SeasonalEvents.computeEasterSunday(2026)
        assertEquals(LocalDate.of(2026, 4, 5), easter2026)
        assertEquals(SeasonalEventId.EASTER, SeasonalEvents.getActiveEvent(easter2026)?.id)
        assertEquals(SeasonalEventId.EASTER, SeasonalEvents.getActiveEvent(easter2026.plusDays(1))?.id)

        val easter2027 = SeasonalEvents.computeEasterSunday(2027)
        assertEquals(LocalDate.of(2027, 3, 28), easter2027)
        assertEquals(SeasonalEventId.EASTER, SeasonalEvents.getActiveEvent(easter2027)?.id)

        // Thanksgiving 2026 (4th Thursday of November = Nov 26)
        val tg2026 = SeasonalEvents.computeThanksgiving(2026)
        assertEquals(LocalDate.of(2026, 11, 26), tg2026)
        assertEquals(SeasonalEventId.THANKSGIVING, SeasonalEvents.getActiveEvent(tg2026)?.id)
        assertEquals(SeasonalEventId.THANKSGIVING, SeasonalEvents.getActiveEvent(tg2026.plusDays(1))?.id)

        // Ordinary non-event day returns null
        assertNull(SeasonalEvents.getActiveEvent(LocalDate.of(2026, 6, 15)))
    }

    @Test
    fun versionComparisonAndHttpsValidationAreStrict() {
        assertTrue(AppUpdateManager.compareVersions("1.0.2.5", "1.0.2.4") > 0)
        assertTrue(AppUpdateManager.compareVersions("1.0.2.4", "1.0.2.5") < 0)
        assertEquals(0, AppUpdateManager.compareVersions("1.0.2.5", "1.0.2.5"))
        assertTrue(AppUpdateManager.compareVersions("1.1.0", "1.0.9.9") > 0)

        assertTrue(AppUpdateManager.isValidHttpsUrl("https://apex-blitz.samuelbayeka59.workers.dev/download/app.apk"))
        assertFalse(AppUpdateManager.isValidHttpsUrl("http://example.com/app.apk"))
        assertFalse(AppUpdateManager.isValidHttpsUrl("javascript:alert(1)"))
        assertFalse(AppUpdateManager.isValidHttpsUrl(""))
    }

    @Test
    fun interstitialShowsEveryThreeCompletedRaces() {
        assertFalse(AdMobManager.shouldShowInterstitialAfterRace(0))
        assertFalse(AdMobManager.shouldShowInterstitialAfterRace(1))
        assertFalse(AdMobManager.shouldShowInterstitialAfterRace(2))
        assertTrue(AdMobManager.shouldShowInterstitialAfterRace(3))
        assertFalse(AdMobManager.shouldShowInterstitialAfterRace(4))
        assertTrue(AdMobManager.shouldShowInterstitialAfterRace(6))
    }

    @Test
    fun noPowerEventsUseTopThreeStarRuleWithoutMustFinishFirst() {
        val noPowerEvents = GameCatalog.careerEvents.filter { it.noPowerUps }
        assertTrue("There should still be Sprint Pur / no-power events", noPowerEvents.isNotEmpty())
        assertTrue(
            "No career event should retain mustFinishFirst = true",
            GameCatalog.careerEvents.none { it.mustFinishFirst }
        )
        val ev = noPowerEvents.first { it.mode == CareerMode.SPRINT_PUR }
        val car = GameCatalog.cars.first()
        val cfg = RaceConfig(
            trackId = TrackId.NEON_BAY,
            laps = 1,
            carSpec = car,
            ownedCar = OwnedCar(carModelId = car.id),
            eventDef = ev
        )
        fun outcomeFor(pos: Int) = RaceOutcome(
            position = pos,
            totalRacers = 8,
            raceTimeMs = 60_000L,
            fansEarned = 200,
            creditsEarned = 500,
            xpEarned = 150,
            takedowns = 0,
            driftScore = 0,
            config = cfg
        )
        assertEquals(1L, ev.evaluateStars(outcomeFor(1)))
        assertEquals(2L, ev.evaluateStars(outcomeFor(2)))
        assertEquals(3L, ev.evaluateStars(outcomeFor(3)))
        assertEquals(0L, ev.evaluateStars(outcomeFor(4)))
    }
}
