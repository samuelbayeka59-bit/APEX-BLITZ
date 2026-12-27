package com.example.data

/**
 * Defines named billboard, overhead TV, and stadium perimeter LED ad slots across all 15 circuits.
 * Managed remotely via Firestore collection `/games/apex_blitz/ad_slots/{slotId}`:
 * - Permanent own-app slots (`isPermanentOwnApp = true`) showcase APEX BLITZ, ATELIER DES MERVEILLES, NFG STUDIO.
 * - Sponsor slots start EMPTY (rendering a pure black screen!) until activated with a sponsorName, sponsorId,
 *   HTTPS imageUrl, and optional expiresAtEpochMs timestamp (zero APK update needed!).
 */
object AdSlotCatalog {
    const val PLACEMENT_ROADSIDE = "roadside"
    const val PLACEMENT_OVERHEAD_CENTER = "overhead_center"
    const val PLACEMENT_STADIUM_EDGE = "stadium_edge"

    const val OWN_APP_APEX = "own_apex_blitz"
    const val OWN_APP_ATELIER = "own_atelier_merveilles"
    const val OWN_APP_NFG = "own_nfg_studio"

    /**
     * Resolves the effective active slot for a rendered board on a track.
     * Priority:
     * 1. Track-specific slot (e.g. `NEON_BAY_roadside_0`)
     * 2. Global slot (`ALL_roadside_0`)
     * 3. Default catalog entry (permanent own-app ads or empty black screen!)
     */
    fun resolveSlot(
        remoteSlots: Map<String, AdSlot>,
        trackId: TrackId,
        placement: String,
        slotIndex: Int,
        nowMs: Long = System.currentTimeMillis()
    ): AdSlot? {
        val moduloIndex = when (placement) {
            PLACEMENT_ROADSIDE -> slotIndex % 8
            PLACEMENT_OVERHEAD_CENTER -> slotIndex % 3
            PLACEMENT_STADIUM_EDGE -> slotIndex % 6
            else -> slotIndex % 4
        }
        val trackKey = "${trackId.name}_${placement}_$moduloIndex"
        val globalKey = "ALL_${placement}_$moduloIndex"

        val candidate = remoteSlots[trackKey]
            ?: remoteSlots[globalKey]
            ?: defaultSlots[trackKey]
            ?: defaultSlots[globalKey]
            ?: return null

        return if (candidate.isCurrentlyActive(nowMs)) candidate else null
    }

    /**
     * Default slot blueprint.
     * Only a small permanent subset displays our own apps (`APEX BLITZ`, `ATELIER DES MERVEILLES`, `NFG STUDIO`).
     * The majority of roadside, overhead, and stadium slots remain EMPTY (black screen) ready for sponsors!
     */
    val defaultSlots: Map<String, AdSlot> = buildMap {
        // Roadside global slots (0, 2 = permanent own apps; 1, 3, 4, 5, 6, 7 = empty sponsor slots)
        put(
            "ALL_roadside_0",
            AdSlot(
                id = "ALL_roadside_0",
                slotId = "ALL_roadside_0",
                placement = PLACEMENT_ROADSIDE,
                trackScope = "ALL",
                slotIndex = 0,
                active = true,
                isPermanentOwnApp = true,
                sponsorName = "APEX BLITZ",
                sponsorId = OWN_APP_APEX
            )
        )
        put(
            "ALL_roadside_2",
            AdSlot(
                id = "ALL_roadside_2",
                slotId = "ALL_roadside_2",
                placement = PLACEMENT_ROADSIDE,
                trackScope = "ALL",
                slotIndex = 2,
                active = true,
                isPermanentOwnApp = true,
                sponsorName = "NFG STUDIO",
                sponsorId = OWN_APP_NFG
            )
        )
        put(
            "ALL_roadside_4",
            AdSlot(
                id = "ALL_roadside_4",
                slotId = "ALL_roadside_4",
                placement = PLACEMENT_ROADSIDE,
                trackScope = "ALL",
                slotIndex = 4,
                active = true,
                isPermanentOwnApp = true,
                sponsorName = "ATELIER DES MERVEILLES",
                sponsorId = OWN_APP_ATELIER
            )
        )
        for (i in listOf(1, 3, 5, 6, 7)) {
            val id = "ALL_roadside_$i"
            put(
                id,
                AdSlot(
                    id = id,
                    slotId = id,
                    placement = PLACEMENT_ROADSIDE,
                    trackScope = "ALL",
                    slotIndex = i.toLong(),
                    active = false,
                    isPermanentOwnApp = false
                )
            )
        }

        // Overhead center TVs (slot 0 = permanent Atelier des Merveilles TV; slots 1 & 2 = empty sponsor TVs)
        put(
            "ALL_overhead_center_0",
            AdSlot(
                id = "ALL_overhead_center_0",
                slotId = "ALL_overhead_center_0",
                placement = PLACEMENT_OVERHEAD_CENTER,
                trackScope = "ALL",
                slotIndex = 0,
                active = true,
                isPermanentOwnApp = true,
                sponsorName = "ATELIER DES MERVEILLES",
                sponsorId = OWN_APP_ATELIER
            )
        )
        for (i in listOf(1, 2)) {
            val id = "ALL_overhead_center_$i"
            put(
                id,
                AdSlot(
                    id = id,
                    slotId = id,
                    placement = PLACEMENT_OVERHEAD_CENTER,
                    trackScope = "ALL",
                    slotIndex = i.toLong(),
                    active = false,
                    isPermanentOwnApp = false
                )
            )
        }

        // Stadium perimeter LED boards (slots 0, 3 = permanent own apps; slots 1, 2, 4, 5 = empty sponsor LEDs)
        put(
            "ALL_stadium_edge_0",
            AdSlot(
                id = "ALL_stadium_edge_0",
                slotId = "ALL_stadium_edge_0",
                placement = PLACEMENT_STADIUM_EDGE,
                trackScope = "ALL",
                slotIndex = 0,
                active = true,
                isPermanentOwnApp = true,
                sponsorName = "APEX BLITZ",
                sponsorId = OWN_APP_APEX
            )
        )
        put(
            "ALL_stadium_edge_3",
            AdSlot(
                id = "ALL_stadium_edge_3",
                slotId = "ALL_stadium_edge_3",
                placement = PLACEMENT_STADIUM_EDGE,
                trackScope = "ALL",
                slotIndex = 3,
                active = true,
                isPermanentOwnApp = true,
                sponsorName = "NFG STUDIO",
                sponsorId = OWN_APP_NFG
            )
        )
        for (i in listOf(1, 2, 4, 5)) {
            val id = "ALL_stadium_edge_$i"
            put(
                id,
                AdSlot(
                    id = id,
                    slotId = id,
                    placement = PLACEMENT_STADIUM_EDGE,
                    trackScope = "ALL",
                    slotIndex = i.toLong(),
                    active = false,
                    isPermanentOwnApp = false
                )
            )
        }

        // Per-circuit reserved empty sponsor plaques (ready to rent in Firebase Console without touching other tracks!)
        TrackId.entries.forEach { track ->
            for (i in 0..1) {
                val rId = "${track.name}_roadside_$i"
                put(
                    rId,
                    AdSlot(
                        id = rId,
                        slotId = rId,
                        placement = PLACEMENT_ROADSIDE,
                        trackScope = track.name,
                        slotIndex = i.toLong(),
                        active = false,
                        isPermanentOwnApp = false
                    )
                )
            }
            val oId = "${track.name}_overhead_center_1"
            put(
                oId,
                AdSlot(
                    id = oId,
                    slotId = oId,
                    placement = PLACEMENT_OVERHEAD_CENTER,
                    trackScope = track.name,
                    slotIndex = 1,
                    active = false,
                    isPermanentOwnApp = false
                )
            )
            val sId = "${track.name}_stadium_edge_1"
            put(
                sId,
                AdSlot(
                    id = sId,
                    slotId = sId,
                    placement = PLACEMENT_STADIUM_EDGE,
                    trackScope = track.name,
                    slotIndex = 1,
                    active = false,
                    isPermanentOwnApp = false
                )
            )
        }
    }
}
