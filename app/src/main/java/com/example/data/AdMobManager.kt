package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Official Google AdMob test ad unit IDs.
 * Replace with production IDs once AdMob approval and real unit creation are complete.
 */
object AdMobTestIds {
    const val APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val BANNER = "ca-app-pub-3940256099942544/6300978111"
    const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    const val REWARDED = "ca-app-pub-3940256099942544/5224354917"
    const val NATIVE = "ca-app-pub-3940256099942544/2247696110"
}

enum class TextureQualityTier(
    val id: String,
    val label: String,
    val subtitle: String,
    val requiresRewardedAd: Boolean
) {
    STANDARD(
        id = "standard",
        label = "Standard",
        subtitle = "Équilibré • 60 FPS fluide",
        requiresRewardedAd = false
    ),
    HD(
        id = "hd",
        label = "HD Néon",
        subtitle = "Reflets nets & ombres fines",
        requiresRewardedAd = true
    ),
    ULTRA(
        id = "ultra",
        label = "Ultra 4K Néon",
        subtitle = "Rendu 4K ultra-net • Reflets & éclairage max",
        requiresRewardedAd = true
    )
}

enum class ActiveAdType {
    NONE,
    INTERSTITIAL_5S,
    REWARDED_DOUBLE_RACE,
    REWARDED_TEXTURE_UNLOCK
}

data class AdUiState(
    val activeAd: ActiveAdType = ActiveAdType.NONE,
    val adPurposeLabel: String = "",
    val completedRacesCount: Int = 0,
    val pendingInterstitial: Boolean = false,
    val selectedTextureTier: TextureQualityTier = TextureQualityTier.STANDARD,
    val unlockedTextureTiers: Set<String> = setOf(TextureQualityTier.STANDARD.id)
)

/**
 * Manages AdMob integration structure (test unit IDs), 3-race interstitial cadence,
 * rewarded double-earnings flow, and rewarded graphics/texture unlocks.
 */
class AdMobManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var pendingRewardCallback: (() -> Unit)? = null
    private var pendingInterstitialComplete: (() -> Unit)? = null

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AdUiState> = _state.asStateFlow()

    private fun loadInitialState(): AdUiState {
        val races = prefs.getInt(KEY_COMPLETED_RACES, 0)
        val unlocked = (prefs.getStringSet(KEY_UNLOCKED_TIERS, null) ?: emptySet()) + TextureQualityTier.STANDARD.id
        val selectedId = prefs.getString(KEY_SELECTED_TIER, TextureQualityTier.STANDARD.id)
        val selected = TextureQualityTier.entries.firstOrNull {
            it.id == selectedId && unlocked.contains(it.id)
        } ?: TextureQualityTier.STANDARD
        return AdUiState(
            completedRacesCount = races,
            selectedTextureTier = selected,
            unlockedTextureTiers = unlocked
        )
    }

    fun recordCompletedRace(): Boolean {
        val nextCount = _state.value.completedRacesCount + 1
        prefs.edit().putInt(KEY_COMPLETED_RACES, nextCount).apply()
        val shouldShowInterstitial = shouldShowInterstitialAfterRace(nextCount)
        _state.value = _state.value.copy(
            completedRacesCount = nextCount,
            pendingInterstitial = shouldShowInterstitial
        )
        return shouldShowInterstitial
    }

    fun showPendingInterstitialIfReady(onDone: () -> Unit): Boolean {
        if (!_state.value.pendingInterstitial) {
            onDone()
            return false
        }
        pendingInterstitialComplete = onDone
        _state.value = _state.value.copy(
            pendingInterstitial = false,
            activeAd = ActiveAdType.INTERSTITIAL_5S,
            adPurposeLabel = "Annonce • Repartez dans un instant"
        )
        return true
    }

    fun launchRewardedDoubleRewards(onRewardEarned: () -> Unit) {
        pendingRewardCallback = onRewardEarned
        _state.value = _state.value.copy(
            activeAd = ActiveAdType.REWARDED_DOUBLE_RACE,
            adPurposeLabel = "Récompenses ×2"
        )
    }

    fun launchRewardedTextureUnlock(tier: TextureQualityTier, onUnlocked: () -> Unit = {}) {
        pendingRewardCallback = {
            unlockAndSelectTier(tier)
            onUnlocked()
        }
        _state.value = _state.value.copy(
            activeAd = ActiveAdType.REWARDED_TEXTURE_UNLOCK,
            adPurposeLabel = "Débloquer ${tier.label}"
        )
    }

    fun selectTextureTier(tier: TextureQualityTier): Boolean {
        if (!_state.value.unlockedTextureTiers.contains(tier.id)) return false
        prefs.edit().putString(KEY_SELECTED_TIER, tier.id).apply()
        _state.value = _state.value.copy(selectedTextureTier = tier)
        return true
    }

    private fun unlockAndSelectTier(tier: TextureQualityTier) {
        val updated = _state.value.unlockedTextureTiers + tier.id
        prefs.edit()
            .putStringSet(KEY_UNLOCKED_TIERS, updated)
            .putString(KEY_SELECTED_TIER, tier.id)
            .apply()
        _state.value = _state.value.copy(
            unlockedTextureTiers = updated,
            selectedTextureTier = tier
        )
    }

    fun completeActiveAd() {
        val active = _state.value.activeAd
        _state.value = _state.value.copy(activeAd = ActiveAdType.NONE, adPurposeLabel = "")
        when (active) {
            ActiveAdType.REWARDED_DOUBLE_RACE,
            ActiveAdType.REWARDED_TEXTURE_UNLOCK -> {
                val cb = pendingRewardCallback
                pendingRewardCallback = null
                cb?.invoke()
            }
            ActiveAdType.INTERSTITIAL_5S -> {
                val cb = pendingInterstitialComplete
                pendingInterstitialComplete = null
                cb?.invoke()
            }
            ActiveAdType.NONE -> Unit
        }
    }

    fun cancelActiveAd() {
        val active = _state.value.activeAd
        pendingRewardCallback = null
        _state.value = _state.value.copy(activeAd = ActiveAdType.NONE, adPurposeLabel = "")
        if (active == ActiveAdType.INTERSTITIAL_5S) {
            val cb = pendingInterstitialComplete
            pendingInterstitialComplete = null
            cb?.invoke()
        }
    }

    companion object {
        private const val PREFS_NAME = "apex_blitz_ads_prefs"
        private const val KEY_COMPLETED_RACES = "completed_races_count"
        private const val KEY_UNLOCKED_TIERS = "unlocked_texture_tiers"
        private const val KEY_SELECTED_TIER = "selected_texture_tier"
        const val INTERSTITIAL_EVERY_N_RACES = 3

        fun shouldShowInterstitialAfterRace(completedRacesCount: Int): Boolean {
            return completedRacesCount > 0 && completedRacesCount % INTERSTITIAL_EVERY_N_RACES == 0
        }
    }
}
