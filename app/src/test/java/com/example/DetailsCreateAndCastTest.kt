package com.example

import com.example.player.CastProtocol
import com.example.player.TvCastDeviceKind
import com.example.player.TvCastUiState
import com.example.player.ZpwTvCastHelpers
import com.example.ui.components.ZpwCreateTab
import com.example.ui.state.StepOnePlaceholderCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailsCreateAndCastTest {

    @Test
    fun `featured movie and series catalog items include cast, tags, director, and HTTPS stream`() {
        val coreItems = listOf(StepOnePlaceholderCatalog.heroFeaturedSlot) +
            StepOnePlaceholderCatalog.movieSlots +
            StepOnePlaceholderCatalog.seriesSlots

        assertTrue(coreItems.isNotEmpty())
        coreItems.forEach { slot ->
            assertTrue("${slot.id} should have cast members", slot.castList.isNotEmpty())
            assertTrue("${slot.id} should have tags", slot.tags.isNotEmpty())
            assertTrue("${slot.id} should have directorOrCreator", slot.directorOrCreator.isNotBlank())
            assertTrue("${slot.id} should have a non-blank synopsis", slot.description.isNotBlank())
            assertTrue(
                "${slot.id} should link to an https stream for player & TV cast",
                slot.hlsManifestUrl.startsWith("https://")
            )
        }
    }

    @Test
    fun `tv cast helpers resolve MIME types, validate URLs, and format share text`() {
        assertEquals(
            "application/x-mpegURL",
            ZpwTvCastHelpers.buildCastMimeType("https://cdn.example.com/movie/master.m3u8")
        )
        assertEquals(
            "application/dash+xml",
            ZpwTvCastHelpers.buildCastMimeType("https://cdn.example.com/movie/manifest.mpd")
        )
        assertEquals(
            "video/mp4",
            ZpwTvCastHelpers.buildCastMimeType("https://cdn.example.com/clip.mp4")
        )
        assertEquals(
            "video/webm",
            ZpwTvCastHelpers.buildCastMimeType("https://cdn.example.com/clip.webm")
        )
        assertEquals(
            "video/*",
            ZpwTvCastHelpers.buildCastMimeType("https://cdn.example.com/stream")
        )

        assertNotNull(ZpwTvCastHelpers.validHttpsStreamUrlOrNull("https://cdn.example.com/a.m3u8"))
        assertNull(ZpwTvCastHelpers.validHttpsStreamUrlOrNull("   "))
        assertNull(ZpwTvCastHelpers.validHttpsStreamUrlOrNull("file:///storage/emulated/0/a.mp4"))

        val shareWithUrl = ZpwTvCastHelpers.buildCastShareText("Lahore Dusk", "https://example.com/stream.m3u8")
        assertTrue(shareWithUrl.contains("Lahore Dusk"))
        assertTrue(shareWithUrl.contains("https://example.com/stream.m3u8"))

        val shareWithoutUrl = ZpwTvCastHelpers.buildCastShareText("Lahore Dusk", "")
        assertTrue(shareWithoutUrl.contains("Lahore Dusk"))
        assertFalse(shareWithoutUrl.contains("http"))
    }

    @Test
    fun `tv cast route classification and protocol detection work accurately`() {
        assertEquals(
            TvCastDeviceKind.EXTERNAL_DISPLAY,
            ZpwTvCastHelpers.classifyRouteKind("HDMI Display", hasPresentationDisplay = true)
        )
        assertEquals(
            TvCastDeviceKind.WIRELESS_DISPLAY,
            ZpwTvCastHelpers.classifyRouteKind("Living Room Smart TV", hasPresentationDisplay = false)
        )
        assertEquals(
            TvCastDeviceKind.AUDIO_VIDEO_ROUTE,
            ZpwTvCastHelpers.classifyRouteKind("Studio Speaker", hasPresentationDisplay = false)
        )

        assertEquals(CastProtocol.CHROMECAST, ZpwTvCastHelpers.classifyProtocolFromServiceType("_googlecast._tcp."))
        assertEquals(CastProtocol.AIRPLAY, ZpwTvCastHelpers.classifyProtocolFromServiceType("_airplay._tcp."))
        assertEquals(CastProtocol.DLNA, ZpwTvCastHelpers.classifyProtocolFromServiceType("_amzn-wplay._tcp."))
        assertEquals(CastProtocol.DLNA, ZpwTvCastHelpers.classifyProtocolFromServiceType("urn:schemas-upnp-org:service:AVTransport:1"))
        assertEquals(CastProtocol.SYSTEM, ZpwTvCastHelpers.classifyProtocolFromServiceType("_custom._tcp."))

        assertEquals(CastProtocol.CHROMECAST, ZpwTvCastHelpers.classifyProtocolFromName("Bedroom Google TV", false))
        assertEquals(CastProtocol.AIRPLAY, ZpwTvCastHelpers.classifyProtocolFromName("Apple TV 4K", false))
        assertEquals(CastProtocol.HDMI, ZpwTvCastHelpers.classifyProtocolFromName("HDMI Display", true))
        assertEquals(CastProtocol.MIRACAST, ZpwTvCastHelpers.classifyProtocolFromName("Samsung Smart View", false))

        assertFalse(TvCastUiState(connectedRouteName = null).isCasting)
        assertFalse(TvCastUiState(connectedRouteName = "  ").isCasting)
        assertTrue(TvCastUiState(connectedRouteName = "Samsung 65\" TV").isCasting)
        assertFalse(TvCastUiState(activeDlnaControlUrl = null).hasDirectDlnaControl)
        assertTrue(TvCastUiState(activeDlnaControlUrl = "http://192.168.1.25:8008/control/av").hasDirectDlnaControl)
    }

    @Test
    fun `ssdp response and dlna device xml parsers extract location, name, and controlURL`() {
        val rawSsdp = """
            HTTP/1.1 200 OK
            CACHE-CONTROL: max-age=1800
            location: http://192.168.1.40:52235/dmr/SamsungMRDesc.xml
            ST: urn:schemas-upnp-org:service:AVTransport:1
            USN: uuid:1234-5678::urn:schemas-upnp-org:service:AVTransport:1
            SERVER: Linux/4.9 UPnP/1.0 Samsung/1.0
        """.trimIndent()

        val parsed = ZpwTvCastHelpers.parseSsdpResponse(rawSsdp)
        assertNotNull(parsed)
        assertEquals("http://192.168.1.40:52235/dmr/SamsungMRDesc.xml", parsed?.locationUrl)
        assertTrue(parsed?.searchTarget.orEmpty().contains("AVTransport"))
        assertNull(ZpwTvCastHelpers.parseSsdpResponse("HTTP/1.1 200 OK\r\nSERVER: Foo\r\n\r\n"))

        val xml = """
            <root>
              <device>
                <friendlyName>Lounge OLED TV</friendlyName>
                <serviceList>
                  <service>
                    <serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType>
                    <controlURL>/upnp/control/render</controlURL>
                  </service>
                  <service>
                    <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                    <controlURL>/upnp/control/avtransport</controlURL>
                  </service>
                </serviceList>
              </device>
            </root>
        """.trimIndent()

        val (friendlyName, controlUrl) = ZpwTvCastHelpers.parseDlnaFriendlyNameAndControlUrl(
            xml,
            "http://192.168.1.40:52235/dmr/SamsungMRDesc.xml"
        )
        assertEquals("Lounge OLED TV", friendlyName)
        assertEquals("http://192.168.1.40:52235/upnp/control/avtransport", controlUrl)
    }

    @Test
    fun `dlna soap xml builders escape special characters and format playback controls`() {
        val setUri = ZpwTvCastHelpers.buildDlnaSetUriSoap(
            streamUrl = "https://cdn.example.com/live.m3u8?a=1&b=2",
            title = "Tom & Jerry <HD>",
            mimeType = "application/x-mpegURL"
        )
        assertTrue(setUri.contains("SetAVTransportURI"))
        assertTrue(setUri.contains("a=1&amp;b=2"))
        assertFalse(setUri.contains("<HD>"))

        assertTrue(ZpwTvCastHelpers.buildDlnaPlaySoap().contains("<u:Play"))
        assertTrue(ZpwTvCastHelpers.buildDlnaPauseSoap().contains("<u:Pause"))
        assertTrue(ZpwTvCastHelpers.buildDlnaStopSoap().contains("<u:Stop"))
        assertTrue(ZpwTvCastHelpers.buildDlnaSeekSoap(3_723_000L).contains("<Target>01:02:03</Target>"))
        assertTrue(ZpwTvCastHelpers.buildDlnaSetVolumeSoap(150).contains("<DesiredVolume>100</DesiredVolume>"))
        assertTrue(ZpwTvCastHelpers.buildDlnaSetVolumeSoap(-5).contains("<DesiredVolume>0</DesiredVolume>"))

        assertEquals("00:00", ZpwTvCastHelpers.formatCastTimeMs(-500L))
        assertEquals("02:05", ZpwTvCastHelpers.formatCastTimeMs(125_000L))
        assertEquals("1:02:03", ZpwTvCastHelpers.formatCastTimeMs(3_723_000L))
    }

    @Test
    fun `create hub exposes Short, Movie, and Documentary upload tabs`() {
        val labels = ZpwCreateTab.entries.map { it.label }
        assertEquals(listOf("Short", "Movie", "Documentary"), labels)
    }
}
