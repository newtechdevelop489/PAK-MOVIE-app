package com.example

import com.example.data.config.BackendEnvironmentConfig
import com.example.data.model.BackendResult
import com.example.data.model.ContentCategory
import com.example.data.model.ContentRightsMetadata
import com.example.data.model.PlaybackAuthorizationDto
import com.example.data.model.PlaybackProgressSyncDto
import com.example.data.model.RightsOwnershipType
import com.example.data.model.VideoProcessingState
import com.example.data.model.VideoUploadRequest
import com.example.data.network.ZpwSupabaseClient
import com.example.data.streaming.HlsEngineStrategy
import com.example.data.streaming.HlsPlaybackPreparation
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

class BackendInfrastructureTest {

    @Test
    fun `unconfigured defaults report missing client credentials honestly`() = runTest {
        val defaultConfig = BackendEnvironmentConfig()
        assertFalse(defaultConfig.isSupabaseConfigured)
        assertEquals(listOf("SUPABASE_URL", "SUPABASE_PUBLISHABLE_KEY"), defaultConfig.missingClientKeys)

        val client = ZpwSupabaseClient(defaultConfig)
        val report = client.checkConnectivity()
        assertFalse(report.supabaseConfigured)
        assertFalse(report.supabaseReachable)
        assertEquals(listOf("SUPABASE_URL", "SUPABASE_PUBLISHABLE_KEY"), report.missingClientKeys)

        val authResult = client.signInWithPassword("viewer@zindapakwatch.test", "secret123")
        assertTrue(authResult is BackendResult.NotConfigured)
    }

    @Test
    fun `production config rejects non-https urls and accepts valid https configuration`() {
        val httpConfig = BackendEnvironmentConfig(
            environment = "production",
            supabaseUrl = "http://myproject.supabase.co",
            supabasePublishableKey = "sb_publishable_valid_key"
        )
        assertFalse(httpConfig.isSupabaseConfigured)

        val validProdConfig = BackendEnvironmentConfig(
            environment = "production",
            supabaseUrl = "https://zpwprodproject.supabase.co/",
            supabasePublishableKey = "sb_publishable_valid_key"
        )
        assertTrue(validProdConfig.isSupabaseConfigured)
        assertEquals(
            "https://zpwprodproject.supabase.co/functions/v1/create-video-upload",
            validProdConfig.edgeFunctionUrl("create-video-upload")
        )
    }

    @Test
    fun `content rights enforcement rejects unverified or unattributed uploads before network call`() = runTest {
        val unverifiedRights = ContentRightsMetadata(
            ownershipType = RightsOwnershipType.LicensedExclusive,
            rightsHolder = "Zindabad Studios",
            rightsVerified = false
        )
        assertFalse(unverifiedRights.isValidForUpload())

        val missingHolder = ContentRightsMetadata(
            ownershipType = RightsOwnershipType.OriginalZpw,
            rightsHolder = "   ",
            rightsVerified = true
        )
        assertFalse(missingHolder.isValidForUpload())

        val client = ZpwSupabaseClient(
            BackendEnvironmentConfig(
                environment = "development",
                supabaseUrl = "https://validref.supabase.co",
                supabasePublishableKey = "sb_publishable_123"
            )
        )
        val result = client.requestUploadTicket(
            accessToken = "jwt_token",
            request = VideoUploadRequest(
                contentId = "content-1",
                assetCategory = ContentCategory.Movie,
                filename = "feature.mp4",
                rights = unverifiedRights
            )
        )
        assertTrue(result is BackendResult.Failure)
        assertEquals(403, (result as BackendResult.Failure).code)
    }

    @Test
    fun `loopback http integration verifies auth upload authorization playback and error handling`() = runTest {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/auth/v1/settings") { exchange ->
            val body = """{"external":{"email":true}}"""
            exchange.sendResponseHeaders(200, body.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(body.toByteArray()) }
        }
        server.createContext("/auth/v1/token") { exchange ->
            val apiKey = exchange.requestHeaders.getFirst("apikey")
            if (apiKey != "sb_publishable_test") {
                val err = """{"error":"invalid_apikey"}"""
                exchange.sendResponseHeaders(401, err.toByteArray().size.toLong())
                exchange.responseBody.use { it.write(err.toByteArray()) }
                return@createContext
            }
            val ok = """{"access_token":"jwt_viewer_123","user":{"id":"user-99","email":"viewer@zpw.pk"}}"""
            exchange.sendResponseHeaders(200, ok.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(ok.toByteArray()) }
        }
        server.createContext("/functions/v1/create-video-upload") { exchange ->
            val auth = exchange.requestHeaders.getFirst("Authorization")
            if (auth != "Bearer jwt_admin_999") {
                val err = """{"error":"Admin role required for video uploads"}"""
                exchange.sendResponseHeaders(403, err.toByteArray().size.toLong())
                exchange.responseBody.use { it.write(err.toByteArray()) }
                return@createContext
            }
            val ok = """
                {
                  "videoAssetId": "va-101",
                  "cloudflareUid": "cf-uid-202",
                  "uploadUrl": "https://upload.videodelivery.net/cf-uid-202",
                  "expiresAt": "2026-12-16T04:00:00Z"
                }
            """.trimIndent()
            exchange.sendResponseHeaders(200, ok.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(ok.toByteArray()) }
        }
        server.createContext("/functions/v1/get-playback-authorization") { exchange ->
            val ok = """
                {
                  "videoAssetId": "va-101",
                  "hlsManifestUrl": "https://customer-demo.cloudflarestream.com/signed_jwt_token/manifest/video.m3u8",
                  "playbackTokenExpiresInSeconds": 3600,
                  "thumbnailUrl": "https://customer-demo.cloudflarestream.com/signed_jwt_token/thumbnails/thumbnail.jpg",
                  "durationSeconds": 5400,
                  "subtitles": [
                    {
                      "id": "sub-ur",
                      "language_code": "ur",
                      "label": "Urdu",
                      "vtt_url": "https://zpw.supabase.co/storage/v1/object/public/subtitles-vtt/va-101/ur.vtt",
                      "is_default": true
                    }
                  ],
                  "audioTracks": [
                    {
                      "id": "aud-ur",
                      "language_code": "ur",
                      "label": "Urdu Original 5.1",
                      "codec": "aac",
                      "channels": 6,
                      "is_default": true
                    }
                  ],
                  "resumeSession": {
                    "position_seconds": 1245.5,
                    "progress_ratio": 0.23,
                    "selected_subtitle_lang": "ur",
                    "selected_audio_lang": "ur"
                  }
                }
            """.trimIndent()
            exchange.sendResponseHeaders(200, ok.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(ok.toByteArray()) }
        }
        server.createContext("/functions/v1/sync-playback-progress") { exchange ->
            val ok = """{"status":"synced","progressRatio":0.45,"isCompleted":false}"""
            exchange.sendResponseHeaders(200, ok.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(ok.toByteArray()) }
        }
        server.start()

        try {
            val baseUrl = "http://127.0.0.1:${server.address.port}"
            val client = ZpwSupabaseClient(
                BackendEnvironmentConfig(
                    environment = "test",
                    supabaseUrl = baseUrl,
                    supabasePublishableKey = "sb_publishable_test",
                    allowLocalhostHttpForTest = true
                )
            )

            val connectivity = client.checkConnectivity()
            assertTrue(connectivity.supabaseConfigured)
            assertTrue(connectivity.supabaseReachable)

            val signInResult = client.signInWithPassword("viewer@zpw.pk", "password123")
            assertTrue(signInResult is BackendResult.Success)
            val session = (signInResult as BackendResult.Success).data
            assertEquals("jwt_viewer_123", session.accessToken)

            val uploadReq = VideoUploadRequest(
                contentId = "zindabad-pakistan",
                assetCategory = ContentCategory.Movie,
                filename = "zindabad.mp4",
                rights = ContentRightsMetadata(
                    ownershipType = RightsOwnershipType.OriginalZpw,
                    rightsHolder = "ZINDAPAKWATCH Studios",
                    rightsVerified = true
                )
            )
            val viewerUpload = client.requestUploadTicket(session.accessToken, uploadReq)
            assertTrue(viewerUpload is BackendResult.Failure)
            assertEquals(403, (viewerUpload as BackendResult.Failure).code)

            val adminUpload = client.requestUploadTicket("jwt_admin_999", uploadReq)
            assertTrue(adminUpload is BackendResult.Success)
            assertEquals("cf-uid-202", (adminUpload as BackendResult.Success).data.cloudflareUid)

            val playbackAuth = client.requestPlaybackAuthorization(session.accessToken, "va-101")
            assertTrue(playbackAuth is BackendResult.Success)
            val dto = (playbackAuth as BackendResult.Success).data
            assertEquals(3600, dto.playbackTokenExpiresInSeconds)
            assertEquals(1, dto.subtitles.size)
            assertEquals("ur", dto.subtitles.first().languageCode)
            assertEquals(1, dto.audioTracks.size)
            assertNotNull(dto.resumeSession)
            assertEquals(1245.5, dto.resumeSession!!.positionSeconds, 0.01)

            val prepared = HlsPlaybackPreparation.prepareStream(dto, HlsEngineStrategy.NativeAndroidMedia3Hls)
            assertTrue(prepared.isSuccess)
            assertTrue(prepared.getOrThrow().isSignedTokenStream)

            val syncResult = client.syncPlaybackProgress(
                session.accessToken,
                PlaybackProgressSyncDto(
                    videoAssetId = "va-101",
                    contentId = "zindabad-pakistan",
                    positionSeconds = 1800.0,
                    durationSeconds = 5400.0
                )
            )
            assertTrue(syncResult is BackendResult.Success)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `hls preparation rejects non-https or non-m3u8 manifest urls and parses processing states`() {
        val badAuth = PlaybackAuthorizationDto(
            videoAssetId = "va-bad",
            hlsManifestUrl = "http://insecure.example.com/video.mp4",
            playbackTokenExpiresInSeconds = 60,
            thumbnailUrl = null,
            durationSeconds = 120.0,
            subtitles = emptyList(),
            audioTracks = emptyList(),
            resumeSession = null
        )
        assertTrue(HlsPlaybackPreparation.prepareStream(badAuth).isFailure)
        assertEquals(VideoProcessingState.Encoding, VideoProcessingState.fromApi("encoding"))
        assertEquals(VideoProcessingState.Ready, VideoProcessingState.fromApi("ready"))
    }
}
