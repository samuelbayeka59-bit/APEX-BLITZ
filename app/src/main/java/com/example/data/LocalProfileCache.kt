package com.example.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Synchronous local JSON snapshot cache for player progression so Career, Garage,
 * credits, owned cars, and power-ups never flash as reset while Firestore connects
 * (including immediately after an app update).
 */
class LocalProfileCache(private val prefs: SharedPreferences?) {

    constructor(context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun saveProfile(userId: String, profile: PlayerProfile) {
        val p = prefs ?: return
        val json = serializeProfile(profile)
        p.edit().putString("profile_$userId", json).apply()
    }

    fun loadProfile(userId: String): PlayerProfile? {
        val raw = prefs?.getString("profile_$userId", null) ?: return null
        return deserializeProfile(userId, raw)
    }

    fun saveOwnedCars(userId: String, cars: List<OwnedCar>) {
        val p = prefs ?: return
        if (cars.isEmpty()) return
        p.edit().putString("cars_$userId", serializeOwnedCars(cars)).apply()
    }

    fun loadOwnedCars(userId: String): List<OwnedCar>? {
        val raw = prefs?.getString("cars_$userId", null) ?: return null
        return deserializeOwnedCars(userId, raw).takeIf { it.isNotEmpty() }
    }

    fun saveCareerResults(userId: String, results: List<CareerResult>) {
        val p = prefs ?: return
        if (results.isEmpty()) return
        p.edit().putString("career_$userId", serializeCareerResults(results)).apply()
    }

    fun loadCareerResults(userId: String): List<CareerResult>? {
        val raw = prefs?.getString("career_$userId", null) ?: return null
        return deserializeCareerResults(userId, raw).takeIf { it.isNotEmpty() }
    }

    fun clearUser(userId: String) {
        prefs?.edit()
            ?.remove("profile_$userId")
            ?.remove("cars_$userId")
            ?.remove("career_$userId")
            ?.apply()
    }

    companion object {
        const val PREFS_NAME = "apex_blitz_profile_cache"

        fun serializeProfile(profile: PlayerProfile): String {
            val obj = JSONObject()
            obj.put("id", profile.id)
            obj.put("userId", profile.userId)
            obj.put("nexusId", profile.nexusId)
            obj.put("gamePlayerId", profile.gamePlayerId)
            obj.put("displayName", profile.displayName)
            obj.put("credits", profile.credits)
            obj.put("fans", profile.fans)
            obj.put("xp", profile.xp)
            obj.put("level", profile.level)
            obj.put("wins", profile.wins)
            obj.put("racesPlayed", profile.racesPlayed)
            obj.put("selectedCarId", profile.selectedCarId)
            val unlocked = JSONArray()
            profile.unlockedPowerUps.forEach { unlocked.put(it) }
            obj.put("unlockedPowerUps", unlocked)
            val levels = JSONObject()
            profile.powerUpLevels.forEach { (k, v) -> levels.put(k, v) }
            obj.put("powerUpLevels", levels)
            return obj.toString()
        }

        fun deserializeProfile(userId: String, raw: String): PlayerProfile? = runCatching {
            val obj = JSONObject(raw)
            val unlockedArr = obj.optJSONArray("unlockedPowerUps")
            val unlocked = buildList {
                if (unlockedArr != null) {
                    for (i in 0 until unlockedArr.length()) {
                        val s = unlockedArr.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }
            }.ifEmpty { PowerUpType.defaultUnlockedIds }
            val levelsObj = obj.optJSONObject("powerUpLevels")
            val levels = buildMap<String, Long> {
                if (levelsObj != null) {
                    val keys = levelsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, levelsObj.optLong(k, 1L).coerceIn(1L, 5L))
                    }
                }
            }
            PlayerProfile(
                id = obj.optString("id", userId),
                userId = obj.optString("userId", userId).ifBlank { userId },
                nexusId = obj.optString("nexusId", ""),
                gamePlayerId = obj.optString("gamePlayerId", ""),
                displayName = obj.optString("displayName", "Pilote").ifBlank { "Pilote" },
                credits = obj.optLong("credits", 250L).coerceAtLeast(0L),
                fans = obj.optLong("fans", 0L).coerceAtLeast(0L),
                xp = obj.optLong("xp", 0L).coerceAtLeast(0L),
                level = obj.optLong("level", 1L).coerceIn(1L, 100L),
                wins = obj.optLong("wins", 0L).coerceAtLeast(0L),
                racesPlayed = obj.optLong("racesPlayed", 0L).coerceAtLeast(0L),
                selectedCarId = obj.optString("selectedCarId", "apex_gtr").ifBlank { "apex_gtr" },
                unlockedPowerUps = unlocked,
                powerUpLevels = levels
            )
        }.getOrNull()

        fun serializeOwnedCars(cars: List<OwnedCar>): String {
            val arr = JSONArray()
            cars.forEach { car ->
                val obj = JSONObject()
                obj.put("id", car.id.ifBlank { car.carModelId })
                obj.put("userId", car.userId)
                obj.put("carModelId", car.carModelId)
                obj.put("paintHex", car.paintHex)
                obj.put("rimHex", car.rimHex)
                obj.put("underglowHex", car.underglowHex)
                obj.put("liveryIndex", car.liveryIndex)
                obj.put("engineLevel", car.engineLevel)
                obj.put("turboLevel", car.turboLevel)
                obj.put("armorLevel", car.armorLevel)
                obj.put("handlingLevel", car.handlingLevel)
                arr.put(obj)
            }
            return arr.toString()
        }

        fun deserializeOwnedCars(userId: String, raw: String): List<OwnedCar> = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val modelId = obj.optString("carModelId", "")
                    if (modelId.isBlank()) continue
                    add(
                        OwnedCar(
                            id = obj.optString("id", modelId),
                            userId = obj.optString("userId", userId).ifBlank { userId },
                            carModelId = modelId,
                            paintHex = obj.optString("paintHex", "#00E5FF"),
                            rimHex = obj.optString("rimHex", "#E5EEFF"),
                            underglowHex = obj.optString("underglowHex", "#FF1E8A"),
                            liveryIndex = obj.optLong("liveryIndex", 0L).coerceIn(0L, 49L),
                            engineLevel = obj.optLong("engineLevel", 1L).coerceIn(1L, 5L),
                            turboLevel = obj.optLong("turboLevel", 1L).coerceIn(1L, 5L),
                            armorLevel = obj.optLong("armorLevel", 1L).coerceIn(1L, 5L),
                            handlingLevel = obj.optLong("handlingLevel", 1L).coerceIn(1L, 5L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

        fun serializeCareerResults(results: List<CareerResult>): String {
            val arr = JSONArray()
            results.forEach { res ->
                val obj = JSONObject()
                obj.put("id", res.id.ifBlank { res.eventId })
                obj.put("userId", res.userId)
                obj.put("eventId", res.eventId)
                obj.put("bestPosition", res.bestPosition)
                obj.put("bestTimeMs", res.bestTimeMs)
                obj.put("stars", res.stars)
                arr.put(obj)
            }
            return arr.toString()
        }

        fun deserializeCareerResults(userId: String, raw: String): List<CareerResult> = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val evId = obj.optString("eventId", "")
                    if (evId.isBlank()) continue
                    add(
                        CareerResult(
                            id = obj.optString("id", evId),
                            userId = obj.optString("userId", userId).ifBlank { userId },
                            eventId = evId,
                            bestPosition = obj.optLong("bestPosition", 6L).coerceIn(1L, 30L),
                            bestTimeMs = obj.optLong("bestTimeMs", 0L).coerceAtLeast(0L),
                            stars = obj.optLong("stars", 0L).coerceIn(0L, 3L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
