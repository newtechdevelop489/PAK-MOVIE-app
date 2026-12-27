package com.example

import com.example.data.firebase.SocialPageDoc
import com.example.data.firebase.SocialPlatform
import com.example.data.firebase.SocialUrlValidator
import com.example.ui.screens.admin.AdminSection
import com.example.ui.state.ZpwUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialPagesAndAutoPublishTest {

    @Test
    fun detectFromUrlIdentifiesMajorPlatforms() {
        assertEquals(SocialPlatform.YOUTUBE, SocialPlatform.detectFromUrl("https://www.youtube.com/@zindapakwatch"))
        assertEquals(SocialPlatform.YOUTUBE, SocialPlatform.detectFromUrl("https://youtu.be/abc123"))
        assertEquals(SocialPlatform.INSTAGRAM, SocialPlatform.detectFromUrl("https://instagram.com/zindapakwatch"))
        assertEquals(SocialPlatform.TIKTOK, SocialPlatform.detectFromUrl("https://www.tiktok.com/@zindapakwatch"))
        assertEquals(SocialPlatform.FACEBOOK, SocialPlatform.detectFromUrl("https://www.facebook.com/zindapakwatch"))
        assertEquals(SocialPlatform.X_TWITTER, SocialPlatform.detectFromUrl("https://x.com/zindapakwatch"))
        assertEquals(SocialPlatform.X_TWITTER, SocialPlatform.detectFromUrl("https://twitter.com/zindapakwatch"))
        assertEquals(SocialPlatform.THREADS, SocialPlatform.detectFromUrl("https://www.threads.net/@zindapakwatch"))
        assertEquals(SocialPlatform.LINKEDIN, SocialPlatform.detectFromUrl("https://www.linkedin.com/company/zindapakwatch"))
        assertEquals(SocialPlatform.TELEGRAM, SocialPlatform.detectFromUrl("https://t.me/zindapakwatch"))
        assertEquals(SocialPlatform.TELEGRAM, SocialPlatform.detectFromUrl("https://telegram.me/zindapakwatch"))
        assertEquals(SocialPlatform.WHATSAPP, SocialPlatform.detectFromUrl("https://whatsapp.com/channel/0029Va12345"))
        assertEquals(SocialPlatform.WHATSAPP, SocialPlatform.detectFromUrl("https://wa.me/923001234567"))
        assertEquals(SocialPlatform.SNAPCHAT, SocialPlatform.detectFromUrl("https://www.snapchat.com/add/zpw"))
        assertEquals(SocialPlatform.DISCORD, SocialPlatform.detectFromUrl("https://discord.gg/zindapakwatch"))
        assertEquals(SocialPlatform.BLUESKY, SocialPlatform.detectFromUrl("https://bsky.app/profile/zpw.bsky.social"))
        assertEquals(SocialPlatform.REDDIT, SocialPlatform.detectFromUrl("https://www.reddit.com/r/zindapakwatch"))
        assertEquals(SocialPlatform.MASTODON, SocialPlatform.detectFromUrl("https://mastodon.social/@zpw"))
        assertEquals(SocialPlatform.TWITCH, SocialPlatform.detectFromUrl("https://www.twitch.tv/zpw"))
        assertEquals(SocialPlatform.KICK, SocialPlatform.detectFromUrl("https://kick.com/zpw"))
        assertEquals(SocialPlatform.LETTERBOXD, SocialPlatform.detectFromUrl("https://letterboxd.com/zpw"))
        assertEquals(SocialPlatform.IMDB, SocialPlatform.detectFromUrl("https://www.imdb.com/name/nm12345"))
        assertEquals(SocialPlatform.SNACKVIDEO, SocialPlatform.detectFromUrl("https://www.snackvideo.com/@zpw"))
        assertEquals(SocialPlatform.LIKEE, SocialPlatform.detectFromUrl("https://likee.video/@zpw"))
        assertEquals(SocialPlatform.SIGNAL, SocialPlatform.detectFromUrl("https://signal.group/#zpw"))
        assertEquals(SocialPlatform.BEREAL, SocialPlatform.detectFromUrl("https://bere.al/zpw"))
        assertEquals(SocialPlatform.LEMON8, SocialPlatform.detectFromUrl("https://www.lemon8-app.com/@zpw"))
        assertEquals(SocialPlatform.WEBSITE_RSS, SocialPlatform.detectFromUrl("https://zindapakwatch.pk/updates"))
        assertTrue(SocialPlatform.entries.size >= 39)
    }

    @Test
    fun httpsValidatorAcceptsValidAndRejectsUnsafeUrls() {
        assertNotNull(SocialUrlValidator.normalizeAndValidateHttpsUrl("https://www.youtube.com/@zindapakwatch"))
        assertNotNull(SocialUrlValidator.normalizeAndValidateHttpsUrl("https://t.me/zindapakwatch"))
        assertEquals(
            "https://instagram.com/zpw",
            SocialUrlValidator.normalizeAndValidateHttpsUrl("  https://instagram.com/zpw  ")
        )
        assertNull(SocialUrlValidator.normalizeAndValidateHttpsUrl(""))
        assertNull(SocialUrlValidator.normalizeAndValidateHttpsUrl("http://instagram.com/zpw"))
        assertNull(SocialUrlValidator.normalizeAndValidateHttpsUrl("javascript:alert(1)"))
        assertNull(SocialUrlValidator.normalizeAndValidateHttpsUrl("https://localhost/test"))
        assertNull(SocialUrlValidator.normalizeAndValidateHttpsUrl("https://bad host.com/page"))
        assertNull(SocialUrlValidator.normalizeAndValidateHttpsUrl("https://user:pass@example.com/page"))
    }

    @Test
    fun autoPublishCooldownRespectsEnabledAndElapsedTime() {
        val oneHourMs = 3_600_000L
        val now = 1_700_000_000_000L

        assertFalse(
            SocialUrlValidator.isDueForAutoPublish(
                autoPublishEnabled = false,
                lastPublishedAtMs = 0L,
                cadenceHours = 24,
                nowMs = now
            )
        )
        assertTrue(
            SocialUrlValidator.isDueForAutoPublish(
                autoPublishEnabled = true,
                lastPublishedAtMs = 0L,
                cadenceHours = 24,
                nowMs = now
            )
        )
        assertFalse(
            SocialUrlValidator.isDueForAutoPublish(
                autoPublishEnabled = true,
                lastPublishedAtMs = now - 6 * oneHourMs,
                cadenceHours = 24,
                nowMs = now
            )
        )
        assertTrue(
            SocialUrlValidator.isDueForAutoPublish(
                autoPublishEnabled = true,
                lastPublishedAtMs = now - 24 * oneHourMs,
                cadenceHours = 24,
                nowMs = now
            )
        )
        val page = SocialPageDoc(
            label = "Official TG",
            platform = SocialPlatform.TELEGRAM.id,
            pageUrl = "https://t.me/zindapakwatch",
            autoPublishEnabled = true,
            cadenceHours = 12,
            lastPublishedAtMs = now - 13 * oneHourMs
        )
        assertTrue(page.isDueForAutoPublish(now))
    }

    @Test
    fun movieEqualizerPresetsComputeClampedLevelsAndLabels() {
        val cinema = com.example.player.ZpwEqPreset.computeBandLevelsMb(
            preset = com.example.player.ZpwEqPreset.CINEMA,
            bandCount = 5,
            minMb = -1500,
            maxMb = 1500
        )
        assertEquals(5, cinema.size)
        assertTrue(cinema.all { it in -1500..1500 })
        assertTrue(cinema.first() > 0) // warm bass boost

        val flat = com.example.player.ZpwEqPreset.computeBandLevelsMb(
            preset = com.example.player.ZpwEqPreset.FLAT,
            bandCount = 5,
            minMb = -1500,
            maxMb = 1500
        )
        assertTrue(flat.all { it == 0 })

        assertEquals("60 Hz", com.example.player.ZpwEqPreset.formatFrequencyHz(60_000))
        assertEquals("3.6 kHz", com.example.player.ZpwEqPreset.formatFrequencyHz(3_600_000))
        assertEquals("+4.5 dB", com.example.player.ZpwEqPreset.formatGainDb(450))
        assertEquals("-3.0 dB", com.example.player.ZpwEqPreset.formatGainDb(-300))
    }

    @Test
    fun systemSelfTestVerifiesAllTwelveSubsystemsAndReportsCleanScore() {
        val orchestrator = com.example.data.ai.ZpwAiOrchestrator()
        val agents = com.example.data.ai.AiAgentId.entries.associateWith {
            com.example.data.ai.AgentControlState(it)
        }
        val ctx = com.example.data.ai.OrchestratorContextSnapshot(
            movies = emptyList(),
            builtInMovieCount = 5,
            adminPolicy = com.example.data.firebase.AdminPolicyDoc(
                maxAdmins = 1,
                hlsStreamEnabled = true,
                hlsRequireSignedTokens = true
            ),
            adminSeats = listOf(com.example.data.firebase.AdminSeatDoc(uid = "owner_1", seatNumber = 1)),
            isServerOnline = true,
            serverLatencyMs = 42L,
            telemetry = com.example.data.telemetry.PerformanceTelemetrySnapshot(),
            network = com.example.data.telemetry.NetworkSnapshot(),
            totalWatchlistItems = 2,
            totalOfflineDownloads = 1,
            totalReviews = 3,
            recentErrorsCount = 0
        )
        val report = orchestrator.runFullSystemSelfTest(
            agents = agents,
            ctx = ctx,
            linkedSocialPagesCount = 2
        )
        assertEquals(18, report.items.size)
        assertEquals(18, report.passedCount)
        assertEquals(0, report.failedCount)
        assertEquals(100, report.overallScorePercent)
    }

    @Test
    fun maxHdAdvisorRespectsDeviceDisplayCodecWifiAndMeteredCaps() {
        // 4K display + 4K HW decoder + strong unmetered Wi-Fi => 4K UHD (2160p)
        val full4k = com.example.player.ZpwDeviceQualityAdvisor.computeReport(
            displayMaxHeightPx = 2160,
            codecMaxHeightPx = 2160,
            isLowRamDevice = false,
            supportsHevcHardware = true,
            supportsAv1Hardware = true,
            isConnected = true,
            isWifiConnected = true,
            isMetered = false,
            transportLabel = "Wi-Fi",
            downstreamKbps = 45_000,
            wifiLinkMbps = 433
        )
        assertEquals(2160, full4k.effectiveMaxHeightPx)
        assertTrue(full4k.is4kReady)

        // 4K phone on metered cellular => capped to 720p saver
        val cellularCap = com.example.player.ZpwDeviceQualityAdvisor.computeReport(
            displayMaxHeightPx = 2160,
            codecMaxHeightPx = 2160,
            isLowRamDevice = false,
            supportsHevcHardware = true,
            supportsAv1Hardware = false,
            isConnected = true,
            isWifiConnected = false,
            isMetered = true,
            transportLabel = "Cellular",
            downstreamKbps = 9_000
        )
        assertEquals(720, cellularCap.effectiveMaxHeightPx)
        assertFalse(cellularCap.is4kReady)

        // 1080p display on super-fast Wi-Fi => capped to 1080p display ceiling
        val displayCap = com.example.player.ZpwDeviceQualityAdvisor.computeReport(
            displayMaxHeightPx = 1080,
            codecMaxHeightPx = 2160,
            isLowRamDevice = false,
            supportsHevcHardware = true,
            supportsAv1Hardware = false,
            isConnected = true,
            isWifiConnected = true,
            isMetered = false,
            transportLabel = "Wi-Fi",
            downstreamKbps = 80_000
        )
        assertEquals(1080, displayCap.effectiveMaxHeightPx)

        // Low-RAM device => capped to 720p max
        val lowRamCap = com.example.player.ZpwDeviceQualityAdvisor.computeReport(
            displayMaxHeightPx = 1080,
            codecMaxHeightPx = 1080,
            isLowRamDevice = true,
            supportsHevcHardware = false,
            supportsAv1Hardware = false,
            isConnected = true,
            isWifiConnected = true,
            isMetered = false,
            transportLabel = "Wi-Fi",
            downstreamKbps = 50_000
        )
        assertEquals(720, lowRamCap.effectiveMaxHeightPx)
    }

    @Test
    fun languageCatalogHasFortyPlusPacksWithEnglishPrimaryAndRtlSupport() {
        val catalog = com.example.ui.i18n.ZpwLanguageCatalog
        assertTrue(catalog.allPacks.size >= 40)
        assertEquals("en", catalog.defaultPack.code)
        assertTrue(catalog.defaultPack.isPrimaryDefault)
        assertEquals("en", catalog.allPacks.first().code)

        val urdu = catalog.findByCode("ur")
        assertTrue(urdu.isRtl)
        assertEquals("ہوم", urdu.strings.navHome)

        val arabic = catalog.findByCode("ar")
        assertTrue(arabic.isRtl)

        val unknown = catalog.findByCode("xx-unknown")
        assertEquals("en", unknown.code)

        val pakFiltered = catalog.filterPacks("", "Pakistan")
        assertTrue(pakFiltered.any { it.code == "ur" })
        assertTrue(pakFiltered.any { it.code == "pa" })
    }

    @Test
    fun serverClusterManagerProvidesFailoverAndCircuitBreakerAndHttpsValidation() {
        val cluster = com.example.data.network.ZpwServerClusterManager
        val summary = cluster.summary.value
        assertTrue(summary.totalNodes >= 12)
        val failoverUrls = cluster.getRankedFailoverUrls()
        assertTrue(failoverUrls.size >= 8)
        assertTrue(failoverUrls.all { it.startsWith("https://") })

        // Reject non-HTTPS custom server
        val rejected = cluster.addCustomServerNode("Bad HTTP", "EU", "http://example.com/live.m3u8")
        assertTrue(rejected.isFailure)

        // Circuit breaker: 2 failures skip that URL
        val target = failoverUrls.first()
        cluster.recordPlaybackFailure(target, nowMs = 1_000L)
        cluster.recordPlaybackFailure(target, nowMs = 1_001L)
        val rankedAfterFailure = cluster.getRankedFailoverUrls(nowMs = 2_000L)
        assertFalse(rankedAfterFailure.contains(target))

        // Recovery restores node health
        cluster.recordPlaybackSuccess(target, latencyMs = 120L, nowMs = 3_000L)
        assertTrue(cluster.getRankedFailoverUrls(nowMs = 3_000L).contains(target))
    }

    @Test
    fun adminSectionAndUiStateDefaultsAreValid() {
        assertTrue(AdminSection.entries.contains(AdminSection.SOCIAL_PAGES))
        val state = ZpwUiState()
        assertTrue(state.socialPages.isEmpty())
        assertTrue(state.socialAiPosts.isEmpty())
        assertFalse(state.isSocialAiBusy)
        assertEquals("en", state.preferences.languageCode)
        assertEquals("Auto", state.preferences.preferredQualityMode)
        assertTrue(state.serverCluster.totalNodes >= 12)
    }
}
