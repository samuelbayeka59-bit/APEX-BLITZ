package com.example.game

import com.example.data.RaceStandingEntry

/**
 * Pure rules governing online finish screen presentation so racers arrive
 * progressively (never appearing instantaneously at once) and the Continue
 * button stays grey for 5 seconds before unlocking.
 */
object RaceFinishRules {
    const val ONLINE_CONTINUE_LOCK_SEC = 5

    /**
     * Returns how many seconds remain before the Continue button unlocks.
     */
    fun continueSecondsRemaining(isOnlineRace: Boolean, finishElapsedSec: Float): Int {
        if (!isOnlineRace) return 0
        val rem = ONLINE_CONTINUE_LOCK_SEC - finishElapsedSec.toInt()
        return rem.coerceAtLeast(0)
    }

    /**
     * Returns true when the Continue button is allowed to be tapped.
     */
    fun isContinueEnabled(isOnlineRace: Boolean, finishElapsedSec: Float): Boolean =
        continueSecondsRemaining(isOnlineRace, finishElapsedSec) == 0

    /**
     * Computes the currently visible standings rows for the finish screen.
     * In offline races every row is visible immediately.
     * In online races, racers appear strictly as they actually cross the finish line
     * (row.finished == true or row.isPlayer) — zero fake auto-fill timers.
     */
    fun visibleStandings(
        allStandings: List<RaceStandingEntry>,
        isOnlineRace: Boolean,
        @Suppress("UNUSED_PARAMETER") finishElapsedSec: Float
    ): List<RaceStandingEntry> {
        if (!isOnlineRace || allStandings.isEmpty()) return allStandings
        return allStandings.filter { row -> row.isPlayer || row.finished }
    }
}
