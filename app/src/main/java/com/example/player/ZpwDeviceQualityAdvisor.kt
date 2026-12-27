package com.example.player

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.view.Display
import com.example.data.telemetry.ZpwPerformanceTelemetry

/**
 * Real device display, hardware video decoder, and Wi-Fi / bandwidth snapshot used to determine
 * whether Max HD (up to 4K UHD) is safely supported on the current device and connection.
 */
data class MaxHdCapabilityReport(
    val deviceMaxHeightPx: Int = 1080,
    val displayMaxHeightPx: Int = 1080,
    val codecMaxHeightPx: Int = 1080,
    val deviceHardwareLabel: String = "1080p Full HD",
    val isLowRamDevice: Boolean = false,
    val supportsHevcHardware: Boolean = false,
    val supportsAv1Hardware: Boolean = false,
    val isConnected: Boolean = true,
    val isWifiConnected: Boolean = false,
    val isMetered: Boolean = false,
    val transportLabel: String = "Active",
    val downstreamKbps: Int = 0,
    val wifiLinkMbps: Int? = null,
    val networkMaxHeightPx: Int = 1080,
    val effectiveMaxHeightPx: Int = 1080,
    val reasonSummary: String = "Balanced for device & connection"
) {
    val effectiveQualityBadge: String
        get() = when {
            !isConnected -> "Offline"
            effectiveMaxHeightPx >= 2160 -> "4K UHD (2160p)"
            effectiveMaxHeightPx >= 1440 -> "2K QHD (1440p)"
            effectiveMaxHeightPx >= 1080 -> "Full HD (1080p)"
            effectiveMaxHeightPx >= 720 -> "HD (720p)"
            effectiveMaxHeightPx >= 480 -> "SD (480p)"
            else -> "Data Saver (360p)"
        }

    val maxHdShortBadge: String
        get() = when {
            !isConnected -> "Offline"
            effectiveMaxHeightPx >= 2160 -> "4K"
            effectiveMaxHeightPx >= 1440 -> "1440p"
            effectiveMaxHeightPx >= 1080 -> "1080p"
            effectiveMaxHeightPx >= 720 -> "720p"
            else -> "480p"
        }

    val is4kReady: Boolean
        get() = isConnected && effectiveMaxHeightPx >= 2160
}

object ZpwDeviceQualityAdvisor {

    fun inspect(context: Context): MaxHdCapabilityReport {
        val appContext = context.applicationContext
        val displayHeight = readDisplayMaxHeightPx(appContext)
        val codecInfo = inspectVideoDecoders()
        val isLowRam = readIsLowRamDevice(appContext)
        val net = ZpwPerformanceTelemetry.inspectNetwork(appContext)
        val wifiInfo = inspectWifiTransport(appContext)
        val effectiveDownstreamKbps = maxOf(
            net.downstreamKbps,
            (wifiInfo.linkSpeedMbps ?: 0) * 600 // conservative 60% of negotiated Wi-Fi link speed
        )
        return computeReport(
            displayMaxHeightPx = displayHeight,
            codecMaxHeightPx = codecInfo.maxHeightPx,
            isLowRamDevice = isLowRam,
            supportsHevcHardware = codecInfo.hasHevc,
            supportsAv1Hardware = codecInfo.hasAv1,
            isConnected = net.isConnected,
            isWifiConnected = wifiInfo.isWifi || net.transportLabel == "Wi-Fi" || net.transportLabel == "Ethernet",
            isMetered = net.isMetered,
            transportLabel = net.transportLabel,
            downstreamKbps = effectiveDownstreamKbps,
            wifiLinkMbps = wifiInfo.linkSpeedMbps
        )
    }

    /**
     * Pure deterministic function so unit tests can verify every device + Wi-Fi matrix case cleanly.
     */
    fun computeReport(
        displayMaxHeightPx: Int,
        codecMaxHeightPx: Int,
        isLowRamDevice: Boolean,
        supportsHevcHardware: Boolean,
        supportsAv1Hardware: Boolean,
        isConnected: Boolean,
        isWifiConnected: Boolean,
        isMetered: Boolean,
        transportLabel: String,
        downstreamKbps: Int,
        wifiLinkMbps: Int? = null
    ): MaxHdCapabilityReport {
        val rawDeviceCeiling = minOf(
            normalizeDisplayTier(displayMaxHeightPx),
            normalizeCodecTier(codecMaxHeightPx)
        )
        val deviceMax = when {
            isLowRamDevice -> minOf(rawDeviceCeiling, 720)
            else -> rawDeviceCeiling
        }

        val networkMax = when {
            !isConnected -> 360
            isWifiConnected && !isMetered -> when {
                downstreamKbps >= 22_000 -> 2160
                downstreamKbps >= 10_000 -> 1440
                downstreamKbps >= 4_500 -> 1080
                downstreamKbps in 1..2_499 -> 720
                else -> 1080 // Wi-Fi with unmeasured speed defaults safely up to 1080p
            }
            isMetered -> when {
                downstreamKbps >= 18_000 -> 1080
                downstreamKbps >= 5_000 -> 720
                downstreamKbps >= 1_500 -> 480
                else -> 480
            }
            else -> ZpwPerformanceTelemetry.computeRecommendedMaxHeightPx(
                isConnected = isConnected,
                isMetered = isMetered,
                downstreamKbps = downstreamKbps
            )
        }

        val effective = minOf(deviceMax, networkMax)

        val codecTag = when {
            supportsAv1Hardware -> "AV1 HW"
            supportsHevcHardware -> "HEVC HW"
            else -> "H.264"
        }
        val deviceLabel = when {
            deviceMax >= 2160 -> "4K UHD ($codecTag)"
            deviceMax >= 1440 -> "2K QHD ($codecTag)"
            deviceMax >= 1080 -> "1080p Full HD ($codecTag)"
            else -> "720p HD ($codecTag)"
        }

        val reason = when {
            !isConnected -> "Offline — streaming unavailable until reconnected."
            isLowRamDevice -> "Capped to ${effective}p for smooth playback on low-RAM device."
            effective >= 2160 -> "Wi-Fi + 4K display & hardware decoder ready."
            networkMax < deviceMax && isMetered -> "Capped to ${effective}p on metered $transportLabel to prevent buffering & data drain."
            networkMax < deviceMax -> "Capped to ${effective}p based on current $transportLabel speed."
            deviceMax < networkMax -> "Fast $transportLabel detected; capped to ${effective}p to match device display/decoder."
            else -> "Matched to ${effective}p for your device and $transportLabel connection."
        }

        return MaxHdCapabilityReport(
            deviceMaxHeightPx = deviceMax,
            displayMaxHeightPx = displayMaxHeightPx,
            codecMaxHeightPx = codecMaxHeightPx,
            deviceHardwareLabel = deviceLabel,
            isLowRamDevice = isLowRamDevice,
            supportsHevcHardware = supportsHevcHardware,
            supportsAv1Hardware = supportsAv1Hardware,
            isConnected = isConnected,
            isWifiConnected = isWifiConnected,
            isMetered = isMetered,
            transportLabel = transportLabel,
            downstreamKbps = downstreamKbps,
            wifiLinkMbps = wifiLinkMbps,
            networkMaxHeightPx = networkMax,
            effectiveMaxHeightPx = effective,
            reasonSummary = reason
        )
    }

    private fun normalizeDisplayTier(heightPx: Int): Int = when {
        heightPx >= 1800 -> 2160
        heightPx >= 1300 -> 1440
        heightPx >= 900 -> 1080
        else -> 720
    }

    private fun normalizeCodecTier(heightPx: Int): Int = when {
        heightPx >= 2160 -> 2160
        heightPx >= 1440 -> 1440
        heightPx >= 1080 -> 1080
        else -> 720
    }

    private data class DecoderProbe(
        val maxHeightPx: Int,
        val hasHevc: Boolean,
        val hasAv1: Boolean
    )

    private fun readDisplayMaxHeightPx(context: Context): Int {
        return try {
            val dm = context.getSystemService(DisplayManager::class.java)
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
            if (display != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val modes = display.supportedModes
                val maxShortEdge = modes.maxOfOrNull { minOf(it.physicalWidth, it.physicalHeight) }
                if (maxShortEdge != null && maxShortEdge > 0) return maxShortEdge
            }
            val metrics = context.resources.displayMetrics
            minOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(720)
        } catch (_: Exception) {
            1080
        }
    }

    private fun inspectVideoDecoders(): DecoderProbe {
        var maxH = 1080
        var hasHevc = false
        var hasAv1 = false
        return try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in list.codecInfos) {
                if (info.isEncoder) continue
                val isSoftwareOnly = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.isSoftwareOnly
                } else {
                    info.name.startsWith("OMX.google.", ignoreCase = true)
                }
                for (type in info.supportedTypes) {
                    val lower = type.lowercase()
                    if (!lower.startsWith("video/")) continue
                    if (!isSoftwareOnly && lower.contains("hevc")) hasHevc = true
                    if (!isSoftwareOnly && lower.contains("av01")) hasAv1 = true
                    val caps = runCatching { info.getCapabilitiesForType(type) }.getOrNull() ?: continue
                    val videoCaps = caps.videoCapabilities ?: continue
                    val supportedH = videoCaps.supportedHeights.upper
                    if (!isSoftwareOnly && supportedH > maxH) {
                        maxH = supportedH
                    }
                }
            }
            DecoderProbe(
                maxHeightPx = maxH.coerceIn(720, 2160),
                hasHevc = hasHevc,
                hasAv1 = hasAv1
            )
        } catch (_: Exception) {
            DecoderProbe(maxHeightPx = 1080, hasHevc = false, hasAv1 = false)
        }
    }

    private fun readIsLowRamDevice(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice == true
        } catch (_: Exception) {
            false
        }
    }

    private data class WifiProbe(
        val isWifi: Boolean,
        val linkSpeedMbps: Int?
    )

    @Suppress("DEPRECATION")
    private fun inspectWifiTransport(context: Context): WifiProbe {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return WifiProbe(false, null)
            val network = cm.activeNetwork ?: return WifiProbe(false, null)
            val caps = cm.getNetworkCapabilities(network) ?: return WifiProbe(false, null)
            val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            if (!isWifi) return WifiProbe(false, null)
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val speed = wifiManager?.connectionInfo?.linkSpeed?.takeIf { it > 0 }
            WifiProbe(isWifi = true, linkSpeedMbps = speed)
        } catch (_: Exception) {
            WifiProbe(false, null)
        }
    }
}
