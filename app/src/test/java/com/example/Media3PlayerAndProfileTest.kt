package com.example

import com.example.data.config.BackendEnvironmentConfig
import com.example.data.model.BackendResult
import com.example.data.model.PlaybackProgressSyncDto
import com.example.data.model.SkipSegmentsDto
import com.example.data.network.ZpwSupabaseClient
import com.example.player.PlayerPlaybackUiState
import com.example.player.PlayerTrackOption
import com.example.player.ProgressSyncCoordinator
import com.example.ui.player.formatDurationMs
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

class Media3PlayerAndProfileTest {

    @Test
    fun `progress sync coordinator throttles periodic writes and honors pause immediate saves`() {
        val coordinator = ProgressSyncCoordinator(minPeriodicIntervalMs = 12_000L, minPositionDeltaSeconds = 5.0)

        // First call for new asset should always sync
        assertTrue(coordinator.shouldSync("va-1", positionSeconds = 0.0, nowMs = 1_000L, forceImmediate = false))
        coordinator.markSynced("va-1", positionSeconds = 0.0, nowMs = 1_000L)

        // Too soon (4s elapsed, 4s delta) -> suppressed
        assertFalse(coordinator.shouldSync("va-1", positionSeconds = 4.0, nowMs = 5_000L, forceImmediate = false))

        // Pause / exit with delta >= 1s -> allowed immediately
        assertTrue(coordinator.shouldSync("va-1", positionSeconds = 4.0, nowMs = 5_000L, forceImmediate = true))
        coordinator.markSynced("va-1", positionSeconds = 4.0, nowMs = 5_000L)

        // Periodic sync after >= 12s and delta >= 5s -> allowed
        assertTrue(coordinator.shouldSync("va-1", positionSeconds = 10.5, nowMs = 18_000L, forceImmediate = false))

        val payload = coordinator.buildPayload(
            PlayerPlaybackUiState(
                videoAssetId = "va-1",
                contentId = "content-1",
                viewingProfileId = "profile-kids",
                episodeId = "ep-4",
                positionMs = 10_500L,
                durationMs = 120_000L,
                availableAudioTracks = listOf(PlayerTrackOption(0, 0, "ur", "Urdu", isSelected = true)),
                availableSubtitleTracks = listOf(PlayerTrackOption(0, 0, "en", "English", isSelected = true))
            )
        )
        assertNotNull(payload)
        assertEquals("profile-kids", payload!!.viewingProfileId)
        assertEquals("ep-4", payload.episodeId)
        assertEquals("en", payload.selectedSubtitleLang)
        assertEquals("ur", payload.selectedAudioLang)
    }

    @Test
    fun `skip intro and skip credits activate strictly within admin configured timestamps`() {
        val baseState = PlayerPlaybackUiState(
            durationMs = 1_800_000L,
            skipSegments = SkipSegmentsDto(
                introStartSeconds = 15.0,
                introEndSeconds = 75.0,
                creditsStartSeconds = 1_680.0
            )
        )

        assertFalse(baseState.copy(positionMs = 10_000L).showSkipIntro)
        assertTrue(baseState.copy(positionMs = 45_000L).showSkipIntro)
        assertFalse(baseState.copy(positionMs = 90_000L).showSkipIntro)

        assertFalse(baseState.copy(positionMs = 1_500_000L).showSkipCredits)
        assertTrue(baseState.copy(positionMs = 1_700_000L).showSkipCredits)

        // When skipSegments is null (not configured by admin), never fabricate skip buttons
        val unconfigured = baseState.copy(positionMs = 45_000L, skipSegments = null)
        assertFalse(unconfigured.showSkipIntro)
        assertFalse(unconfigured.showSkipCredits)
    }

    @Test
    fun `duration formatter formats mm_ss and h_mm_ss cleanly`() {
        assertEquals("00:45", formatDurationMs(45_000L))
        assertEquals("12:05", formatDurationMs(725_000L))
        assertEquals("1:50:45", formatDurationMs(6_645_000L))
    }

    @Test
    fun `loopback backend enforces profile restrictions and returns series episodes plus skip timestamps`() = runTest {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/rest/v1/viewing_profiles") { exchange ->
            val ok = """
                [
                  {"id":"prof-adult","profile_name":"Main","is_kids":false,"max_age_rating":"TV-MA"},
                  {"id":"prof-kids","profile_name":"Kids","is_kids":true,"max_age_rating":"TV-PG"}
                ]
            """.trimIndent()
            exchange.sendResponseHeaders(200, ok.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(ok.toByteArray()) }
        }
        server.createContext("/functions/v1/get-playback-authorization") { exchange ->
            val reqBody = exchange.requestBody.bufferedReader().readText()
            if (reqBody.contains("prof-kids")) {
                val err = """{"error":"Restricted by viewing profile maturity setting (TV-MA)"}"""
                exchange.sendResponseHeaders(403, err.toByteArray().size.toLong())
                exchange.responseBody.use { it.write(err.toByteArray()) }
                return@createContext
            }
            val ok = """
                {
                  "videoAssetId": "va-ep1",
                  "hlsManifestUrl": "https://customer-zpw.cloudflarestream.com/signed_ep1/manifest/video.m3u8",
                  "playbackTokenExpiresInSeconds": 3600,
                  "durationSeconds": 2700,
                  "ageRating": "TV-MA",
                  "skipSegments": {
                    "introStartSeconds": 20,
                    "introEndSeconds": 82,
                    "creditsStartSeconds": 2580
                  },
                  "subtitles": [],
                  "audioTracks": [],
                  "resumeSession": null,
                  "seriesEpisodes": [
                    {
                      "id": "ep-1",
                      "season_id": "s-1",
                      "episode_number": 1,
                      "title": "Harbor Lights",
                      "duration_seconds": 2700,
                      "seasons": {"season_number": 1, "title": "Season 1"},
                      "video_assets": [{"id": "va-ep1", "status": "ready"}]
                    },
                    {
                      "id": "ep-2",
                      "season_id": "s-1",
                      "episode_number": 2,
                      "title": "Monsoon Tide",
                      "duration_seconds": 2820,
                      "seasons": {"season_number": 1, "title": "Season 1"},
                      "video_assets": [{"id": "va-ep2", "status": "ready"}]
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendResponseHeaders(200, ok.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(ok.toByteArray()) }
        }
        server.createContext("/functions/v1/sync-playback-progress") { exchange ->
            val ok = """{"synced":true,"viewingProfileId":"prof-adult","progressRatio":0.5}"""
            exchange.sendResponseHeaders(200, ok.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(ok.toByteArray()) }
        }
        server.start()

        try {
            val client = ZpwSupabaseClient(
                BackendEnvironmentConfig(
                    environment = "test",
                    supabaseUrl = "http://127.0.0.1:${server.address.port}",
                    supabasePublishableKey = "sb_publishable_test",
                    allowLocalhostHttpForTest = true
                )
            )

            val profilesRes = client.fetchViewingProfiles("jwt_user")
            assertTrue(profilesRes is BackendResult.Success)
            val profiles = (profilesRes as BackendResult.Success).data
            assertEquals(2, profiles.size)
            assertTrue(profiles[1].isKids)

            val kidsDenied = client.requestPlaybackAuthorization("jwt_user", "va-ep1", viewingProfileId = "prof-kids")
            assertTrue(kidsDenied is BackendResult.Failure)
            assertEquals(403, (kidsDenied as BackendResult.Failure).code)

            val adultAllowed = client.requestPlaybackAuthorization("jwt_user", "va-ep1", viewingProfileId = "prof-adult")
            assertTrue(adultAllowed is BackendResult.Success)
            val dto = (adultAllowed as BackendResult.Success).data
            assertEquals(20.0, dto.skipSegments!!.introStartSeconds!!, 0.01)
            assertEquals(2580.0, dto.skipSegments.creditsStartSeconds!!, 0.01)
            assertEquals(2, dto.seriesEpisodes.size)
            assertEquals("va-ep2", dto.seriesEpisodes[1].videoAssetId)

            val syncRes = client.syncPlaybackProgress(
                "jwt_user",
                PlaybackProgressSyncDto(
                    videoAssetId = "va-ep1",
                    contentId = "series-1",
                    viewingProfileId = "prof-adult",
                    episodeId = "ep-1",
                    positionSeconds = 1350.0,
                    durationSeconds = 2700.0
                )
            )
            assertTrue(syncRes is BackendResult.Success)
        } finally {
            server.stop(0)
        }
    }
}
