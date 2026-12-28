package com.example.data

/**
 * Defines named billboard, overhead TV, and stadium perimeter LED ad slots across all 15 circuits.
 * Managed remotely via Firestore collection `/games/apex_blitz/ad_slots/{slotId}`:
 * - By default, every billboard showcases our own apps (`APEX BLITZ`, `ATELIER DES MERVEILLES`, `NFG STUDIO`)
 *   with animated procedural visuals so no track ever shows dead black plaques.
 * - Whenever a sponsor rents a slot, setting `active = true`, `sponsorName`, `sponsorId`,
 *   HTTPS `imageUrl` and/or HTTPS `videoUrl`, and optional `expiresAtEpochMs` overrides the slot live
 *   with zero APK update needed. Once expired, it automatically falls back to our own-app rotation.
 */
object AdSlotCatalog {
    const val PLACEMENT_ROADSIDE = "roadside"
    const val PLACEMENT_OVERHEAD_CENTER = "overhead_center"
    const val PLACEMENT_STADIUM_EDGE = "stadium_edge"

    const val OWN_APP_APEX = "own_apex_blitz"
    const val OWN_APP_ATELIER = "own_atelier_merveilles"
    const val OWN_APP_NFG = "own_nfg_studio"

    private val ownAppRotation = listOf(
        Triple(OWN_APP_APEX, "APEX BLITZ", 0),
        Triple(OWN_APP_ATELIER, "ATELIER DES MERVEILLES", 1),
        Triple(OWN_APP_NFG, "NFG STUDIO", 2)
    )

    private fun ownAppSlot(
        id: String,
        placement: String,
        trackScope: String,
        slotIndex: Int
    ): AdSlot {
        val (sponsorId, sponsorName, _) = ownAppRotation[slotIndex.mod(ownAppRotation.size)]
        return AdSlot(
            id = id,
            slotId = id,
            placement = placement,
            trackScope = trackScope,
            slotIndex = slotIndex.toLong(),
            active = true,
            isPermanentOwnApp = true,
            sponsorName = sponsorName,
            sponsorId = sponsorId
        )
    }

    /**
     * Resolves the effective active slot for a rendered board on a track.
     * Priority:
     * 1. Active track-specific remote slot (e.g. `NEON_BAY_roadside_0`)
     * 2. Active global remote slot (`ALL_roadside_0`)
     * 3. Default own-app animated slot (never black when no sponsors exist!)
     */
    fun resolveSlot(
        remoteSlots: Map<String, AdSlot>,
        trackId: TrackId,
        placement: String,
        slotIndex: Int,
        nowMs: Long = System.currentTimeMillis()
    ): AdSlot? {
        val moduloIndex = when (placement) {
            PLACEMENT_ROADSIDE -> slotIndex.mod(8)
            PLACEMENT_OVERHEAD_CENTER -> slotIndex.mod(3)
            PLACEMENT_STADIUM_EDGE -> slotIndex.mod(6)
            else -> slotIndex.mod(4)
        }
        val trackKey = "${trackId.name}_${placement}_$moduloIndex"
        val globalKey = "ALL_${placement}_$moduloIndex"

        val remoteCandidate = remoteSlots[trackKey] ?: remoteSlots[globalKey]
        if (remoteCandidate != null) {
            if (remoteCandidate.isCurrentlyActive(nowMs)) return remoteCandidate
            // If explicitly deactivated or expired in Firebase, fall back cleanly to our own-app default
            // unless it explicitly asks to stay blank (active == false with non-empty sponsorId).
            if (!remoteCandidate.active && remoteCandidate.sponsorId == "DISABLED") return null
        }

        val fallback = defaultSlots[trackKey] ?: defaultSlots[globalKey] ?: return null
        return if (fallback.isCurrentlyActive(nowMs)) fallback else null
    }

    /**
     * Default slot blueprint: all roadside, overhead, and stadium LED plaques rotate
     * our own apps (`APEX BLITZ`, `ATELIER DES MERVEILLES`, `NFG STUDIO`) until a sponsor
     * takes over specific slots via Firestore.
     */
    val defaultSlots: Map<String, AdSlot> = buildMap {
        for (i in 0..7) {
            val id = "ALL_roadside_$i"
            put(id, ownAppSlot(id, PLACEMENT_ROADSIDE, "ALL", i))
        }
        for (i in 0..2) {
            val id = "ALL_overhead_center_$i"
            put(id, ownAppSlot(id, PLACEMENT_OVERHEAD_CENTER, "ALL", i + 1))
        }
        for (i in 0..5) {
            val id = "ALL_stadium_edge_$i"
            put(id, ownAppSlot(id, PLACEMENT_STADIUM_EDGE, "ALL", i))
        }
        TrackId.entries.forEachIndexed { tIdx, track ->
            for (i in 0..1) {
                val rId = "${track.name}_roadside_$i"
                put(rId, ownAppSlot(rId, PLACEMENT_ROADSIDE, track.name, tIdx + i))
            }
            val oId = "${track.name}_overhead_center_1"
            put(oId, ownAppSlot(oId, PLACEMENT_OVERHEAD_CENTER, track.name, tIdx + 1))
            val sId = "${track.name}_stadium_edge_1"
            put(sId, ownAppSlot(sId, PLACEMENT_STADIUM_EDGE, track.name, tIdx + 2))
        }
    }
}
