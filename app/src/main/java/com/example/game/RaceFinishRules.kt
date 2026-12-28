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
     * In online races, racers positioned at or ahead of the player (plus the player)
     * appear immediately; racers behind arrive progressively based on their gap
     * scaled cleanly across a ~1–12 second window so the board feels alive.
     */
    fun visibleStandings(
        allStandings: List<RaceStandingEntry>,
        isOnlineRace: Boolean,
        finishElapsedSec: Float
    ): List<RaceStandingEntry> {
        if (!isOnlineRace || allStandings.isEmpty()) return allStandings
        val playerRow = allStandings.firstOrNull { it.isPlayer }
        val playerPos = playerRow?.position ?: 1
        val playerTimeMs = playerRow?.timeMs ?: 0L
        return allStandings.filterIndexed { idx, row ->
            if (row.isPlayer || row.position <= playerPos) {
                true
            } else {
                val rawDelaySec = if (row.timeMs > playerTimeMs && playerTimeMs > 0L) {
                    ((row.timeMs - playerTimeMs) / 1000f).coerceIn(0.6f, 12.5f)
                } else {
                    (row.position - playerPos) * 1.15f + (idx % 2) * 0.35f
                }
                val revealDelaySec = rawDelaySec.coerceIn(0.55f, 12.5f)
                finishElapsedSec >= revealDelaySec
            }
        }
    }
}
