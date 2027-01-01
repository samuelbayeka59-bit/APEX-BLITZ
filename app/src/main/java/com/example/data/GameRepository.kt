package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

sealed interface NexusAuthCheckResult {
    data class Success(val account: NexusAccount) : NexusAuthCheckResult
    data object AlreadyExistsInFamily : NexusAuthCheckResult
    data object AccountNotFound : NexusAuthCheckResult
    data class Error(val message: String) : NexusAuthCheckResult
}

class GameRepository(
    private val db: FirebaseFirestore,
    private val nexusDb: FirebaseFirestore? = null,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val bgSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        nexusDb = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.nexus_firestore_database_id)
        )
    )

    private val gameSlug = "apex_blitz"

    private fun gameDoc(): DocumentReference = db.collection("games").document(gameSlug)
    private fun nexusRef(uid: String): DocumentReference = db.collection("nexusAccounts").document(uid)
    private fun sharedUsersRef(uid: String): DocumentReference? = nexusDb?.collection("users")?.document(uid)
    private fun playersCol() = gameDoc().collection("players")
    private fun roomsCol() = gameDoc().collection("onlineRooms")
    private fun leaderboardCol() = gameDoc().collection("leaderboard")
    private fun friendCodesCol() = gameDoc().collection("friendCodes")
    private fun invitesCol() = gameDoc().collection("friendInvites")
    private fun announcementsCol() = gameDoc().collection("announcements")
    private fun adSlotsCol() = gameDoc().collection("ad_slots")
    private fun friendsCol(userId: String) = playersCol().document(userId).collection("friends")

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Connectez-vous avec votre Compte Nexus.")

    private fun sanitizeName(raw: String?): String {
        val cleaned = raw?.trim().orEmpty().replace(Regex("[\\r\\n]"), " ")
        return if (cleaned.isBlank()) "Pilote Nexus" else cleaned.take(32)
    }

    private fun generateTaggedId(prefix: String, seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("$prefix:$seed".toByteArray())
        val hex = digest.take(4).joinToString("") { "%02X".format(it) }
        return "$prefix-$hex"
    }

    private fun readStringField(snap: DocumentSnapshot, vararg keys: String): String? {
        for (key in keys) {
            val value = snap.getString(key)?.trim()
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    private suspend fun fetchSharedNexusDoc(uid: String): DocumentSnapshot? {
        val ref = sharedUsersRef(uid) ?: return null
        return try {
            withTimeoutOrNull(2_500L) {
                val snap = ref.get().await()
                if (snap.exists()) snap else null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("NexusSync", "Lecture de users/$uid sur la base partagée impossible : ${e.message}")
            null
        }
    }

    private suspend fun tryLinkSharedNexusGame(
        uid: String,
        nexusId: String,
        gamePlayerId: String,
        displayName: String,
        email: String,
        createUserDocIfMissing: Boolean
    ) {
        val userDocRef = sharedUsersRef(uid) ?: return
        if (createUserDocIfMissing) {
            try {
                val existing = userDocRef.get().await()
                if (!existing.exists()) {
                    userDocRef.set(
                        mapOf(
                            "uid" to uid,
                            "userId" to uid,
                            "nexusId" to nexusId,
                            "displayName" to displayName,
                            "pseudo" to displayName,
                            "email" to email,
                            "createdFromGame" to gameSlug,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("NexusSync", "Création miroir dans users/$uid ignorée (règles strictes Atelier) : ${e.message}")
            }
        }
        // Register Apex Blitz strictly inside its own sub-document users/{uid}/games/apex_blitz
        try {
            val gameLinkRef = userDocRef.collection("games").document(gameSlug)
            gameLinkRef.set(
                mapOf(
                    "gameId" to gameSlug,
                    "gameName" to "Apex Blitz",
                    "gamePlayerId" to gamePlayerId,
                    "nexusId" to nexusId,
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("NexusSync", "Lien users/$uid/games/$gameSlug ignoré : ${e.message}")
        }
    }

    // --- REAL-TIME CROSS-GAME PRESENCE ---

    suspend fun updateUserPresence(userId: String, online: Boolean) {
        val ref = sharedUsersRef(userId) ?: return
        try {
            ref.set(
                mapOf(
                    "isOnline" to online,
                    "lastSeenMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("Presence", "Mise à jour présence ignorée : ${e.message}")
        }
    }

    suspend fun fetchFriendsPresence(friendUids: List<String>): Map<String, Boolean> {
        val out = HashMap<String, Boolean>(friendUids.size)
        val now = System.currentTimeMillis()
        for (fUid in friendUids) {
            val ref = sharedUsersRef(fUid)
            if (ref == null) {
                out[fUid] = false
                continue
            }
            out[fUid] = try {
                val snap = ref.get().await()
                if (!snap.exists()) false
                else {
                    val flag = snap.getBoolean("isOnline") ?: true
                    val lastMs = snap.getLong("lastSeenMs")
                        ?: snap.getTimestamp("updatedAt")?.toDate()?.time
                        ?: 0L
                    flag && (now - lastMs) < 90_000L
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }
        return out
    }

    // --- UNIVERSAL NEXUS ACCOUNT REGISTRY ---

    suspend fun getNexusAccount(userId: String): Result<NexusAccount?> {
        val path = "nexusAccounts/$userId"
        return try {
            val snap = nexusRef(userId).get().await()
            val account = if (!snap.exists()) null
            else snap.toObject(NexusAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeNexusAccount(userId: String): Flow<NexusAccount?> = flow {
        val path = "nexusAccounts/$userId"
        emitAll(
            nexusRef(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(NexusAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun registerNexusAccount(
        userId: String,
        requestedDisplayName: String?,
        email: String?
    ): NexusAuthCheckResult {
        val path = "nexusAccounts/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Session Compte Nexus modifiée." }

            // Check BOTH Apex Blitz local mirror and shared Nexus DB (2.5s max) IN PARALLEL so creation never hangs!
            val ref = nexusRef(uid)
            val (localSnap, sharedExisting) = coroutineScope {
                val localDef = async { withTimeoutOrNull(8_000L) { ref.get().await() } }
                val sharedDef = async { fetchSharedNexusDoc(uid) }
                val local = localDef.await()
                if (local == null) {
                    sharedDef.cancel()
                    return@coroutineScope null to null
                }
                if (local.exists()) {
                    sharedDef.cancel()
                    local to null
                } else {
                    local to sharedDef.await()
                }
            }
            if (localSnap == null) {
                return NexusAuthCheckResult.Error("Connexion à Firebase trop lente. Vérifiez internet et réessayez.")
            }
            if (sharedExisting != null || localSnap.exists()) {
                return NexusAuthCheckResult.AlreadyExistsInFamily
            }

            val safeName = sanitizeName(requestedDisplayName)
            val safeEmail = email?.trim()?.lowercase(Locale.ROOT).orEmpty().ifBlank { "$uid@nexus.local" }.take(120)
            val nexusId = generateTaggedId("NX", uid)
            val gamePlayerId = generateTaggedId("AB", uid)
            val payload = mapOf(
                "userId" to uid,
                "nexusId" to nexusId,
                "displayName" to safeName,
                "email" to safeEmail,
                "createdFromGame" to gameSlug,
                "linkedGames" to listOf(gameSlug),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            val created = NexusAccount(
                id = uid,
                userId = uid,
                nexusId = nexusId,
                displayName = safeName,
                email = safeEmail,
                createdFromGame = gameSlug,
                linkedGames = listOf(gameSlug)
            )
            ensurePlayerInitialized(uid, created).getOrThrow()

            // Best-effort sync to shared Atelier des Merveilles database (users/{uid} + users/{uid}/games/apex_blitz)
            tryLinkSharedNexusGame(
                uid = uid,
                nexusId = nexusId,
                gamePlayerId = gamePlayerId,
                displayName = safeName,
                email = safeEmail,
                createUserDocIfMissing = true
            )

            NexusAuthCheckResult.Success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            NexusAuthCheckResult.Error(e.localizedMessage ?: "Création du Compte Nexus impossible.")
        }
    }

    suspend fun verifyAndLinkExistingNexusAccount(userId: String): NexusAuthCheckResult {
        val path = "nexusAccounts/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Session Compte Nexus modifiée." }

            // Check Apex Blitz DB FIRST (fast ~200ms); only wait for shared Atelier DB (max 2.5s) if not yet in Apex Blitz!
            val ref = nexusRef(uid)
            val (localSnap, sharedDoc) = coroutineScope {
                val sharedDeferred = async { fetchSharedNexusDoc(uid) }
                val localDeferred = async { withTimeoutOrNull(8_000L) { ref.get().await() } }
                val local = localDeferred.await()
                if (local == null) {
                    sharedDeferred.cancel()
                    return@coroutineScope null to null
                }
                if (local.exists()) {
                    // Instant return for existing Apex Blitz members — never block on shared DB!
                    sharedDeferred.cancel()
                    local to null
                } else {
                    local to sharedDeferred.await()
                }
            }

            if (localSnap == null) {
                return NexusAuthCheckResult.Error("Connexion à Firebase trop lente. Vérifiez votre réseau et réessayez.")
            }
            if (sharedDoc == null && !localSnap.exists()) {
                return NexusAuthCheckResult.AccountNotFound
            }

            val localAccount = if (localSnap.exists()) {
                localSnap.toObject(NexusAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            val resolvedName = sanitizeName(
                localAccount?.displayName
                    ?: sharedDoc?.let { readStringField(it, "displayName", "pseudo", "username", "architectName", "name") }
                    ?: auth.currentUser?.displayName
            )
            val resolvedEmail = (
                localAccount?.email?.takeIf { it.isNotBlank() }
                    ?: sharedDoc?.let { readStringField(it, "email") }
                    ?: auth.currentUser?.email
                    ?: "$uid@nexus.local"
                ).trim().lowercase(Locale.ROOT).take(120)
            val rawSharedNexusId = sharedDoc?.let { readStringField(it, "nexusId", "idNexus") }
                ?.takeIf { Regex("^NX-[A-Za-z0-9]+$").matches(it) }
            val resolvedNexusId = localAccount?.nexusId?.takeIf { Regex("^NX-[A-Za-z0-9]+$").matches(it) }
                ?: rawSharedNexusId
                ?: generateTaggedId("NX", uid)
            val gamePlayerId = generateTaggedId("AB", uid)

            val createdFrom = if (localAccount != null) {
                localAccount.createdFromGame
            } else {
                "atelier_des_merveilles"
            }

            val baseGames = (localAccount?.linkedGames ?: listOf("atelier_des_merveilles")).toMutableList()
            if (gameSlug !in baseGames) baseGames.add(gameSlug)
            val updatedGames = baseGames.distinct().take(20)

            val linkedAccount = NexusAccount(
                id = uid,
                userId = uid,
                nexusId = resolvedNexusId,
                displayName = resolvedName,
                email = resolvedEmail,
                createdFromGame = createdFrom,
                linkedGames = updatedGames
            )

            // Sync mirror & shared DB in the background so returning players enter the game immediately!
            if (!localSnap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "nexusId" to resolvedNexusId,
                        "displayName" to resolvedName,
                        "email" to resolvedEmail,
                        "createdFromGame" to createdFrom,
                        "linkedGames" to updatedGames,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            } else if (updatedGames.size != localAccount?.linkedGames?.size) {
                bgSyncScope.launch {
                    runCatching {
                        ref.set(
                            mapOf("linkedGames" to updatedGames, "updatedAt" to FieldValue.serverTimestamp()),
                            SetOptions.merge()
                        ).await()
                    }
                }
            }

            bgSyncScope.launch {
                runCatching { ensurePlayerInitialized(uid, linkedAccount) }
                runCatching {
                    tryLinkSharedNexusGame(
                        uid = uid,
                        nexusId = resolvedNexusId,
                        gamePlayerId = gamePlayerId,
                        displayName = resolvedName,
                        email = resolvedEmail,
                        createUserDocIfMissing = false
                    )
                }
            }

            NexusAuthCheckResult.Success(linkedAccount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            NexusAuthCheckResult.Error(e.localizedMessage ?: "Vérification du Compte Nexus impossible.")
        }
    }

    // --- ISOLATED APEX BLITZ PLAYER PROFILE ---

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val path = "games/$gameSlug/players/$userId"
        emitAll(
            playersCol().document(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun ensurePlayerInitialized(userId: String, nexusAccount: NexusAccount? = null): Result<Unit> {
        val path = "games/$gameSlug/players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Session utilisateur modifiée." }
            val resolvedNexus = nexusAccount
                ?: nexusRef(uid).get().await().toObject(NexusAccount::class.java)
            val safeName = sanitizeName(resolvedNexus?.displayName ?: auth.currentUser?.displayName)
            val nexusId = resolvedNexus?.nexusId?.takeIf { it.startsWith("NX-") } ?: generateTaggedId("NX", uid)
            val gamePlayerId = generateTaggedId("AB", uid)

            val profileRef = playersCol().document(uid)
            val snap = profileRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "nexusId" to nexusId,
                    "gamePlayerId" to gamePlayerId,
                    "displayName" to safeName,
                    "credits" to 250L,
                    "fans" to 0L,
                    "xp" to 0L,
                    "level" to 1L,
                    "wins" to 0L,
                    "racesPlayed" to 0L,
                    "selectedCarId" to "apex_gtr",
                    "unlockedPowerUps" to PowerUpType.defaultUnlockedIds,
                    "powerUpLevels" to emptyMap<String, Long>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profileRef.set(payload).await()
            }
            val starterCarRef = profileRef.collection("cars").document("apex_gtr")
            val starterSnap = starterCarRef.get().await()
            if (!starterSnap.exists()) {
                val starter = GameCatalog.carById("apex_gtr")
                val carPayload = mapOf(
                    "userId" to uid,
                    "carModelId" to starter.id,
                    "paintHex" to starter.defaultPaint,
                    "rimHex" to starter.defaultRim,
                    "underglowHex" to starter.defaultUnderglow,
                    "liveryIndex" to 0L,
                    "engineLevel" to 1L,
                    "turboLevel" to 1L,
                    "armorLevel" to 1L,
                    "handlingLevel" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                starterCarRef.set(carPayload).await()
            }
            val lbRef = leaderboardCol().document(uid)
            val lbSnap = lbRef.get().await()
            if (!lbSnap.exists()) {
                lbRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "fans" to 0L,
                        "wins" to 0L,
                        "level" to 1L,
                        "carName" to GameCatalog.carById("apex_gtr").name,
                        "visibility" to "public",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(userId: String, newName: String): Result<Unit> {
        val safeName = sanitizeName(newName)
        val targetLower = safeName.lowercase(Locale.ROOT)
        val path = "games/$gameSlug/players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)

            val playerRef = playersCol().document(uid)
            val nexusDocRef = nexusRef(uid)
            val lbRef = leaderboardCol().document(uid)

            // Fast targeted uniqueness check (no full collection scan blocking the UI!)
            val lbMatch = try {
                leaderboardCol().whereEqualTo("displayName", safeName).limit(2).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (lbMatch?.documents?.any { it.id != uid } == true) {
                return Result.failure(IllegalStateException("Ce pseudo est déjà pris, réessayez."))
            }

            // Ensure docs exist before merge so firestore.rules create checks never reject missing createdAt
            val batch = db.batch()
            val playerSnap = playerRef.get().await()
            val nexusSnap = nexusDocRef.get().await()
            val lbSnap = lbRef.get().await()
            val updates = mapOf(
                "displayName" to safeName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (playerSnap.exists()) {
                batch.update(playerRef, updates)
            }
            if (nexusSnap.exists()) {
                batch.update(nexusDocRef, updates)
            }
            if (lbSnap.exists()) {
                batch.update(lbRef, updates + ("visibility" to "public"))
            }
            batch.commit().await()

            // Sync friend codes & cross-game shared Nexus database asynchronously in the background
            bgSyncScope.launch {
                try {
                    val myCodes = friendCodesCol().whereEqualTo("ownerUid", uid).get().await()
                    if (!myCodes.isEmpty) {
                        val codeBatch = db.batch()
                        for (doc in myCodes.documents) {
                            codeBatch.update(
                                doc.reference,
                                mapOf("ownerName" to safeName, "updatedAt" to FieldValue.serverTimestamp())
                            )
                        }
                        codeBatch.commit().await()
                    }
                } catch (e: Exception) {
                    android.util.Log.w("NexusSync", "Sync ownerName friendCodes ignorée : ${e.message}")
                }
                sharedUsersRef(uid)?.let { sharedRef ->
                    try {
                        sharedRef.set(
                            mapOf(
                                "displayName" to safeName,
                                "pseudo" to safeName,
                                "username" to safeName,
                                "name" to safeName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        ).await()
                    } catch (e: Exception) {
                        android.util.Log.w("NexusSync", "Sync pseudo sur la base partagée ignorée : ${e.message}")
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- GARAGE CARS ---

    fun observeOwnedCars(userId: String): Flow<List<OwnedCar>> = flow {
        val path = "games/$gameSlug/players/$userId/cars"
        emitAll(
            playersCol().document(userId).collection("cars")
                .snapshots()
                .map { snap -> snap.toObjects(OwnedCar::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun buyCar(userId: String, spec: CarSpec, @Suppress("UNUSED_PARAMETER") currentCredits: Long = 0L): Result<Long> {
        val path = "games/$gameSlug/players/$userId/cars/${spec.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val playerRef = playersCol().document(uid)
            val carRef = playerRef.collection("cars").document(spec.id)
            val lbRef = leaderboardCol().document(uid)

            val newBalance = db.runTransaction { tx ->
                val pSnap = tx.get(playerRef)
                check(pSnap.exists()) { "Profil joueur introuvable." }
                val serverCredits = (pSnap.getLong("credits") ?: 0L).coerceAtLeast(0L)
                val existingCar = tx.get(carRef)
                if (existingCar.exists()) {
                    tx.update(
                        playerRef,
                        mapOf("selectedCarId" to spec.id, "updatedAt" to FieldValue.serverTimestamp())
                    )
                    return@runTransaction serverCredits
                }
                val cost = spec.unlockCost.toLong()
                require(serverCredits >= cost) { "Crédits insuffisants." }
                val updated = (serverCredits - cost).coerceAtLeast(0L)
                tx.set(
                    carRef,
                    mapOf(
                        "userId" to uid,
                        "carModelId" to spec.id,
                        "paintHex" to spec.defaultPaint,
                        "rimHex" to spec.defaultRim,
                        "underglowHex" to spec.defaultUnderglow,
                        "liveryIndex" to 0L,
                        "engineLevel" to 1L,
                        "turboLevel" to 1L,
                        "armorLevel" to 1L,
                        "handlingLevel" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    playerRef,
                    mapOf(
                        "credits" to updated,
                        "selectedCarId" to spec.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val lbSnap = tx.get(lbRef)
                if (lbSnap.exists()) {
                    tx.update(
                        lbRef,
                        mapOf("carName" to spec.name, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                updated
            }.await()
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /** Authoritative transactional unlock for Legendary power-ups (15k–25k CR). */
    suspend fun unlockPowerUp(userId: String, type: PowerUpType): Result<Long> {
        val path = "games/$gameSlug/players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val playerRef = playersCol().document(uid)
            val updatedBalance = db.runTransaction { tx ->
                val snap = tx.get(playerRef)
                check(snap.exists()) { "Profil joueur introuvable." }
                val serverCredits = (snap.getLong("credits") ?: 0L).coerceAtLeast(0L)
                @Suppress("UNCHECKED_CAST")
                val rawUnlocked = (snap.get("unlockedPowerUps") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toMutableSet()
                    ?: PowerUpType.defaultUnlockedIds.toMutableSet()
                rawUnlocked.addAll(PowerUpType.defaultUnlockedIds)
                if (type.name in rawUnlocked) return@runTransaction serverCredits

                val cost = type.unlockCost.toLong()
                require(serverCredits >= cost) { "Crédits insuffisants." }
                rawUnlocked.add(type.name)
                @Suppress("UNCHECKED_CAST")
                val levels = ((snap.get("powerUpLevels") as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) ->
                        val ks = k as? String ?: return@mapNotNull null
                        val vl = (v as? Number)?.toLong() ?: 1L
                        ks to vl.coerceIn(1L, type.maxLevel.toLong())
                    }
                    ?.toMap() ?: emptyMap()).toMutableMap()
                levels.putIfAbsent(type.name, 1L)
                val newCredits = (serverCredits - cost).coerceAtLeast(0L)
                tx.update(
                    playerRef,
                    mapOf(
                        "credits" to newCredits,
                        "unlockedPowerUps" to rawUnlocked.take(15),
                        "powerUpLevels" to levels,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                newCredits
            }.await()
            Result.success(updatedBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Authoritative transactional upgrade (levels 1 → 5) for any unlocked power-up. */
    suspend fun upgradePowerUp(userId: String, type: PowerUpType): Result<Pair<Int, Long>> {
        val path = "games/$gameSlug/players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val playerRef = playersCol().document(uid)
            val res = db.runTransaction { tx ->
                val snap = tx.get(playerRef)
                check(snap.exists()) { "Profil joueur introuvable." }
                @Suppress("UNCHECKED_CAST")
                val unlocked = ((snap.get("unlockedPowerUps") as? List<*>)
                    ?.mapNotNull { it as? String }?.toSet() ?: emptySet()) + PowerUpType.defaultUnlockedIds
                require(type.tier == PowerUpTier.BASE || type.name in unlocked) {
                    "Pouvoir verrouillé."
                }
                @Suppress("UNCHECKED_CAST")
                val levels = ((snap.get("powerUpLevels") as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) ->
                        val ks = k as? String ?: return@mapNotNull null
                        val vl = (v as? Number)?.toLong() ?: 1L
                        ks to vl.coerceIn(1L, type.maxLevel.toLong())
                    }
                    ?.toMap() ?: emptyMap()).toMutableMap()
                val curLevel = (levels[type.name] ?: 1L).toInt().coerceIn(1, type.maxLevel)
                require(curLevel < type.maxLevel) { "Niveau maximum atteint." }
                val cost = type.upgradeCostFrom(curLevel).toLong()
                val serverCredits = (snap.getLong("credits") ?: 0L).coerceAtLeast(0L)
                require(serverCredits >= cost) { "Crédits insuffisants." }

                val newLevel = curLevel + 1
                val newCredits = (serverCredits - cost).coerceAtLeast(0L)
                levels[type.name] = newLevel.toLong()
                tx.update(
                    playerRef,
                    mapOf(
                        "credits" to newCredits,
                        "powerUpLevels" to levels,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                Pair(newLevel, newCredits)
            }.await()
            Result.success(res)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Streams dynamic billboard/TV/stadium ad slots from `/games/apex_blitz/ad_slots`. */
    fun observeAdSlots(@Suppress("UNUSED_PARAMETER") userId: String): Flow<Map<String, AdSlot>> = flow {
        val path = "games/$gameSlug/ad_slots"
        emitAll(
            adSlotsCol()
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        val obj = doc.toObject(AdSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: return@mapNotNull null
                        val key = obj.slotId.ifBlank { doc.id }
                        key to obj.copy(id = doc.id, slotId = key)
                    }.toMap()
                }
                .catch { error ->
                    android.util.Log.w("AdSlots", "Lecture ad_slots ignorée ($path): ${error.message}")
                    emit(emptyMap())
                }
        )
    }

    suspend fun selectCar(userId: String, spec: CarSpec): Result<Unit> {
        val path = "games/$gameSlug/players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val batch = db.batch()
            batch.update(
                playersCol().document(uid),
                mapOf("selectedCarId" to spec.id, "updatedAt" to FieldValue.serverTimestamp())
            )
            val lbRef = leaderboardCol().document(uid)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                batch.update(
                    lbRef,
                    mapOf("carName" to spec.name, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun customizeCar(
        userId: String,
        carModelId: String,
        paintHex: String,
        rimHex: String,
        underglowHex: String,
        liveryIndex: Int
    ): Result<Unit> {
        val path = "games/$gameSlug/players/$userId/cars/$carModelId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            playersCol().document(uid).collection("cars").document(carModelId).update(
                mapOf(
                    "paintHex" to paintHex,
                    "rimHex" to rimHex,
                    "underglowHex" to underglowHex,
                    "liveryIndex" to liveryIndex.coerceIn(0, 49).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeCarStat(
        userId: String,
        car: OwnedCar,
        statField: String,
        currentCredits: Long
    ): Result<Unit> {
        val path = "games/$gameSlug/players/$userId/cars/${car.carModelId}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(statField in listOf("engineLevel", "turboLevel", "armorLevel", "handlingLevel"))
            val currentLvl = when (statField) {
                "engineLevel" -> car.engineLevel.toInt()
                "turboLevel" -> car.turboLevel.toInt()
                "armorLevel" -> car.armorLevel.toInt()
                else -> car.handlingLevel.toInt()
            }
            require(currentLvl < 5) { "Niveau maximum atteint." }
            val cost = GameCatalog.upgradeCost(currentLvl)
            require(currentCredits >= cost) { "Crédits insuffisants." }

            val batch = db.batch()
            val playerRef = playersCol().document(uid)
            val carRef = playerRef.collection("cars").document(car.carModelId)
            batch.update(
                carRef,
                mapOf(statField to (currentLvl + 1).toLong(), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                playerRef,
                mapOf("credits" to (currentCredits - cost).coerceAtLeast(0L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CAREER RESULTS & RACE REWARDS ---

    fun observeCareerResults(userId: String): Flow<List<CareerResult>> = flow {
        val path = "games/$gameSlug/players/$userId/careerResults"
        emitAll(
            playersCol().document(userId).collection("careerResults")
                .snapshots()
                .map { snap -> snap.toObjects(CareerResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun recordRaceOutcome(
        userId: String,
        profile: PlayerProfile,
        outcome: RaceOutcome
    ): Result<Unit> {
        val path = "games/$gameSlug/players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeCreditsDelta = outcome.creditsEarned.coerceIn(0, 8000).toLong()
            val safeFansDelta = outcome.fansEarned.coerceIn(0, 5000).toLong()
            val safeXpDelta = outcome.xpEarned.coerceIn(0, 3000).toLong()
            val wonDelta = if (outcome.position == 1) 1L else 0L
            val claimId = "claim_${System.currentTimeMillis()}_${outcome.config.trackId.name.take(8)}"

            val playerRef = playersCol().document(uid)
            val lbRef = leaderboardCol().document(uid)
            val claimRef = playerRef.collection("raceClaims").document(claimId)
            val eventDef = outcome.config.eventDef
            val resRef = if (eventDef != null && !outcome.forfeitedOffline) {
                playerRef.collection("careerResults").document(eventDef.id)
            } else null

            db.runTransaction { tx ->
                val playerSnap = tx.get(playerRef)
                val lbSnap = tx.get(lbRef)
                val existingRes = if (resRef != null) tx.get(resRef) else null

                val serverCredits = (playerSnap.getLong("credits") ?: 0L).coerceAtLeast(0L)
                val serverFans = (playerSnap.getLong("fans") ?: 0L).coerceAtLeast(0L)
                val serverXp = (playerSnap.getLong("xp") ?: 0L).coerceAtLeast(0L)
                val serverWins = (playerSnap.getLong("wins") ?: 0L).coerceAtLeast(0L)
                val serverRaces = (playerSnap.getLong("racesPlayed") ?: 0L).coerceAtLeast(0L)
                val serverName = sanitizeName(playerSnap.getString("displayName") ?: profile.displayName)

                val newCredits = (serverCredits + safeCreditsDelta).coerceAtMost(100_000_000L)
                val newFans = (serverFans + safeFansDelta).coerceAtMost(100_000_000L)
                val newXp = (serverXp + safeXpDelta).coerceAtMost(100_000_000L)
                val newLevel = GameCatalog.levelFromXp(newXp)
                val newWins = serverWins + wonDelta
                val newRaces = serverRaces + 1L

                if (playerSnap.exists()) {
                    tx.update(
                        playerRef,
                        mapOf(
                            "credits" to newCredits,
                            "fans" to newFans,
                            "xp" to newXp,
                            "level" to newLevel,
                            "wins" to newWins,
                            "racesPlayed" to newRaces,
                            "lastRewardAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val nexusId = profile.nexusId.takeIf { Regex("^NX-[A-Za-z0-9]+$").matches(it) } ?: generateTaggedId("NX", uid)
                    val gamePlayerId = profile.gamePlayerId.takeIf { Regex("^AB-[A-Za-z0-9]+$").matches(it) } ?: generateTaggedId("AB", uid)
                    tx.set(
                        playerRef,
                        mapOf(
                            "userId" to uid,
                            "nexusId" to nexusId,
                            "gamePlayerId" to gamePlayerId,
                            "displayName" to serverName,
                            "credits" to newCredits,
                            "fans" to newFans,
                            "xp" to newXp,
                            "level" to newLevel,
                            "wins" to newWins,
                            "racesPlayed" to newRaces,
                            "selectedCarId" to profile.selectedCarId.ifBlank { "apex_gtr" },
                            "unlockedPowerUps" to PowerUpType.defaultUnlockedIds,
                            "powerUpLevels" to emptyMap<String, Long>(),
                            "lastRewardAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // Immutable anti-cheat reward claim receipt (strictly matches firestore.rules keys)
                tx.set(
                    claimRef,
                    mapOf(
                        "userId" to uid,
                        "claimId" to claimId,
                        "trackId" to outcome.config.trackId.name,
                        "position" to outcome.position.coerceIn(1, 30).toLong(),
                        "creditsAwarded" to safeCreditsDelta,
                        "fansAwarded" to safeFansDelta,
                        "xpAwarded" to safeXpDelta,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                if (lbSnap.exists()) {
                    tx.update(
                        lbRef,
                        mapOf(
                            "displayName" to serverName,
                            "fans" to newFans,
                            "wins" to newWins,
                            "level" to newLevel,
                            "carName" to outcome.config.carSpec.name,
                            "visibility" to "public",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        lbRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to serverName,
                            "fans" to newFans,
                            "wins" to newWins,
                            "level" to newLevel,
                            "carName" to outcome.config.carSpec.name,
                            "visibility" to "public",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (eventDef != null && resRef != null && existingRes != null) {
                    val starsEarned = eventDef.evaluateStars(outcome).coerceIn(0L, 3L)
                    if (starsEarned >= 1L) {
                        val safeTime = outcome.raceTimeMs.coerceIn(1000L, 3_600_000L)
                        val safePos = outcome.position.coerceIn(1, 30).toLong()
                        if (!existingRes.exists()) {
                            tx.set(
                                resRef,
                                mapOf(
                                    "userId" to uid,
                                    "eventId" to eventDef.id,
                                    "bestPosition" to safePos,
                                    "bestTimeMs" to safeTime,
                                    "stars" to starsEarned,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                        } else {
                            val prevPos = existingRes.getLong("bestPosition") ?: 30L
                            val prevTime = existingRes.getLong("bestTimeMs") ?: safeTime
                            val prevStars = existingRes.getLong("stars") ?: 1L
                            tx.set(
                                resRef,
                                mapOf(
                                    "userId" to uid,
                                    "eventId" to eventDef.id,
                                    "bestPosition" to minOf(prevPos, safePos),
                                    "bestTimeMs" to minOf(prevTime, safeTime),
                                    "stars" to maxOf(prevStars, starsEarned),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                        }
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Awards the ×2 bonus from a completed rewarded ad after a race, staying strictly within
     * Firestore anti-cheat per-transaction bounds (+<=8000 CR, +<=5000 fans, racesPlayed unchanged).
     */
    suspend fun awardAdDoubleBonus(
        userId: String,
        extraCredits: Int,
        extraFans: Int
    ): Result<Unit> {
        val path = "games/$gameSlug/players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeCreditsDelta = extraCredits.coerceIn(0, 8000).toLong()
            val safeFansDelta = extraFans.coerceIn(0, 5000).toLong()
            if (safeCreditsDelta == 0L && safeFansDelta == 0L) return Result.success(Unit)
            val playerRef = playersCol().document(uid)
            val lbRef = leaderboardCol().document(uid)
            db.runTransaction { tx ->
                val playerSnap = tx.get(playerRef)
                val lbSnap = tx.get(lbRef)
                if (!playerSnap.exists()) return@runTransaction
                val serverCredits = (playerSnap.getLong("credits") ?: 0L).coerceAtLeast(0L)
                val serverFans = (playerSnap.getLong("fans") ?: 0L).coerceAtLeast(0L)
                val newCredits = (serverCredits + safeCreditsDelta).coerceAtMost(100_000_000L)
                val newFans = (serverFans + safeFansDelta).coerceAtMost(100_000_000L)
                tx.update(
                    playerRef,
                    mapOf(
                        "credits" to newCredits,
                        "fans" to newFans,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (lbSnap.exists()) {
                    tx.update(
                        lbRef,
                        mapOf(
                            "fans" to newFans,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- ONLINE MULTIPLAYER ---

    fun observeWaitingRooms(userId: String): Flow<List<OnlineRoom>> = flow {
        val path = "games/$gameSlug/onlineRooms"
        emitAll(
            roomsCol()
                .whereEqualTo("status", "waiting")
                .snapshots()
                .map { snap ->
                    snap.toObjects(OnlineRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String, userId: String): Flow<OnlineRoom?> = flow {
        val path = "games/$gameSlug/onlineRooms/$roomId"
        emitAll(
            roomsCol().document(roomId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(OnlineRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeRoomRacers(roomId: String, userId: String): Flow<List<OnlineRacer>> = flow {
        val path = "games/$gameSlug/onlineRooms/$roomId/racers"
        emitAll(
            roomsCol().document(roomId).collection("racers")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OnlineRacer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createOnlineRoom(
        userId: String,
        hostName: String,
        roomName: String,
        trackId: TrackId?,
        laps: Int,
        maxPlayers: Int,
        car: OwnedCar
    ): Result<String> {
        val roomId = "room_" + UUID.randomUUID().toString().replace("-", "").take(12)
        val path = "games/$gameSlug/onlineRooms/$roomId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeRoomName = roomName.trim().ifBlank { "Salon Apex" }.take(40).let {
                if (it.length < 2) "Salon Apex" else it
            }
            val safeHost = sanitizeName(hostName)
            val batch = db.batch()
            val roomRef = roomsCol().document(roomId)
            val racerRef = roomRef.collection("racers").document(uid)

            batch.set(
                roomRef,
                mapOf(
                    "roomName" to safeRoomName,
                    "hostUid" to uid,
                    "hostName" to safeHost,
                    "trackId" to (trackId?.name ?: "PENDING"),
                    "laps" to laps.coerceIn(1, 5).toLong(),
                    "maxPlayers" to maxPlayers.coerceIn(2, 10).toLong(),
                    "status" to "waiting",
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(racerRef, initialRacerMap(uid, roomId, safeHost, car, listOf(uid)))
            batch.commit().await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinOnlineRoom(
        userId: String,
        displayName: String,
        room: OnlineRoom,
        car: OwnedCar
    ): Result<Unit> {
        val path = "games/$gameSlug/onlineRooms/${room.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val updatedMembers = if (uid in room.memberUids) room.memberUids else room.memberUids + uid
            val roomRef = roomsCol().document(room.id)
            if (uid !in room.memberUids) {
                roomRef.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val racerRef = roomRef.collection("racers").document(uid)
            val racerSnap = racerRef.get().await()
            if (!racerSnap.exists()) {
                racerRef.set(initialRacerMap(uid, room.id, sanitizeName(displayName), car, updatedMembers)).await()
            } else {
                racerRef.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "displayName" to sanitizeName(displayName),
                        "carModelId" to car.carModelId,
                        "paintHex" to car.paintHex,
                        "rimHex" to car.rimHex,
                        "underglowHex" to car.underglowHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveOnlineRoom(userId: String, room: OnlineRoom): Result<Unit> {
        val path = "games/$gameSlug/onlineRooms/${room.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val roomRef = roomsCol().document(room.id)
            if (room.hostUid == uid && room.status == "waiting") {
                try {
                    roomRef.collection("racers").document(uid).delete().await()
                } catch (_: Exception) {
                }
                roomRef.delete().await()
            } else if (room.status == "waiting" && uid in room.memberUids) {
                val nextMembers = room.memberUids.filterNot { it == uid }
                roomRef.update(
                    mapOf(
                        "memberUids" to nextMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                try {
                    roomRef.collection("racers").document(uid).delete().await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /** Writes quit sentinel (finished=true, finishTimeMs=0L, speedKmh=0.0) so live peers notify opponents. */
    suspend fun publishRacerQuit(userId: String, roomId: String): Result<Unit> {
        val path = "games/$gameSlug/onlineRooms/$roomId/racers/$userId"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Signed out"))
            if (uid != userId) return Result.success(Unit)
            roomsCol().document(roomId).collection("racers").document(uid).update(
                mapOf(
                    "finished" to true,
                    "finishTimeMs" to 0L,
                    "speedKmh" to 0.0,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startOnlineRoom(
        userId: String,
        roomId: String,
        assignedTrackId: TrackId? = null,
        roomName: String? = null
    ): Result<Unit> {
        val path = "games/$gameSlug/onlineRooms/$roomId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val updates = mutableMapOf<String, Any>(
                "status" to "racing",
                "startedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (assignedTrackId != null) {
                updates["trackId"] = assignedTrackId.name
            }
            if (!roomName.isNullOrBlank()) {
                updates["roomName"] = roomName.trim().take(40)
            }
            roomsCol().document(roomId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishRacerTelemetry(
        userId: String,
        roomId: String,
        memberUids: List<String>,
        displayName: String,
        car: OwnedCar,
        progress: Double,
        lap: Int,
        lateralOffset: Double,
        speedKmh: Double,
        heading: Double,
        shieldActive: Boolean,
        finished: Boolean,
        finishTimeMs: Long
    ): Result<Unit> {
        val path = "games/$gameSlug/onlineRooms/$roomId/racers/$userId"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Signed out"))
            if (uid != userId || memberUids.isEmpty()) return Result.success(Unit)
            roomsCol().document(roomId).collection("racers").document(uid).update(
                mapOf(
                    "displayName" to sanitizeName(displayName),
                    "carModelId" to car.carModelId,
                    "paintHex" to car.paintHex,
                    "rimHex" to car.rimHex,
                    "underglowHex" to car.underglowHex,
                    "progress" to progress.coerceIn(-10.0, 500.0),
                    "lap" to lap.coerceIn(1, 6).toLong(),
                    "lateralOffset" to lateralOffset.coerceIn(-3.0, 3.0),
                    "speedKmh" to speedKmh.coerceIn(0.0, 650.0),
                    "heading" to heading.coerceIn(-20.0, 20.0),
                    "shieldActive" to shieldActive,
                    "finished" to finished,
                    "finishTimeMs" to finishTimeMs.coerceIn(0L, 3_600_000L),
                    "memberUids" to memberUids.take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishOnlineRoom(userId: String, roomId: String, winnerName: String): Result<Unit> {
        val path = "games/$gameSlug/onlineRooms/$roomId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            roomsCol().document(roomId).update(
                mapOf(
                    "status" to "finished",
                    "winnerUid" to uid,
                    "winnerName" to sanitizeName(winnerName),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PUBLIC LEADERBOARD ---

    fun observeLeaderboard(userId: String): Flow<List<LeaderboardEntry>> = flow {
        val path = "games/$gameSlug/leaderboard"
        emitAll(
            leaderboardCol()
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    val realEntries = snap.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val merged = if (INCLUDE_LEADERBOARD_BOTS) {
                        val existingIds = realEntries.mapTo(HashSet()) { it.userId.ifBlank { it.id } }
                        realEntries + seededLeaderboardBots.filterNot { it.userId in existingIds }
                    } else {
                        realEntries
                    }
                    merged
                        .sortedByDescending { it.fans }
                        .take(30)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    companion object {
        /** Toggle to include competitive bot entries alongside real players in the global leaderboard. */
        const val INCLUDE_LEADERBOARD_BOTS = false

        private val seededLeaderboardBots: List<LeaderboardEntry> = listOf(
            LeaderboardEntry(id = "bot_lb_01", userId = "bot_lb_01", displayName = "Kaito_Drift", fans = 48650L, wins = 112L, level = 38L, carName = "SOLARIS X-900"),
            LeaderboardEntry(id = "bot_lb_02", userId = "bot_lb_02", displayName = "NoraBlitz", fans = 45210L, wins = 98L, level = 35L, carName = "VORTEX F-1"),
            LeaderboardEntry(id = "bot_lb_03", userId = "bot_lb_03", displayName = "Matteo_RS", fans = 41980L, wins = 89L, level = 33L, carName = "ECLIPSE GT-S"),
            LeaderboardEntry(id = "bot_lb_04", userId = "bot_lb_04", displayName = "ZaraVelocity", fans = 39420L, wins = 84L, level = 31L, carName = "VALKYRIE PRO"),
            LeaderboardEntry(id = "bot_lb_05", userId = "bot_lb_05", displayName = "Lucas_Turbo237", fans = 36800L, wins = 76L, level = 29L, carName = "TEMPEST R8"),
            LeaderboardEntry(id = "bot_lb_06", userId = "bot_lb_06", displayName = "Hana_Sakura", fans = 34150L, wins = 71L, level = 27L, carName = "SHOGUN GTR"),
            LeaderboardEntry(id = "bot_lb_07", userId = "bot_lb_07", displayName = "DiegoFury", fans = 31790L, wins = 65L, level = 26L, carName = "DIABLO V12"),
            LeaderboardEntry(id = "bot_lb_08", userId = "bot_lb_08", displayName = "AmiraNitro", fans = 29540L, wins = 61L, level = 24L, carName = "MIRAGE RS"),
            LeaderboardEntry(id = "bot_lb_09", userId = "bot_lb_09", displayName = "SvenApex", fans = 27110L, wins = 56L, level = 23L, carName = "KRAKEN GT"),
            LeaderboardEntry(id = "bot_lb_10", userId = "bot_lb_10", displayName = "Tomi_Boost", fans = 24980L, wins = 51L, level = 21L, carName = "VIPER GTS"),
            LeaderboardEntry(id = "bot_lb_11", userId = "bot_lb_11", displayName = "Clara_Shift", fans = 22840L, wins = 47L, level = 20L, carName = "STRATOS R"),
            LeaderboardEntry(id = "bot_lb_12", userId = "bot_lb_12", displayName = "Rayan_92", fans = 20650L, wins = 42L, level = 19L, carName = "COBRA EVO"),
            LeaderboardEntry(id = "bot_lb_13", userId = "bot_lb_13", displayName = "ElenaTrack", fans = 18920L, wins = 38L, level = 18L, carName = "APEX GT-R"),
            LeaderboardEntry(id = "bot_lb_14", userId = "bot_lb_14", displayName = "Omar_Speed", fans = 16780L, wins = 34L, level = 16L, carName = "FURY V8"),
            LeaderboardEntry(id = "bot_lb_15", userId = "bot_lb_15", displayName = "Mina_K", fans = 14950L, wins = 30L, level = 15L, carName = "PHANTOM S"),
            LeaderboardEntry(id = "bot_lb_16", userId = "bot_lb_16", displayName = "Axel_Storm", fans = 13120L, wins = 26L, level = 14L, carName = "NOVA GT"),
            LeaderboardEntry(id = "bot_lb_17", userId = "bot_lb_17", displayName = "Yuki_99", fans = 11440L, wins = 23L, level = 13L, carName = "DRIFT KING"),
            LeaderboardEntry(id = "bot_lb_18", userId = "bot_lb_18", displayName = "Bruno_CR", fans = 9820L, wins = 19L, level = 12L, carName = "BRAWLER R"),
            LeaderboardEntry(id = "bot_lb_19", userId = "bot_lb_19", displayName = "Sofia_V", fans = 8240L, wins = 16L, level = 11L, carName = "SPARK RS"),
            LeaderboardEntry(id = "bot_lb_20", userId = "bot_lb_20", displayName = "Jules_Apex", fans = 6790L, wins = 13L, level = 10L, carName = "APEX GT-R"),
            LeaderboardEntry(id = "bot_lb_21", userId = "bot_lb_21", displayName = "Kevin_Drifter", fans = 5420L, wins = 10L, level = 8L, carName = "RALLY 4X"),
            LeaderboardEntry(id = "bot_lb_22", userId = "bot_lb_22", displayName = "Lina_Pulse", fans = 4150L, wins = 8L, level = 7L, carName = "PULSE GT"),
            LeaderboardEntry(id = "bot_lb_23", userId = "bot_lb_23", displayName = "Noah_Blitz", fans = 3090L, wins = 6L, level = 6L, carName = "STREET S1"),
            LeaderboardEntry(id = "bot_lb_24", userId = "bot_lb_24", displayName = "Ines_Fast", fans = 2140L, wins = 4L, level = 4L, carName = "CIVIC R"),
            LeaderboardEntry(id = "bot_lb_25", userId = "bot_lb_25", displayName = "Tariq_Road", fans = 1280L, wins = 2L, level = 3L, carName = "COMET GT")
        )
    }

    private fun initialRacerMap(
        uid: String,
        roomId: String,
        displayName: String,
        car: OwnedCar,
        memberUids: List<String>
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "roomId" to roomId,
        "displayName" to displayName,
        "carModelId" to car.carModelId,
        "paintHex" to car.paintHex,
        "rimHex" to car.rimHex,
        "underglowHex" to car.underglowHex,
        "progress" to 0.0,
        "lap" to 1L,
        "lateralOffset" to 0.0,
        "speedKmh" to 0.0,
        "heading" to 0.0,
        "shieldActive" to false,
        "finished" to false,
        "finishTimeMs" to 0L,
        "memberUids" to memberUids.take(10),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    /**
     * Real Firebase 10-player matchmaking:
     * Searches waiting onlineRooms with open seats (< maxPlayers, <= 10).
     * Joins the fullest waiting room with real players, or creates a new 10-player room.
     */
    suspend fun findOrCreateMatchmakingRoom(
        userId: String,
        displayName: String,
        preferredTrack: TrackId,
        car: OwnedCar
    ): Result<String> {
        val path = "games/$gameSlug/onlineRooms"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val waitingRooms = try {
                val waitingSnap = roomsCol()
                    .whereEqualTo("status", "waiting")
                    .limit(25)
                    .get()
                    .await()
                waitingSnap.toObjects(
                    OnlineRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).filter {
                    !it.roomName.startsWith("Amical •") &&
                        it.memberUids.size < it.maxPlayers.toInt().coerceAtMost(10) &&
                        uid !in it.memberUids
                }.sortedByDescending { it.memberUids.size }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Matchmaking", "Recherche waiting rooms échouée, création d'un salon: ${e.message}")
                emptyList()
            }

            val candidate = waitingRooms.firstOrNull { it.roomName.startsWith("Match 10J") }
                ?: waitingRooms.firstOrNull()

            if (candidate != null) {
                val joinRes = joinOnlineRoom(userId, displayName, candidate, car)
                if (joinRes.isSuccess) return Result.success(candidate.id)
            }

            val safeRoomName = "Match 10J • En attente"
            createOnlineRoom(
                userId = userId,
                hostName = displayName,
                roomName = safeRoomName,
                trackId = null, // Assigned atomically when room hits 10 players and starts!
                laps = 2,
                maxPlayers = 10,
                car = car
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- FRIENDS & FRIEND CODES (100% ONLINE) ---

    fun observeFriends(userId: String): Flow<List<FriendEntry>> = flow {
        val path = "games/$gameSlug/players/$userId/friends"
        emitAll(
            friendsCol(userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.friendName.lowercase(Locale.ROOT) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyFriendCode(userId: String): Flow<FriendCode?> = flow {
        val path = "games/$gameSlug/friendCodes"
        emitAll(
            friendCodesCol()
                .whereEqualTo("ownerUid", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .maxByOrNull { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun buildUniqueFriendCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val sb = StringBuilder(6)
        val rng = java.security.SecureRandom()
        repeat(6) { sb.append(alphabet[rng.nextInt(alphabet.length)]) }
        return sb.toString()
    }

    suspend fun generateFriendCode(
        userId: String,
        displayName: String,
        gamePlayerId: String,
        carName: String
    ): Result<String> {
        val path = "games/$gameSlug/friendCodes"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeName = sanitizeName(displayName)
            val safeGameId = gamePlayerId.ifBlank { generateTaggedId("AB", uid) }.take(40)
            val safeCar = carName.ifBlank { "APEX GT-R" }.take(40)
            // ALWAYS generate a fresh unique code valid for 5 minutes and retire any previous codes owned by uid!
            val existingSnap = friendCodesCol().whereEqualTo("ownerUid", uid).get().await()
            val code = buildUniqueFriendCode()
            val expiresAtMs = System.currentTimeMillis() + 5L * 60_000L
            val batch = db.batch()
            for (oldDoc in existingSnap.documents) {
                if (oldDoc.id != code) {
                    batch.delete(oldDoc.reference)
                }
            }
            batch.set(
                friendCodesCol().document(code),
                mapOf(
                    "code" to code,
                    "ownerUid" to uid,
                    "ownerName" to safeName,
                    "gamePlayerId" to safeGameId,
                    "carName" to safeCar,
                    "expiresAtMs" to expiresAtMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun redeemFriendCode(
        userId: String,
        displayName: String,
        carName: String,
        rawCode: String
    ): Result<FriendEntry> {
        val normalized = rawCode.trim().uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        val path = "games/$gameSlug/friendCodes/$normalized"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(normalized.length in 4..12) { "Code ami invalide (ex: K7M2P9)." }
            val snap = friendCodesCol().document(normalized).get().await()
            require(snap.exists()) { "Aucun joueur trouvé avec ce code." }
            val codeDoc = snap.toObject(FriendCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Code ami illisible.")
            require(codeDoc.ownerUid != uid) { "Vous ne pouvez pas ajouter votre propre code." }
            if (codeDoc.expiresAtMs > 0L && System.currentTimeMillis() > codeDoc.expiresAtMs) {
                return Result.failure(IllegalStateException("Ce code ami a expiré (5 min). Demandez un nouveau code."))
            }

            val safeMyName = sanitizeName(displayName)
            val safeMyCar = carName.ifBlank { "APEX GT-R" }.take(40)
            val batch = db.batch()
            // My friends list gets them
            batch.set(
                friendsCol(uid).document(codeDoc.ownerUid),
                mapOf(
                    "userId" to uid,
                    "friendUid" to codeDoc.ownerUid,
                    "friendName" to sanitizeName(codeDoc.ownerName),
                    "friendCode" to normalized,
                    "friendCarName" to codeDoc.carName.ifBlank { "APEX GT-R" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // Their friends list gets me (verified securely by friendCode owner rule)
            batch.set(
                friendsCol(codeDoc.ownerUid).document(uid),
                mapOf(
                    "userId" to codeDoc.ownerUid,
                    "friendUid" to uid,
                    "friendName" to safeMyName,
                    "friendCode" to normalized,
                    "friendCarName" to safeMyCar,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(
                FriendEntry(
                    id = codeDoc.ownerUid,
                    userId = uid,
                    friendUid = codeDoc.ownerUid,
                    friendName = sanitizeName(codeDoc.ownerName),
                    friendCode = normalized,
                    friendCarName = codeDoc.carName
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(userId: String, friendUid: String): Result<Unit> {
        val path = "games/$gameSlug/players/$userId/friends/$friendUid"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val batch = db.batch()
            batch.delete(friendsCol(uid).document(friendUid))
            batch.delete(friendsCol(friendUid).document(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- FRIENDLY RACE LIVE INVITATIONS ---

    fun observeIncomingInvites(userId: String): Flow<List<FriendInvite>> = flow {
        val path = "games/$gameSlug/friendInvites"
        emitAll(
            invitesCol()
                .whereEqualTo("toUid", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "pending" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun sendFriendInvite(
        fromUid: String,
        fromName: String,
        toUid: String,
        roomId: String,
        roomName: String,
        trackId: TrackId,
        laps: Int
    ): Result<String> {
        val inviteId = "inv_" + UUID.randomUUID().toString().replace("-", "").take(12)
        val path = "games/$gameSlug/friendInvites/$inviteId"
        return try {
            val uid = requireUserId()
            check(uid == fromUid)
            require(toUid != uid) { "Impossible de s'inviter soi-même." }
            invitesCol().document(inviteId).set(
                mapOf(
                    "roomId" to roomId,
                    "roomName" to roomName.take(40),
                    "fromUid" to uid,
                    "fromName" to sanitizeName(fromName),
                    "toUid" to toUid,
                    "trackId" to trackId.name,
                    "laps" to laps.coerceIn(1, 5).toLong(),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(inviteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToInvite(
        userId: String,
        invite: FriendInvite,
        accept: Boolean,
        displayName: String,
        car: OwnedCar
    ): Result<String?> {
        val path = "games/$gameSlug/friendInvites/${invite.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val newStatus = if (accept) "accepted" else "declined"
            invitesCol().document(invite.id).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!accept) return Result.success(null)

            val roomSnap = roomsCol().document(invite.roomId).get().await()
            if (!roomSnap.exists()) {
                return Result.failure(IllegalStateException("Ce salon n'existe plus."))
            }
            val room = roomSnap.toObject(OnlineRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Salon introuvable."))
            if (room.status != "waiting") {
                return Result.failure(IllegalStateException("La course a déjà commencé."))
            }
            joinOnlineRoom(uid, displayName, room, car).getOrThrow()
            Result.success(room.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- IN-RACE EMOTES / STICKERS (WORLD & FRIENDLY ONLINE MODES) ---

    fun observeRoomEmotes(roomId: String, userId: String): Flow<List<RoomEmote>> = flow {
        val path = "games/$gameSlug/onlineRooms/$roomId/emotes"
        emitAll(
            roomsCol().document(roomId).collection("emotes")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomEmote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                        .take(5)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    emit(emptyList())
                }
        )
    }

    suspend fun sendRoomEmote(
        userId: String,
        roomId: String,
        memberUids: List<String>,
        senderName: String,
        stickerId: Int
    ): Result<Unit> {
        val emoteId = "em_" + UUID.randomUUID().toString().replace("-", "").take(12)
        val path = "games/$gameSlug/onlineRooms/$roomId/emotes/$emoteId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val members = (memberUids + uid).distinct().take(10)
            roomsCol().document(roomId).collection("emotes").document(emoteId).set(
                mapOf(
                    "senderUid" to uid,
                    "senderName" to sanitizeName(senderName),
                    "roomId" to roomId,
                    "stickerId" to stickerId.coerceIn(0, 9).toLong(),
                    "memberUids" to members,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- GLOBAL BROADCAST ANNOUNCEMENTS (Firebase Console -> games/apex_blitz/announcements) ---

    fun observeGlobalAnnouncements(userId: String): Flow<List<GlobalAnnouncement>> = flow {
        val path = "games/$gameSlug/announcements"
        emitAll(
            announcementsCol()
                .snapshots()
                .map { snap ->
                    snap.toObjects(GlobalAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active && it.body.isNotBlank() }
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                        .take(3)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    emit(emptyList())
                }
        )
    }

    /** Verifies real end-to-end Internet reachability via a Firebase server round-trip (no cached read). */
    suspend fun verifyFirebaseOnline(userId: String): Boolean {
        return try {
            val ref = if (userId.isNotBlank()) playersCol().document(userId) else announcementsCol().document("ping")
            ref.get(Source.SERVER).await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            // If server responds with PERMISSION_DENIED or NOT_FOUND, we ARE genuinely online!
            e.code != FirebaseFirestoreException.Code.UNAVAILABLE &&
                e.code != FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
        } catch (_: Exception) {
            false
        }
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(ex, op, path)
        }
    }
}
