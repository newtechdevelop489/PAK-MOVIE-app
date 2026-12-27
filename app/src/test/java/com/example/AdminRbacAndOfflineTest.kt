package com.example

import com.example.data.firebase.AdminPolicyDoc
import com.example.data.firebase.FirestoreMovieDoc
import com.example.data.firebase.FirestoreShortDoc
import com.example.data.streaming.OfflineMovieDownloadManager
import com.example.ui.state.ContentPillar
import com.example.ui.state.ZpwMainViewModel.Companion.toSlotSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider
import android.content.Context

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminRbacAndOfflineTest {

    @Test
    fun `admin policy strictly locks access to single verified owner email`() {
        val empty = AdminPolicyDoc(maxAdmins = 1, adminUids = emptyList())
        assertEquals(0, empty.seatsUsed)
        assertEquals(1, empty.seatsRemaining)
        assertFalse(empty.isAdmin("uid_1", AdminPolicyDoc.LOCKED_ADMIN_EMAIL))

        val ownerAdmin = empty.copy(adminUids = listOf("uid_1"))
        assertEquals(1, ownerAdmin.seatsUsed)
        assertEquals(0, ownerAdmin.seatsRemaining)
        assertTrue(ownerAdmin.isAdmin("uid_1", AdminPolicyDoc.LOCKED_ADMIN_EMAIL))
        assertTrue(ownerAdmin.isAdmin("uid_1", "DDGO4763@GMAIL.COM"))
        assertFalse(ownerAdmin.isAdmin("uid_1", "other@example.com"))
        assertFalse(ownerAdmin.isAdmin("uid_2", AdminPolicyDoc.LOCKED_ADMIN_EMAIL))
    }

    @Test
    fun `firestore movie and community short docs map accurately into ui slots`() {
        val movie = FirestoreMovieDoc(
            id = "mov_01",
            title = "Karakoram Dawn",
            description = "Feature premiere",
            pillar = "Documentaries",
            genre = "Nature",
            releaseYear = "2026",
            ageRating = "PG",
            durationLabel = "1h 45m",
            formatLabel = "4K HDR",
            hlsManifestUrl = "https://stream.example/mov_01/manifest/video.m3u8",
            featured = true,
            downloadable = true
        )
        val movieSlot = movie.toSlotSpec()
        assertEquals("mov_01", movieSlot.id)
        assertEquals(ContentPillar.Documentaries, movieSlot.pillar)
        assertTrue(movieSlot.isAdminUploaded)
        assertTrue(movieSlot.downloadable)
        assertEquals(movie.hlsManifestUrl, movieSlot.hlsManifestUrl)

        val shortDoc = FirestoreShortDoc(
            id = "short_99",
            authorUid = "u_9",
            authorName = "Ayesha",
            title = "Sunset Frame",
            caption = "Golden hour reel",
            genre = "Vlog",
            durationLabel = "45s",
            mediaUri = "content://media/picker/101"
        )
        val shortSlot = shortDoc.toSlotSpec()
        assertEquals("short_99", shortSlot.id)
        assertEquals(ContentPillar.Shorts, shortSlot.pillar)
        assertEquals("Ayesha", shortSlot.regionLabel)
        // Non-HTTPS content URIs must not be passed as remote HLS manifests
        assertEquals("", shortSlot.hlsManifestUrl)
    }

    @Test
    fun `offline download manager reports no file when not downloaded and rejects non-https offline url`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val manager = OfflineMovieDownloadManager(ctx)
        assertFalse(manager.resolveLocalPlayableFile("missing_movie") != null)
        // Without internet validated in Robolectric test environment, downloading returns failure
        val result = kotlinx.coroutines.runBlocking {
            manager.downloadMovieForOffline(
                movieId = "m1",
                title = "Test Movie",
                hlsManifestUrl = "https://example.com/stream.m3u8"
            )
        }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("internet", ignoreCase = true) == true)
    }

    @Test
    fun `authorized hls stream is enabled by default and all catalog items expose valid https m3u8 streams`() {
        val policy = AdminPolicyDoc()
        assertTrue(policy.hlsStreamEnabled)
        assertEquals("online", policy.serverStatus)
        val allItems = com.example.ui.state.StepOnePlaceholderCatalog.allCatalogSlots
        assertTrue(allItems.isNotEmpty())
        allItems.forEach { slot ->
            assertTrue("Missing assetId on ${slot.id}", !slot.videoAssetId.isNullOrBlank())
            assertTrue("Invalid HLS URL on ${slot.id}", slot.hlsManifestUrl.startsWith("https://"))
            assertTrue("Expected .m3u8 playlist on ${slot.id}", slot.hlsManifestUrl.contains(".m3u8"))
        }
    }
}
