package com.example.data.telemetry

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.CopyOnWriteArrayList

data class StreamingErrorEvent(
    val timestampMs: Long,
    val contentId: String,
    val category: String,
    val detail: String,
    val recovered: Boolean
)

data class NetworkSnapshot(
    val isConnected: Boolean = false,
    val isMetered: Boolean = false,
    val transportLabel: String = "Unknown",
    val downstreamKbps: Int = 0,
    val recommendedMaxHeightPx: Int = 720
) {
    val recommendedQualityLabel: String
        get() = when {
            !isConnected -> "Offline"
            recommendedMaxHeightPx >= 2160 -> "4K Eligible"
            recommendedMaxHeightPx >= 1440 -> "1440p Max"
            recommendedMaxHeightPx >= 1080 -> "1080p Max"
            recommendedMaxHeightPx >= 720 -> "720p Safe"
            recommendedMaxHeightPx >= 480 -> "480p Saver"
            else -> "360p Saver"
        }
}

data class PerformanceTelemetrySnapshot(
    val startupSamplesMs: List<Long> = emptyList(),
    val bufferingEventCount: Int = 0,
    val totalRebufferDurationMs: Long = 0L,
    val playbackAttemptCount: Int = 0,
    val playbackFailureCount: Int = 0,
    val failoverRecoveryCount: Int = 0,
    val activeSessionsCount: Int = 0,
    val segmentDownloadSamplesMs: List<Long> = emptyList(),
    val measuredBandwidthSamplesKbps: List<Long> = emptyList(),
    val qualitySampleCounts: Map<String, Int> = emptyMap(),
    val droppedFramesTotal: Int = 0,
    val apiLatencySamplesMs: List<Long> = emptyList(),
    val dbLatencySamplesMs: List<Long> = emptyList(),
    val failedRequestCount: Int = 0,
    val totalRequestCount: Int = 0,
    val heapUsedMb: Double = 0.0,
    val heapMaxMb: Double = 0.0,
    val errorEvents: List<StreamingErrorEvent> = emptyList(),
    val lastUpdatedMs: Long = 0L
) {
    val avgStartupTimeMs: Long?
        get() = if (startupSamplesMs.isEmpty()) null else startupSamplesMs.average().toLong()

    val avgSegmentDownloadMs: Long?
        get() = if (segmentDownloadSamplesMs.isEmpty()) null else segmentDownloadSamplesMs.average().toLong()

    val avgBandwidthMbps: Double?
        get() = if (measuredBandwidthSamplesKbps.isEmpty()) null else measuredBandwidthSamplesKbps.average() / 1000.0

    val avgApiLatencyMs: Long?
        get() = if (apiLatencySamplesMs.isEmpty()) null else apiLatencySamplesMs.average().toLong()

    val avgDbLatencyMs: Long?
        get() = if (dbLatencySamplesMs.isEmpty()) null else dbLatencySamplesMs.average().toLong()

    val playbackFailureRatePercent: Double?
        get() = if (playbackAttemptCount == 0) null else (playbackFailureCount.toDouble() / playbackAttemptCount) * 100.0

    val bufferingFrequencyPerSession: Double?
        get() = if (playbackAttemptCount == 0) null else bufferingEventCount.toDouble() / playbackAttemptCount

    val memoryUsagePercent: Double
        get() = if (heapMaxMb <= 0.0) 0.0 else ((heapUsedMb / heapMaxMb) * 100.0).coerceIn(0.0, 100.0)

    val errorFrequencyCount: Int get() = errorEvents.size

    fun buildSanitizedDiagnosticsSummary(): String = buildString {
        append("Measured Telemetry (real runtime samples, no fabricated values):\n")
        append("- Playback attempts: $playbackAttemptCount, active sessions: $activeSessionsCount\n")
        append("- Avg startup time: ${avgStartupTimeMs?.let { "${it}ms" } ?: "Not measured yet"}\n")
        append("- Rebuffer events: $bufferingEventCount (total ${totalRebufferDurationMs}ms, per-session: ${bufferingFrequencyPerSession?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "N/A"})\n")
        append("- Playback failures: $playbackFailureCount, multi-CDN failover recoveries: $failoverRecoveryCount\n")
        append("- Avg segment download time: ${avgSegmentDownloadMs?.let { "${it}ms" } ?: "Not measured yet"}\n")
        append("- Avg measured bandwidth: ${avgBandwidthMbps?.let { String.format(java.util.Locale.US, "%.2f Mbps", it) } ?: "Not measured yet"}\n")
        append("- Dropped video frames: $droppedFramesTotal\n")
        append("- Quality distribution: ${if (qualitySampleCounts.isEmpty()) "None sampled yet" else qualitySampleCounts.entries.joinToString { "${it.key}=${it.value}" }}\n")
        append("- Avg Firestore DB latency: ${avgDbLatencyMs?.let { "${it}ms" } ?: "Not measured yet"}\n")
        append("- Avg API latency: ${avgApiLatencyMs?.let { "${it}ms" } ?: "Not measured yet"}\n")
        append("- Request errors: $failedRequestCount / $totalRequestCount\n")
        append("- App JVM heap: ${String.format(java.util.Locale.US, "%.1f / %.1f MB (%.0f%%)", heapUsedMb, heapMaxMb, memoryUsagePercent)}\n")
        if (errorEvents.isNotEmpty()) {
            append("- Recent errors: ")
            append(errorEvents.takeLast(5).joinToString(" | ") { "[${it.category}] recovered=${it.recovered}" })
            append("\n")
        }
    }
}

/**
 * Central real-time telemetry collector for PAK STREAM AI, Zindapak ai GUARDIAN,
 * PAK DATABASE INTELLIGENCE, and the Performance Dashboard.
 *
 * Strictly records measured events only; never fabricates numbers.
 */
object ZpwPerformanceTelemetry {
    private const val MAX_SAMPLES = 40
    private const val MAX_ERRORS = 30

    private val startupSamples = CopyOnWriteArrayList<Long>()
    private val segmentSamples = CopyOnWriteArrayList<Long>()
    private val bandwidthSamples = CopyOnWriteArrayList<Long>()
    private val apiLatencySamples = CopyOnWriteArrayList<Long>()
    private val dbLatencySamples = CopyOnWriteArrayList<Long>()
    private val errorEvents = CopyOnWriteArrayList<StreamingErrorEvent>()
    private val qualityCounts = linkedMapOf<String, Int>()

    private val _snapshot = MutableStateFlow(PerformanceTelemetrySnapshot())
    val snapshot: StateFlow<PerformanceTelemetrySnapshot> = _snapshot.asStateFlow()

    @Synchronized
    private fun appendBounded(list: CopyOnWriteArrayList<Long>, value: Long) {
        if (value < 0L) return
        list.add(value)
        while (list.size > MAX_SAMPLES) {
            list.removeAt(0)
        }
    }

    @Synchronized
    private fun publish(transform: (PerformanceTelemetrySnapshot) -> PerformanceTelemetrySnapshot) {
        val rt = Runtime.getRuntime()
        val usedMb = ((rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)) / (1024.0 * 1024.0)
        val maxMb = rt.maxMemory().coerceAtLeast(1L) / (1024.0 * 1024.0)
        _snapshot.update { current ->
            transform(current).copy(
                startupSamplesMs = startupSamples.toList(),
                segmentDownloadSamplesMs = segmentSamples.toList(),
                measuredBandwidthSamplesKbps = bandwidthSamples.toList(),
                apiLatencySamplesMs = apiLatencySamples.toList(),
                dbLatencySamplesMs = dbLatencySamples.toList(),
                qualitySampleCounts = qualityCounts.toMap(),
                errorEvents = errorEvents.toList(),
                heapUsedMb = usedMb,
                heapMaxMb = maxMb,
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    fun recordPlaybackAttempt() = publish { it.copy(playbackAttemptCount = it.playbackAttemptCount + 1) }

    fun setActiveSessions(count: Int) = publish { it.copy(activeSessionsCount = count.coerceAtLeast(0)) }

    fun recordStartupTime(durationMs: Long) {
        if (durationMs in 1L..120_000L) {
            appendBounded(startupSamples, durationMs)
            publish { it }
        }
    }

    fun recordRebuffer(durationMs: Long) {
        publish {
            it.copy(
                bufferingEventCount = it.bufferingEventCount + 1,
                totalRebufferDurationMs = it.totalRebufferDurationMs + durationMs.coerceAtLeast(0L)
            )
        }
    }

    fun recordFailoverRecovery(contentId: String, reason: String) {
        errorEvents.add(
            StreamingErrorEvent(
                timestampMs = System.currentTimeMillis(),
                contentId = contentId.take(60),
                category = "HLS_FAILOVER",
                detail = reason.take(140),
                recovered = true
            )
        )
        trimErrors()
        publish { it.copy(failoverRecoveryCount = it.failoverRecoveryCount + 1) }
    }

    fun recordPlaybackFailure(contentId: String, category: String, detail: String) {
        errorEvents.add(
            StreamingErrorEvent(
                timestampMs = System.currentTimeMillis(),
                contentId = contentId.take(60),
                category = category.take(40),
                detail = detail.take(140),
                recovered = false
            )
        )
        trimErrors()
        publish { it.copy(playbackFailureCount = it.playbackFailureCount + 1) }
    }

    fun recordSegmentLoad(durationMs: Long, bitrateKbps: Long? = null) {
        if (durationMs in 1L..60_000L) {
            appendBounded(segmentSamples, durationMs)
        }
        if (bitrateKbps != null && bitrateKbps > 0L) {
            appendBounded(bandwidthSamples, bitrateKbps)
        }
        publish { it }
    }

    fun recordQualityBucket(heightPx: Int) {
        val bucket = when {
            heightPx >= 2160 -> "4K"
            heightPx >= 1440 -> "1440p"
            heightPx >= 1080 -> "1080p"
            heightPx >= 720 -> "720p"
            heightPx >= 480 -> "480p"
            heightPx > 0 -> "360p"
            else -> return
        }
        synchronized(this) {
            qualityCounts[bucket] = (qualityCounts[bucket] ?: 0) + 1
        }
        publish { it }
    }

    fun recordDroppedFrames(count: Int) {
        if (count > 0) {
            publish { it.copy(droppedFramesTotal = it.droppedFramesTotal + count) }
        }
    }

    fun recordDbLatency(latencyMs: Long, success: Boolean) {
        appendBounded(dbLatencySamples, latencyMs.coerceAtLeast(0L))
        publish {
            it.copy(
                totalRequestCount = it.totalRequestCount + 1,
                failedRequestCount = it.failedRequestCount + if (success) 0 else 1
            )
        }
    }

    fun recordApiLatency(latencyMs: Long, success: Boolean) {
        appendBounded(apiLatencySamples, latencyMs.coerceAtLeast(0L))
        publish {
            it.copy(
                totalRequestCount = it.totalRequestCount + 1,
                failedRequestCount = it.failedRequestCount + if (success) 0 else 1
            )
        }
    }

    fun recordAppError(category: String, detail: String, recovered: Boolean = false) {
        errorEvents.add(
            StreamingErrorEvent(
                timestampMs = System.currentTimeMillis(),
                contentId = "platform",
                category = category.take(40),
                detail = detail.take(140),
                recovered = recovered
            )
        )
        trimErrors()
        publish { it }
    }

    fun refreshMemorySnapshot() = publish { it }

    fun resetSessionMeasurements() {
        synchronized(this) {
            startupSamples.clear()
            segmentSamples.clear()
            bandwidthSamples.clear()
            apiLatencySamples.clear()
            dbLatencySamples.clear()
            errorEvents.clear()
            qualityCounts.clear()
            _snapshot.value = PerformanceTelemetrySnapshot()
        }
        refreshMemorySnapshot()
    }

    private fun trimErrors() {
        while (errorEvents.size > MAX_ERRORS) {
            errorEvents.removeAt(0)
        }
    }

    fun inspectNetwork(context: Context): NetworkSnapshot {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return NetworkSnapshot()
            val network = cm.activeNetwork ?: return NetworkSnapshot(isConnected = false, transportLabel = "Offline")
            val caps = cm.getNetworkCapabilities(network) ?: return NetworkSnapshot(isConnected = false, transportLabel = "Offline")
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            val kbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
            val transport = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                else -> "Network"
            }
            val maxHeight = computeRecommendedMaxHeightPx(
                isConnected = hasInternet,
                isMetered = isMetered,
                downstreamKbps = kbps
            )
            NetworkSnapshot(
                isConnected = hasInternet,
                isMetered = isMetered,
                transportLabel = transport,
                downstreamKbps = kbps,
                recommendedMaxHeightPx = maxHeight
            )
        } catch (_: Exception) {
            NetworkSnapshot(isConnected = true, isMetered = false, transportLabel = "Active", downstreamKbps = 0, recommendedMaxHeightPx = 1080)
        }
    }

    /**
     * Never forces 4K on a weak or metered connection.
     */
    fun computeRecommendedMaxHeightPx(
        isConnected: Boolean,
        isMetered: Boolean,
        downstreamKbps: Int
    ): Int {
        if (!isConnected) return 360
        if (downstreamKbps <= 0) return if (isMetered) 720 else 1080
        return when {
            !isMetered && downstreamKbps >= 25_000 -> 2160
            !isMetered && downstreamKbps >= 12_000 -> 1440
            downstreamKbps >= 5_500 -> if (isMetered) 720 else 1080
            downstreamKbps >= 2_500 -> 720
            downstreamKbps >= 1_200 -> 480
            else -> 360
        }
    }
}
