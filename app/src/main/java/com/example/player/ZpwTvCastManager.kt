package com.example.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.provider.Settings
import android.view.Display
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

enum class TvCastDeviceKind(val label: String) {
    WIRELESS_DISPLAY("Wireless Display / Miracast"),
    EXTERNAL_DISPLAY("HDMI / External Display"),
    AUDIO_VIDEO_ROUTE("TV / Cast Route")
}

enum class CastProtocol(val label: String) {
    CHROMECAST("Chromecast"),
    AIRPLAY("AirPlay"),
    DLNA("DLNA"),
    MIRACAST("Miracast"),
    HDMI("HDMI"),
    SYSTEM("TV Route")
}

data class SsdpDeviceInfo(
    val locationUrl: String,
    val searchTarget: String,
    val usn: String,
    val server: String
)

data class DiscoveredCastRoute(
    val id: String,
    val name: String,
    val description: String,
    val kind: TvCastDeviceKind,
    val isSelected: Boolean,
    val isLiveSystemRoute: Boolean = true,
    val protocol: CastProtocol = CastProtocol.SYSTEM,
    val hostAddress: String? = null,
    val port: Int? = null,
    val dlnaLocationUrl: String? = null,
    val dlnaControlUrl: String? = null,
    val canDirectControl: Boolean = false
)

data class TvCastUiState(
    val isScanning: Boolean = false,
    val isLanScanning: Boolean = false,
    val routes: List<DiscoveredCastRoute> = emptyList(),
    val connectedRouteId: String? = null,
    val connectedRouteName: String? = null,
    val connectedProtocol: CastProtocol? = null,
    val activeDlnaControlUrl: String? = null,
    val lastMessage: String? = null,
    val lastError: String? = null
) {
    val isCasting: Boolean get() = !connectedRouteName.isNullOrBlank()
    val hasDirectDlnaControl: Boolean get() = !activeDlnaControlUrl.isNullOrBlank()
}

/**
 * Pure-Kotlin helpers for TV Cast MIME resolution, stream URL validation,
 * protocol classification, SSDP response parsing, DLNA AVTransport SOAP XML
 * builders, and time formatting. Kept pure for JVM unit testing.
 */
object ZpwTvCastHelpers {
    private const val AV_TRANSPORT_URN = "urn:schemas-upnp-org:service:AVTransport:1"
    private const val RENDERING_CONTROL_URN = "urn:schemas-upnp-org:service:RenderingControl:1"

    fun buildCastMimeType(streamUrl: String): String {
        val clean = streamUrl.trim().lowercase()
        return when {
            clean.contains(".m3u8") || clean.contains("m3u8") -> "application/x-mpegURL"
            clean.contains(".mpd") -> "application/dash+xml"
            clean.endsWith(".mp4") -> "video/mp4"
            clean.endsWith(".webm") -> "video/webm"
            else -> "video/*"
        }
    }

    fun validHttpsStreamUrlOrNull(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            null
        }
    }

    fun buildCastShareText(title: String, streamUrl: String): String {
        val safeTitle = title.trim().ifBlank { "ZindaPakWatch Title" }
        val url = validHttpsStreamUrlOrNull(streamUrl)
        return if (url != null) {
            "Watch $safeTitle on ZindaPakWatch:\n$url"
        } else {
            "Watch $safeTitle on ZindaPakWatch — open in the ZindaPakWatch app."
        }
    }

    fun classifyRouteKind(routeName: String, hasPresentationDisplay: Boolean): TvCastDeviceKind {
        val lower = routeName.lowercase()
        return when {
            hasPresentationDisplay && (lower.contains("hdmi") || lower.contains("dp") || lower.contains("wired")) ->
                TvCastDeviceKind.EXTERNAL_DISPLAY
            hasPresentationDisplay || lower.contains("miracast") || lower.contains("wireless") ||
                lower.contains("tv") || lower.contains("cast") || lower.contains("chromecast") ||
                lower.contains("airplay") || lower.contains("dlna") || lower.contains("screen") ->
                TvCastDeviceKind.WIRELESS_DISPLAY
            else -> TvCastDeviceKind.AUDIO_VIDEO_ROUTE
        }
    }

    fun classifyProtocolFromServiceType(serviceType: String): CastProtocol {
        val lower = serviceType.trim().lowercase()
        return when {
            lower.contains("_googlecast") || lower.contains("_googlezone") || lower.contains("chromecast") ->
                CastProtocol.CHROMECAST
            lower.contains("_airplay") || lower.contains("_raop") || lower.contains("airplay") ->
                CastProtocol.AIRPLAY
            lower.contains("_amzn-wplay") || lower.contains("upnp") || lower.contains("dlna") ||
                lower.contains("avtransport") -> CastProtocol.DLNA
            lower.contains("miracast") || lower.contains("wfd") -> CastProtocol.MIRACAST
            else -> CastProtocol.SYSTEM
        }
    }

    fun classifyProtocolFromName(routeName: String, hasPresentationDisplay: Boolean): CastProtocol {
        val lower = routeName.lowercase()
        return when {
            hasPresentationDisplay && (lower.contains("hdmi") || lower.contains("dp") || lower.contains("wired")) ->
                CastProtocol.HDMI
            lower.contains("chromecast") || lower.contains("google tv") || lower.contains("android tv") ->
                CastProtocol.CHROMECAST
            lower.contains("airplay") || lower.contains("apple tv") ->
                CastProtocol.AIRPLAY
            lower.contains("dlna") || lower.contains("upnp") ->
                CastProtocol.DLNA
            lower.contains("miracast") || lower.contains("wireless display") || lower.contains("smart view") ->
                CastProtocol.MIRACAST
            else -> CastProtocol.SYSTEM
        }
    }

    fun parseSsdpResponse(rawText: String): SsdpDeviceInfo? {
        if (rawText.isBlank()) return null
        val headers = mutableMapOf<String, String>()
        rawText.lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim().uppercase(Locale.US)
                val value = line.substring(idx + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    headers[key] = value
                }
            }
        }
        val location = headers["LOCATION"]?.let { validHttpsStreamUrlOrNull(it) } ?: return null
        return SsdpDeviceInfo(
            locationUrl = location,
            searchTarget = headers["ST"].orEmpty(),
            usn = headers["USN"].orEmpty(),
            server = headers["SERVER"].orEmpty()
        )
    }

    /**
     * Extracts `<friendlyName>` and the AVTransport `<controlURL>` from a UPnP/DLNA device XML description.
     */
    fun parseDlnaFriendlyNameAndControlUrl(deviceXml: String, locationUrl: String): Pair<String?, String?> {
        if (deviceXml.isBlank()) return null to null
        val friendlyName = Regex("<friendlyName[^>]*>([^<]+)</friendlyName>", RegexOption.IGNORE_CASE)
            .find(deviceXml)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        val serviceBlocks = Regex("<service[^>]*>([\\s\\S]*?)</service>", RegexOption.IGNORE_CASE)
            .findAll(deviceXml)
        var rawControlUrl: String? = null
        for (match in serviceBlocks) {
            val block = match.groupValues.getOrNull(1).orEmpty()
            if (block.contains("AVTransport", ignoreCase = true)) {
                rawControlUrl = Regex("<controlURL[^>]*>([^<]+)</controlURL>", RegexOption.IGNORE_CASE)
                    .find(block)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                if (rawControlUrl != null) break
            }
        }
        val resolvedControlUrl = rawControlUrl?.let { resolveAgainstLocation(locationUrl, it) }
        return friendlyName to resolvedControlUrl
    }

    private fun resolveAgainstLocation(locationUrl: String, controlPath: String): String? {
        return runCatching {
            val base = URI(locationUrl)
            val resolved = base.resolve(controlPath).toString()
            validHttpsStreamUrlOrNull(resolved)
        }.getOrNull()
    }

    fun formatCastTimeMs(ms: Long): String {
        val safeSec = (ms.coerceAtLeast(0L) / 1000L)
        val hours = safeSec / 3600L
        val mins = (safeSec % 3600L) / 60L
        val secs = safeSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun wrapSoapEnvelope(bodyInner: String): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
        append("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" ")
        append("s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">")
        append("<s:Body>")
        append(bodyInner)
        append("</s:Body></s:Envelope>")
    }

    fun buildDlnaSetUriSoap(streamUrl: String, title: String, mimeType: String): String {
        val safeUrl = escapeXml(streamUrl.trim())
        val safeTitle = escapeXml(title.trim().ifBlank { "ZindaPakWatch" })
        val safeMime = escapeXml(mimeType.trim().ifBlank { "video/*" })
        val didl = escapeXml(
            "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" " +
                "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" " +
                "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">" +
                "<item id=\"1\" parentID=\"0\" restricted=\"1\">" +
                "<dc:title>$safeTitle</dc:title>" +
                "<upnp:class>object.item.videoItem.movie</upnp:class>" +
                "<res protocolInfo=\"http-get:*:$safeMime:*\">$safeUrl</res>" +
                "</item></DIDL-Lite>"
        )
        return wrapSoapEnvelope(
            "<u:SetAVTransportURI xmlns:u=\"$AV_TRANSPORT_URN\">" +
                "<InstanceID>0</InstanceID>" +
                "<CurrentURI>$safeUrl</CurrentURI>" +
                "<CurrentURIMetaData>$didl</CurrentURIMetaData>" +
                "</u:SetAVTransportURI>"
        )
    }

    fun buildDlnaPlaySoap(): String = wrapSoapEnvelope(
        "<u:Play xmlns:u=\"$AV_TRANSPORT_URN\"><InstanceID>0</InstanceID><Speed>1</Speed></u:Play>"
    )

    fun buildDlnaPauseSoap(): String = wrapSoapEnvelope(
        "<u:Pause xmlns:u=\"$AV_TRANSPORT_URN\"><InstanceID>0</InstanceID></u:Pause>"
    )

    fun buildDlnaStopSoap(): String = wrapSoapEnvelope(
        "<u:Stop xmlns:u=\"$AV_TRANSPORT_URN\"><InstanceID>0</InstanceID></u:Stop>"
    )

    fun buildDlnaSeekSoap(positionMs: Long): String {
        val safeSec = (positionMs.coerceAtLeast(0L) / 1000L)
        val hh = safeSec / 3600L
        val mm = (safeSec % 3600L) / 60L
        val ss = safeSec % 60L
        val relTime = String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss)
        return wrapSoapEnvelope(
            "<u:Seek xmlns:u=\"$AV_TRANSPORT_URN\">" +
                "<InstanceID>0</InstanceID>" +
                "<Unit>REL_TIME</Unit>" +
                "<Target>$relTime</Target>" +
                "</u:Seek>"
        )
    }

    fun buildDlnaSetVolumeSoap(volumePercent: Int): String {
        val clamped = volumePercent.coerceIn(0, 100)
        return wrapSoapEnvelope(
            "<u:SetVolume xmlns:u=\"$RENDERING_CONTROL_URN\">" +
                "<InstanceID>0</InstanceID>" +
                "<Channel>Master</Channel>" +
                "<DesiredVolume>$clamped</DesiredVolume>" +
                "</u:SetVolume>"
        )
    }
}

/**
 * Real Android TV Cast manager combining:
 * 1. Platform [MediaRouter] & [DisplayManager] (Miracast / Wireless Displays / HDMI)
 * 2. Platform [NsdManager] mDNS/DNS-SD discovery (`_googlecast._tcp.`, `_airplay._tcp.`, `_amzn-wplay._tcp.`)
 * 3. Real UPnP/DLNA SSDP `M-SEARCH` multicast discovery + `AVTransport` SOAP playback controls
 * 4. System Cast Settings, External Cast App chooser, Copy URL & Share Sheet
 *
 * Strictly zero fake/simulated TV devices.
 */
class ZpwTvCastManager(context: Context) {
    private val appContext = context.applicationContext
    private val mediaRouter = runCatching {
        appContext.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
    }.getOrNull()
    private val displayManager = runCatching {
        appContext.getSystemService(DisplayManager::class.java)
    }.getOrNull()
    private val nsdManager = runCatching {
        appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    }.getOrNull()
    private val wifiManager = runCatching {
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    }.getOrNull()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ssdpJob: Job? = null

    private val routeObjectMap = ConcurrentHashMap<String, MediaRouter.RouteInfo>()
    private val lanRoutesMap = ConcurrentHashMap<String, DiscoveredCastRoute>()
    private val nsdListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val resolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val isResolvingNsd = AtomicBoolean(false)

    private val _state = MutableStateFlow(TvCastUiState())
    val state: StateFlow<TvCastUiState> = _state.asStateFlow()

    private var callbackRegistered = false
    private var nsdRegistered = false

    private val nsdServiceTypes = listOf(
        "_googlecast._tcp.",
        "_airplay._tcp.",
        "_amzn-wplay._tcp."
    )

    private val routerCallback = object : MediaRouter.SimpleCallback() {
        override fun onRouteAdded(router: MediaRouter, info: MediaRouter.RouteInfo) {
            emitMergedRoutes()
        }

        override fun onRouteRemoved(router: MediaRouter, info: MediaRouter.RouteInfo) {
            emitMergedRoutes()
        }

        override fun onRouteChanged(router: MediaRouter, info: MediaRouter.RouteInfo) {
            emitMergedRoutes()
        }

        override fun onRouteSelected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) {
            emitMergedRoutes()
        }

        override fun onRouteUnselected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) {
            emitMergedRoutes()
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = emitMergedRoutes()
        override fun onDisplayRemoved(displayId: Int) = emitMergedRoutes()
        override fun onDisplayChanged(displayId: Int) = emitMergedRoutes()
    }

    fun startScanning() {
        if (!callbackRegistered) {
            runCatching {
                mediaRouter?.addCallback(
                    MediaRouter.ROUTE_TYPE_LIVE_VIDEO or MediaRouter.ROUTE_TYPE_LIVE_AUDIO,
                    routerCallback,
                    MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
                )
                displayManager?.registerDisplayListener(displayListener, null)
                callbackRegistered = true
            }
        }
        _state.update { it.copy(isScanning = true, lastMessage = null, lastError = null) }
        emitMergedRoutes()
        startLanDiscovery()
    }

    fun stopScanning() {
        if (callbackRegistered) {
            runCatching { mediaRouter?.removeCallback(routerCallback) }
            runCatching { displayManager?.unregisterDisplayListener(displayListener) }
            callbackRegistered = false
        }
        stopNsdDiscovery()
        ssdpJob?.cancel()
        ssdpJob = null
        _state.update { it.copy(isScanning = false, isLanScanning = false) }
    }

    fun refreshRoutes() {
        emitMergedRoutes()
        startLanDiscovery()
    }

    private fun startLanDiscovery() {
        startNsdDiscovery()
        startSsdpDiscovery()
    }

    private fun startNsdDiscovery() {
        val manager = nsdManager ?: return
        stopNsdDiscovery()
        nsdServiceTypes.forEach { serviceType ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(service: NsdServiceInfo) {
                    resolveQueue.add(service)
                    drainNsdResolveQueue()
                }

                override fun onServiceLost(service: NsdServiceInfo) {
                    val keyPrefix = "${service.serviceType}_${service.serviceName}".lowercase(Locale.US)
                    lanRoutesMap.keys.removeAll { it.lowercase(Locale.US).contains(keyPrefix) }
                    emitMergedRoutes()
                }

                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    runCatching { manager.stopServiceDiscovery(this) }
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    runCatching { manager.stopServiceDiscovery(this) }
                }
            }
            val started = runCatching {
                manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
                true
            }.getOrDefault(false)
            if (started) {
                nsdListeners.add(listener)
                nsdRegistered = true
            }
        }
    }

    private fun drainNsdResolveQueue() {
        val manager = nsdManager ?: return
        if (!isResolvingNsd.compareAndSet(false, true)) return
        val next = resolveQueue.poll()
        if (next == null) {
            isResolvingNsd.set(false)
            return
        }
        runCatching {
            @Suppress("DEPRECATION")
            manager.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    isResolvingNsd.set(false)
                    drainNsdResolveQueue()
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    val protocol = ZpwTvCastHelpers.classifyProtocolFromServiceType(serviceInfo.serviceType)
                    val friendlyFromTxt = runCatching {
                        serviceInfo.attributes["fn"]?.toString(Charsets.UTF_8)?.trim()
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                    val displayName = friendlyFromTxt ?: serviceInfo.serviceName.trim()
                        .ifBlank { "${protocol.label} TV" }
                    @Suppress("DEPRECATION")
                    val host = serviceInfo.host?.hostAddress
                    val port = serviceInfo.port.takeIf { it > 0 }
                    val routeId = "nsd_${protocol.name.lowercase(Locale.US)}_${host ?: displayName}_${serviceInfo.serviceName}"
                        .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    lanRoutesMap[routeId] = DiscoveredCastRoute(
                        id = routeId,
                        name = displayName,
                        description = if (host != null) "${protocol.label} on Wi-Fi ($host)" else "${protocol.label} device on Wi-Fi",
                        kind = TvCastDeviceKind.WIRELESS_DISPLAY,
                        isSelected = _state.value.connectedRouteId == routeId,
                        isLiveSystemRoute = false,
                        protocol = protocol,
                        hostAddress = host,
                        port = port,
                        canDirectControl = false
                    )
                    emitMergedRoutes()
                    isResolvingNsd.set(false)
                    drainNsdResolveQueue()
                }
            })
        }.onFailure {
            isResolvingNsd.set(false)
            drainNsdResolveQueue()
        }
    }

    private fun stopNsdDiscovery() {
        resolveQueue.clear()
        isResolvingNsd.set(false)
        val manager = nsdManager
        if (manager != null && nsdRegistered) {
            nsdListeners.forEach { listener ->
                runCatching { manager.stopServiceDiscovery(listener) }
            }
        }
        nsdListeners.clear()
        nsdRegistered = false
    }

    private fun startSsdpDiscovery() {
        ssdpJob?.cancel()
        ssdpJob = ioScope.launch {
            _state.update { it.copy(isLanScanning = true) }
            val multicastLock = runCatching {
                wifiManager?.createMulticastLock("zpw_dlna_ssdp")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()
            try {
                val searchPacketBytes = (
                    "M-SEARCH * HTTP/1.1\r\n" +
                        "HOST: 239.255.255.250:1900\r\n" +
                        "MAN: \"ssdp:discover\"\r\n" +
                        "MX: 2\r\n" +
                        "ST: urn:schemas-upnp-org:service:AVTransport:1\r\n\r\n"
                    ).toByteArray(Charsets.UTF_8)

                val group = InetAddress.getByName("239.255.255.250")
                val seenLocations = mutableSetOf<String>()

                DatagramSocket().use { socket ->
                    socket.soTimeout = 700
                    val request = DatagramPacket(searchPacketBytes, searchPacketBytes.size, group, 1900)
                    runCatching { socket.send(request) }
                    val buffer = ByteArray(4096)
                    val deadline = System.currentTimeMillis() + 2_500L
                    while (System.currentTimeMillis() < deadline) {
                        val responsePacket = DatagramPacket(buffer, buffer.size)
                        try {
                            socket.receive(responsePacket)
                            val raw = String(responsePacket.data, 0, responsePacket.length, Charsets.UTF_8)
                            val ssdp = ZpwTvCastHelpers.parseSsdpResponse(raw) ?: continue
                            if (!seenLocations.add(ssdp.locationUrl)) continue
                            val xml = fetchTextWithShortTimeout(ssdp.locationUrl)
                            val (friendlyName, controlUrl) = ZpwTvCastHelpers.parseDlnaFriendlyNameAndControlUrl(
                                xml.orEmpty(),
                                ssdp.locationUrl
                            )
                            val host = runCatching { URI(ssdp.locationUrl).host }.getOrNull()
                            val port = runCatching { URI(ssdp.locationUrl).port.takeIf { it > 0 } }.getOrNull()
                            val routeId = "dlna_${(host ?: ssdp.usn).replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
                            val label = friendlyName ?: ssdp.server.substringBefore('/').ifBlank { "DLNA Smart TV" }
                            lanRoutesMap[routeId] = DiscoveredCastRoute(
                                id = routeId,
                                name = label,
                                description = if (controlUrl != null) {
                                    "DLNA direct cast & remote ready"
                                } else {
                                    "DLNA TV on Wi-Fi${host?.let { " ($it)" }.orEmpty()}"
                                },
                                kind = TvCastDeviceKind.WIRELESS_DISPLAY,
                                isSelected = _state.value.connectedRouteId == routeId,
                                isLiveSystemRoute = false,
                                protocol = CastProtocol.DLNA,
                                hostAddress = host,
                                port = port,
                                dlnaLocationUrl = ssdp.locationUrl,
                                dlnaControlUrl = controlUrl,
                                canDirectControl = controlUrl != null
                            )
                            emitMergedRoutes()
                        } catch (_: SocketTimeoutException) {
                            // Keep waiting until deadline
                        } catch (_: Exception) {
                            break
                        }
                    }
                }
            } catch (_: Exception) {
                // LAN multicast unavailable (e.g., mobile data or isolated Wi-Fi)
            } finally {
                runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
                _state.update { it.copy(isLanScanning = false) }
            }
        }
    }

    private fun fetchTextWithShortTimeout(urlStr: String): String? {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2_000
                readTimeout = 2_000
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun emitMergedRoutes() {
        val router = mediaRouter
        val discovered = mutableListOf<DiscoveredCastRoute>()
        routeObjectMap.clear()
        var activeId: String? = _state.value.connectedRouteId
        var activeName: String? = _state.value.connectedRouteName
        var activeProtocol: CastProtocol? = _state.value.connectedProtocol
        var activeDlnaUrl: String? = _state.value.activeDlnaControlUrl

        var foundSystemActive = false
        if (router != null) {
            val defaultRoute = runCatching { router.defaultRoute }.getOrNull()
            val selectedVideo = runCatching {
                router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)
            }.getOrNull()
            val selectedAudio = runCatching {
                router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO)
            }.getOrNull()

            val count = runCatching { router.routeCount }.getOrDefault(0)
            for (i in 0 until count) {
                val info = runCatching { router.getRouteAt(i) }.getOrNull() ?: continue
                if (info == defaultRoute) continue
                val name = runCatching { info.getName(appContext)?.toString()?.trim() }.getOrNull().orEmpty()
                if (name.isBlank()) continue
                val isVideoRoute = (info.supportedTypes and MediaRouter.ROUTE_TYPE_LIVE_VIDEO) != 0
                val presDisplay = runCatching { info.presentationDisplay }.getOrNull()
                if (!isVideoRoute && presDisplay == null) continue

                val desc = runCatching { info.description?.toString()?.trim() }.getOrNull().orEmpty()
                val routeId = "mr_${info.hashCode()}_$i"
                val isSelected = (info == selectedVideo) || (info == selectedAudio && info != defaultRoute)
                val proto = ZpwTvCastHelpers.classifyProtocolFromName(name, presDisplay != null)
                if (isSelected) {
                    activeId = routeId
                    activeName = name
                    activeProtocol = proto
                    activeDlnaUrl = null
                    foundSystemActive = true
                }

                routeObjectMap[routeId] = info
                discovered += DiscoveredCastRoute(
                    id = routeId,
                    name = name,
                    description = desc.ifBlank {
                        if (presDisplay != null) "Ready to mirror or cast" else "Compatible TV route"
                    },
                    kind = ZpwTvCastHelpers.classifyRouteKind(name, presDisplay != null),
                    isSelected = isSelected,
                    isLiveSystemRoute = true,
                    protocol = proto,
                    canDirectControl = true
                )
            }
        }

        // External hardware displays (HDMI / DisplayPort / wired cast)
        val externalDisplays = runCatching {
            displayManager?.displays?.filter { it.displayId != Display.DEFAULT_DISPLAY }.orEmpty()
        }.getOrDefault(emptyList())
        externalDisplays.forEach { disp ->
            val dName = disp.name.orEmpty().trim().ifBlank { "External Display ${disp.displayId}" }
            if (discovered.none { it.name.equals(dName, ignoreCase = true) }) {
                val dispId = "disp_${disp.displayId}"
                if (!foundSystemActive) {
                    activeId = dispId
                    activeName = dName
                    activeProtocol = CastProtocol.HDMI
                    activeDlnaUrl = null
                    foundSystemActive = true
                }
                discovered += DiscoveredCastRoute(
                    id = dispId,
                    name = dName,
                    description = "Connected external display (${disp.displayId})",
                    kind = TvCastDeviceKind.EXTERNAL_DISPLAY,
                    isSelected = true,
                    isLiveSystemRoute = true,
                    protocol = CastProtocol.HDMI,
                    canDirectControl = true
                )
            }
        }

        // Merge real LAN mDNS (Chromecast/AirPlay/Fire TV) and UPnP/DLNA SSDP discoveries
        lanRoutesMap.values.forEach { lan ->
            if (discovered.none { it.name.equals(lan.name, ignoreCase = true) && it.protocol == lan.protocol }) {
                val isSelected = activeId == lan.id
                discovered += lan.copy(isSelected = isSelected)
            }
        }

        val sorted = discovered.sortedWith(
            compareByDescending<DiscoveredCastRoute> { it.isSelected }
                .thenByDescending { it.isLiveSystemRoute }
                .thenByDescending { it.canDirectControl }
                .thenBy { it.name.lowercase(Locale.US) }
        )

        _state.update {
            it.copy(
                routes = sorted,
                connectedRouteId = if (foundSystemActive || activeId?.startsWith("dlna_") == true || activeId?.startsWith("nsd_") == true) activeId else null,
                connectedRouteName = if (foundSystemActive || activeId?.startsWith("dlna_") == true || activeId?.startsWith("nsd_") == true) activeName else null,
                connectedProtocol = if (foundSystemActive || activeId?.startsWith("dlna_") == true || activeId?.startsWith("nsd_") == true) activeProtocol else null,
                activeDlnaControlUrl = if (activeId?.startsWith("dlna_") == true) activeDlnaUrl else null
            )
        }
    }

    /**
     * Connects to a real discovered display route:
     * - MediaRouter / Miracast: selects the real Android display route.
     * - DLNA with AVTransport controlURL: sends real SOAP SetAVTransportURI + Play.
     * - Chromecast / AirPlay discovered via mDNS: selects target and gives clear instructions
     *   for System Cast / External Cast App since unauthenticated raw video sockets are rejected by Cast/AirPlay receivers.
     */
    fun connectRoute(
        routeId: String,
        title: String,
        streamUrl: String,
        onResult: (String) -> Unit
    ) {
        val sysTarget = routeObjectMap[routeId]
        if (sysTarget != null) {
            onResult(selectRoute(routeId))
            return
        }
        val lanTarget = lanRoutesMap[routeId]
        if (lanTarget == null) {
            onResult("Selected display is no longer available. Tap Rescan to refresh.")
            return
        }
        val validUrl = ZpwTvCastHelpers.validHttpsStreamUrlOrNull(streamUrl)
        if (lanTarget.protocol == CastProtocol.DLNA && !lanTarget.dlnaControlUrl.isNullOrBlank()) {
            if (validUrl == null) {
                onResult("Start a title with a direct stream URL to cast over DLNA.")
                return
            }
            _state.update {
                it.copy(
                    connectedRouteId = lanTarget.id,
                    connectedRouteName = lanTarget.name,
                    connectedProtocol = CastProtocol.DLNA,
                    activeDlnaControlUrl = lanTarget.dlnaControlUrl,
                    lastMessage = "Connecting to ${lanTarget.name}…",
                    lastError = null
                )
            }
            emitMergedRoutes()
            ioScope.launch {
                val res = castStreamToDlna(lanTarget.dlnaControlUrl, validUrl, title)
                val msg = res.fold(
                    onSuccess = {
                        _state.update { it.copy(lastMessage = "Casting \"$title\" to ${lanTarget.name} via DLNA") }
                        "Casting \"$title\" to ${lanTarget.name} via DLNA"
                    },
                    onFailure = { err ->
                        val errorText = "DLNA cast error: ${err.message ?: "TV rejected stream"}"
                        _state.update {
                            it.copy(
                                lastMessage = null,
                                lastError = errorText
                            )
                        }
                        errorText
                    }
                )
                withContext(Dispatchers.Main) { onResult(msg) }
            }
            return
        }

        // Chromecast / AirPlay discovered via mDNS — select and guide to native cast handshake
        val infoMsg = when (lanTarget.protocol) {
            CastProtocol.CHROMECAST ->
                "Found ${lanTarget.name} (Chromecast). Use System Cast or External Cast App to finish the encrypted Cast handshake."
            CastProtocol.AIRPLAY ->
                "Found ${lanTarget.name} (AirPlay). Android requires an AirPlay-compatible external app or screen mirror to stream to Apple TV."
            else ->
                "Found ${lanTarget.name}. Use System Cast or External Cast App to begin streaming."
        }
        _state.update {
            it.copy(
                connectedRouteId = lanTarget.id,
                connectedRouteName = lanTarget.name,
                connectedProtocol = lanTarget.protocol,
                activeDlnaControlUrl = null,
                lastMessage = infoMsg,
                lastError = null
            )
        }
        emitMergedRoutes()
        onResult(infoMsg)
    }

    fun selectRoute(routeId: String): String {
        val router = mediaRouter
            ?: return "Cast router is unavailable on this device."
        val target = routeObjectMap[routeId]
            ?: return "Selected display is no longer available. Tap Rescan to refresh."
        return runCatching {
            val type = if ((target.supportedTypes and MediaRouter.ROUTE_TYPE_LIVE_VIDEO) != 0) {
                MediaRouter.ROUTE_TYPE_LIVE_VIDEO
            } else {
                MediaRouter.ROUTE_TYPE_LIVE_AUDIO
            }
            router.selectRoute(type, target)
            val name = target.getName(appContext)?.toString().orEmpty().ifBlank { "TV Display" }
            val proto = ZpwTvCastHelpers.classifyProtocolFromName(
                name,
                runCatching { target.presentationDisplay }.getOrNull() != null
            )
            _state.update {
                it.copy(
                    connectedRouteId = routeId,
                    connectedRouteName = name,
                    connectedProtocol = proto,
                    activeDlnaControlUrl = null,
                    lastMessage = "Connected to $name",
                    lastError = null
                )
            }
            emitMergedRoutes()
            "Casting to $name"
        }.getOrElse { err ->
            val msg = "Could not connect to display: ${err.message ?: "check Wi-Fi and try Cast Settings"}"
            _state.update { it.copy(lastError = msg) }
            msg
        }
    }

    fun disconnect(): String {
        val dlnaUrl = _state.value.activeDlnaControlUrl
        if (!dlnaUrl.isNullOrBlank()) {
            ioScope.launch { sendDlnaAction(dlnaUrl, "AVTransport", "Stop", ZpwTvCastHelpers.buildDlnaStopSoap()) }
        }
        runCatching {
            val router = mediaRouter
            if (router != null) {
                val defaultRoute = router.defaultRoute
                router.selectRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO, defaultRoute)
                router.selectRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO, defaultRoute)
            }
        }
        _state.update {
            it.copy(
                connectedRouteId = null,
                connectedRouteName = null,
                connectedProtocol = null,
                activeDlnaControlUrl = null,
                lastMessage = "Disconnected from TV",
                lastError = null
            )
        }
        emitMergedRoutes()
        return "Disconnected from TV — playback returned to this device."
    }

    suspend fun castStreamToDlna(controlUrl: String, streamUrl: String, title: String): Result<Unit> {
        val mime = ZpwTvCastHelpers.buildCastMimeType(streamUrl)
        val setUriBody = ZpwTvCastHelpers.buildDlnaSetUriSoap(streamUrl, title, mime)
        val setRes = sendDlnaAction(controlUrl, "AVTransport", "SetAVTransportURI", setUriBody)
        if (setRes.isFailure) return setRes
        return sendDlnaAction(controlUrl, "AVTransport", "Play", ZpwTvCastHelpers.buildDlnaPlaySoap())
    }

    fun dispatchDlnaPlay() {
        val url = _state.value.activeDlnaControlUrl ?: return
        ioScope.launch { sendDlnaAction(url, "AVTransport", "Play", ZpwTvCastHelpers.buildDlnaPlaySoap()) }
    }

    fun dispatchDlnaPause() {
        val url = _state.value.activeDlnaControlUrl ?: return
        ioScope.launch { sendDlnaAction(url, "AVTransport", "Pause", ZpwTvCastHelpers.buildDlnaPauseSoap()) }
    }

    fun dispatchDlnaSeekTo(positionMs: Long) {
        val url = _state.value.activeDlnaControlUrl ?: return
        ioScope.launch { sendDlnaAction(url, "AVTransport", "Seek", ZpwTvCastHelpers.buildDlnaSeekSoap(positionMs)) }
    }

    fun dispatchDlnaVolume(volumeRatio: Float) {
        val url = _state.value.activeDlnaControlUrl ?: return
        val pct = (volumeRatio.coerceIn(0f, 1f) * 100f).toInt()
        ioScope.launch {
            sendDlnaAction(
                url.replace("AVTransport", "RenderingControl", ignoreCase = true),
                "RenderingControl",
                "SetVolume",
                ZpwTvCastHelpers.buildDlnaSetVolumeSoap(pct)
            )
        }
    }

    private suspend fun sendDlnaAction(
        controlUrl: String,
        serviceName: String,
        action: String,
        soapBody: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(controlUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 3_500
                readTimeout = 3_500
                setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
                setRequestProperty("SOAPACTION", "\"urn:schemas-upnp-org:service:$serviceName:1#$action\"")
            }
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(soapBody)
                    writer.flush()
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("HTTP $code")
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    fun openSystemCastSettings(activityContext: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_CAST_SETTINGS),
            Intent("android.settings.WIFI_DISPLAY_SETTINGS"),
            Intent(Settings.ACTION_DISPLAY_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                activityContext.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) {
                _state.update { it.copy(lastMessage = "Opened system Cast / Wireless Display settings", lastError = null) }
                return true
            }
        }
        _state.update { it.copy(lastError = "Wireless Display settings not supported on this device.") }
        return false
    }

    fun castViaExternalApp(activityContext: Context, title: String, streamUrl: String): Boolean {
        val validUrl = ZpwTvCastHelpers.validHttpsStreamUrlOrNull(streamUrl) ?: run {
            _state.update { it.copy(lastError = "No direct stream URL available to cast for this title.") }
            return false
        }
        val mime = ZpwTvCastHelpers.buildCastMimeType(validUrl)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(validUrl), mime)
            putExtra("title", title)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(viewIntent, "Cast \"$title\" with…").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            activityContext.startActivity(chooser)
            _state.update { it.copy(lastMessage = "Opened Cast app chooser for \"$title\"", lastError = null) }
            true
        }.getOrElse {
            _state.update { it.copy(lastError = "No compatible external player or Cast app installed.") }
            false
        }
    }

    fun shareTitleToTv(activityContext: Context, title: String, streamUrl: String): Boolean {
        val shareText = ZpwTvCastHelpers.buildCastShareText(title, streamUrl)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, "Share \"$title\"").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            activityContext.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun copyStreamUrl(title: String, streamUrl: String): Boolean {
        val validUrl = ZpwTvCastHelpers.validHttpsStreamUrlOrNull(streamUrl) ?: return false
        return runCatching {
            val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText(title, validUrl))
            _state.update { it.copy(lastMessage = "Stream URL copied for Smart TV / Cast apps.", lastError = null) }
            true
        }.getOrDefault(false)
    }
}
