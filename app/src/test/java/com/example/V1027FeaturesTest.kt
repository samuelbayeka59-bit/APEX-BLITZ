package com.example

import com.example.data.CreditShopCatalog
import com.example.data.GameCatalog
import com.example.data.TextureQualityTier
import com.example.data.TrackId
import com.example.game.CoralBeachWaterSpec
import com.example.game.MeshBuilder
import com.example.game.TrackGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V1027FeaturesTest {

    @Test
    fun allSixteenTracksExistAndCareerEventsStay750() {
        assertEquals(16, TrackId.entries.size)
        assertEquals(16, GameCatalog.tracks.size)
        assertTrue(TrackId.entries.contains(TrackId.CORAL_BEACH))
        assertEquals(750, GameCatalog.careerEvents.size)
    }

    @Test
    fun coralBeachBuildsCompactMeshAndWaterZonesWork() {
        val track = TrackGeometry(TrackId.CORAL_BEACH)
        assertTrue("Coral Beach must have samples", track.samples.size > 100)
        assertTrue("Coral Beach must expose shortcuts", track.branches.size >= 5)

        val road = MeshBuilder.buildTrackMesh(track)
        val scenery = MeshBuilder.buildSceneryMesh(track)
        val totalVerts = road.vertexCount + scenery.vertexCount
        assertTrue("Coral Beach vertex budget must stay compact, got $totalVerts", totalVerts < 350_000)

        assertTrue(CoralBeachWaterSpec.isInShallowWater(TrackId.CORAL_BEACH, 0.50f, 0.72f, onBridge = false, inTunnel = false))
        assertFalse(CoralBeachWaterSpec.isInShallowWater(TrackId.CORAL_BEACH, 0.50f, 0.20f, onBridge = false, inTunnel = false))
        assertFalse(CoralBeachWaterSpec.isInShallowWater(TrackId.CORAL_BEACH, 0.05f, 0.80f, onBridge = false, inTunnel = false))
        assertFalse(CoralBeachWaterSpec.isInShallowWater(TrackId.CORAL_BEACH, 0.50f, 0.80f, onBridge = true, inTunnel = false))
    }

    @Test
    fun fireballMineMeshIsLargeBrightEmissiveOrangeRed() {
        val mesh = MeshBuilder.buildSpikedMineMesh()
        assertTrue("Fireball mesh must have substantial layered geometry", mesh.vertexCount >= 180)
        var foundBrightFlame = false
        val stride = com.example.game.GlMesh.FLOATS_PER_VERTEX // x,y,z, nx,ny,nz, r,g,b,a, emissive
        val buf = mesh.buffer
        for (v in 0 until mesh.vertexCount) {
            val base = v * stride
            val r = buf.get(base + 6)
            val g = buf.get(base + 7)
            val e = buf.get(base + 10)
            if (r > 0.90f && g in 0.20f..0.95f && e >= 0.80f) {
                foundBrightFlame = true
                break
            }
        }
        assertTrue("Fireball mine mesh must contain emissive bright orange/red/yellow flame vertices", foundBrightFlame)
    }

    @Test
    fun ultraQualityTierAdvertisesReal4KAndShopHas8PacksPlusWelcomeOffer() {
        assertTrue(TextureQualityTier.ULTRA.label.contains("4K"))
        assertTrue(TextureQualityTier.ULTRA.subtitle.contains("4K"))
        assertEquals(8, CreditShopCatalog.STANDARD_PACKS.size)
        assertTrue(CreditShopCatalog.WELCOME_OFFER.isWelcomeOffer)
        assertEquals("OFFRE 72H", CreditShopCatalog.WELCOME_OFFER.badge)
    }
}
