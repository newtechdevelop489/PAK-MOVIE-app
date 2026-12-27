package com.example.data.streaming

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class DownloadTaskStatus(val label: String) {
    QUEUED("Queued"),
    ACTIVE("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

data class DownloadTaskState(
    val movieId: String,
    val title: String,
    val hlsManifestUrl: String,
    val qualityLabel: String = "Auto",
    val status: DownloadTaskStatus = DownloadTaskStatus.QUEUED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val sha256Hex: String = "",
    val localFilePath: String = "",
    val errorMessage: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = if (status == DownloadTaskStatus.COMPLETED) 100 else (progressFraction * 100f).toInt().coerceIn(0, 99)
}

data class OfflineDownloadArtifact(
    val movieId: String,
    val localFilePath: String,
    val sizeBytes: Long,
    val qualityLabel: String,
    val sha256Hex: String = ""
)

class OfflineMovieDownloadManager(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val appContext = context.applicationContext
    private val offlineRoot: File
        get() = File(appContext.filesDir, "offline_movies").apply { mkdirs() }

    private val cancelFlags = ConcurrentHashMap<String, AtomicBoolean>()
    private val pauseFlags = ConcurrentHashMap<String, AtomicBoolean>()

    fun requestPause(movieId: String) {
        pauseFlags.computeIfAbsent(movieId) { AtomicBoolean(false) }.set(true)
    }

    fun requestCancel(movieId: String) {
        cancelFlags.computeIfAbsent(movieId) { AtomicBoolean(false) }.set(true)
        pauseFlags.computeIfAbsent(movieId) { AtomicBoolean(false) }.set(false)
    }

    fun hasActiveInternetConnection(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isWifiUnmeteredConnected(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    fun availableStorageBytes(): Long = try {
        val stat = StatFs(appContext.filesDir.absolutePath)
        stat.availableBytes
    } catch (_: Exception) {
        0L
    }

    fun resolveLocalPlayableFile(movieId: String): File? {
        val dir = File(offlineRoot, sanitizeId(movieId))
        if (!dir.exists() || !dir.isDirectory) return null
        val m3u8 = File(dir, "offline_master.m3u8")
        val media = File(dir, "offline_stream.mp4")
        val manifestPackage = File(dir, "offline_manifest.zpw")
        return when {
            media.exists() && media.length() > 0L -> media
            m3u8.exists() && m3u8.length() > 0L -> m3u8
            manifestPackage.exists() && manifestPackage.length() > 0L -> manifestPackage
            else -> null
        }
    }

    fun partialFileSizeBytes(movieId: String, hlsManifestUrl: String): Long {
        val movieDir = File(offlineRoot, sanitizeId(movieId))
        val partFile = File(movieDir, "${targetFileName(hlsManifestUrl)}.part")
        return if (partFile.exists()) partFile.length() else 0L
    }

    suspend fun downloadMovieForOffline(
        movieId: String,
        title: String,
        hlsManifestUrl: String,
        qualityLabel: String = "Auto",
        wifiOnly: Boolean = false,
        onProgress: (DownloadTaskState) -> Unit = {}
    ): Result<OfflineDownloadArtifact> = withContext(ioDispatcher) {
        val pauseFlag = pauseFlags.computeIfAbsent(movieId) { AtomicBoolean(false) }.apply { set(false) }
        val cancelFlag = cancelFlags.computeIfAbsent(movieId) { AtomicBoolean(false) }.apply { set(false) }

        if (!hasActiveInternetConnection()) {
            val msg = MSG_INTERNET_REQUIRED
            onProgress(
                DownloadTaskState(
                    movieId = movieId,
                    title = title,
                    hlsManifestUrl = hlsManifestUrl,
                    qualityLabel = qualityLabel,
                    status = DownloadTaskStatus.FAILED,
                    errorMessage = msg
                )
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        if (wifiOnly && !isWifiUnmeteredConnected()) {
            val msg = "Wi-Fi-only download mode is enabled. Connect to unmetered Wi-Fi or disable Wi-Fi-only in Download Settings."
            onProgress(
                DownloadTaskState(
                    movieId = movieId,
                    title = title,
                    hlsManifestUrl = hlsManifestUrl,
                    qualityLabel = qualityLabel,
                    status = DownloadTaskStatus.PAUSED,
                    errorMessage = msg
                )
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val cleanUrl = hlsManifestUrl.trim()
        if (!cleanUrl.startsWith("https://")) {
            val msg = "Cannot download '$title': no authorised HTTPS stream is linked by an Admin yet."
            onProgress(
                DownloadTaskState(
                    movieId = movieId,
                    title = title,
                    hlsManifestUrl = cleanUrl,
                    qualityLabel = qualityLabel,
                    status = DownloadTaskStatus.FAILED,
                    errorMessage = msg
                )
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val freeBytes = availableStorageBytes()
        if (freeBytes in 1L..(MIN_FREE_STORAGE_BYTES - 1L)) {
            val msg = "Low device storage. Free at least 25 MB before downloading '$title'."
            onProgress(
                DownloadTaskState(
                    movieId = movieId,
                    title = title,
                    hlsManifestUrl = cleanUrl,
                    qualityLabel = qualityLabel,
                    status = DownloadTaskStatus.FAILED,
                    errorMessage = msg
                )
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val movieDir = File(offlineRoot, sanitizeId(movieId)).apply { mkdirs() }
        val finalName = targetFileName(cleanUrl)
        val finalFile = File(movieDir, finalName)
        val partFile = File(movieDir, "$finalName.part")
        var resumeOffset = if (partFile.exists()) partFile.length() else 0L

        var conn: HttpURLConnection? = null
        return@withContext try {
            conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 12_000
                readTimeout = 25_000
                setRequestProperty("User-Agent", "ZINDAPAKWATCH-OfflineDownloader/2.0")
                if (resumeOffset > 0L) {
                    setRequestProperty("Range", "bytes=$resumeOffset-")
                }
            }
            val code = conn.responseCode
            val appendMode = (code == HttpURLConnection.HTTP_PARTIAL && resumeOffset > 0L)
            if (!appendMode) {
                resumeOffset = 0L
                if (code !in 200..299) {
                    val msg = "Stream download returned HTTP $code for '$title'."
                    onProgress(
                        DownloadTaskState(
                            movieId = movieId,
                            title = title,
                            hlsManifestUrl = cleanUrl,
                            qualityLabel = qualityLabel,
                            status = DownloadTaskStatus.FAILED,
                            errorMessage = msg
                        )
                    )
                    return@withContext Result.failure(IllegalStateException(msg))
                }
            }

            val contentLen = conn.contentLengthLong
            val totalExpected = when {
                appendMode && contentLen > 0L -> resumeOffset + contentLen
                contentLen > 0L -> contentLen
                else -> -1L
            }

            var bytesWritten = resumeOffset
            val startedMs = System.currentTimeMillis()
            var lastReportMs = 0L
            val buffer = ByteArray(16 * 1024)

            conn.inputStream.use { input ->
                FileOutputStream(partFile, appendMode).use { output ->
                    while (true) {
                        if (cancelFlag.get()) {
                            partFile.delete()
                            onProgress(
                                DownloadTaskState(
                                    movieId = movieId,
                                    title = title,
                                    hlsManifestUrl = cleanUrl,
                                    qualityLabel = qualityLabel,
                                    status = DownloadTaskStatus.CANCELLED,
                                    errorMessage = "Download cancelled."
                                )
                            )
                            return@withContext Result.failure(CancellationException("Download cancelled by user."))
                        }
                        if (pauseFlag.get()) {
                            onProgress(
                                DownloadTaskState(
                                    movieId = movieId,
                                    title = title,
                                    hlsManifestUrl = cleanUrl,
                                    qualityLabel = qualityLabel,
                                    status = DownloadTaskStatus.PAUSED,
                                    downloadedBytes = bytesWritten,
                                    totalBytes = totalExpected
                                )
                            )
                            return@withContext Result.failure(IllegalStateException("Download paused. Tap Resume to continue."))
                        }

                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        bytesWritten += read

                        val now = System.currentTimeMillis()
                        if (now - lastReportMs >= 200L) {
                            lastReportMs = now
                            val elapsedSec = ((now - startedMs).coerceAtLeast(1L)) / 1000.0
                            val sessionBytes = (bytesWritten - resumeOffset).coerceAtLeast(0L)
                            val speed = (sessionBytes / elapsedSec).toLong()
                            val eta = if (totalExpected > 0L && speed > 0L) {
                                ((totalExpected - bytesWritten).coerceAtLeast(0L) / speed)
                            } else null
                            onProgress(
                                DownloadTaskState(
                                    movieId = movieId,
                                    title = title,
                                    hlsManifestUrl = cleanUrl,
                                    qualityLabel = qualityLabel,
                                    status = DownloadTaskStatus.ACTIVE,
                                    downloadedBytes = bytesWritten,
                                    totalBytes = totalExpected,
                                    speedBytesPerSec = speed,
                                    etaSeconds = eta
                                )
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (partFile.length() <= 0L) {
                partFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Downloaded stream package was empty for '$title'.")
                )
            }
            if (totalExpected > 0L && partFile.length() < totalExpected) {
                val msg = MSG_INTERNET_INTERRUPTED
                onProgress(
                    DownloadTaskState(
                        movieId = movieId,
                        title = title,
                        hlsManifestUrl = cleanUrl,
                        qualityLabel = qualityLabel,
                        status = DownloadTaskStatus.PAUSED,
                        downloadedBytes = partFile.length(),
                        totalBytes = totalExpected,
                        errorMessage = msg
                    )
                )
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val sha256 = computeSha256Hex(partFile)
            // Atomic promotion: never expose partial/unverified files as playable
            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            val finalQuality = if (qualityLabel != "Auto") {
                qualityLabel
            } else if (finalName.endsWith(".mp4")) {
                "Offline MP4"
            } else {
                "Offline HLS Manifest"
            }

            val artifact = OfflineDownloadArtifact(
                movieId = movieId,
                localFilePath = finalFile.absolutePath,
                sizeBytes = finalFile.length(),
                qualityLabel = finalQuality,
                sha256Hex = sha256
            )
            onProgress(
                DownloadTaskState(
                    movieId = movieId,
                    title = title,
                    hlsManifestUrl = cleanUrl,
                    qualityLabel = finalQuality,
                    status = DownloadTaskStatus.COMPLETED,
                    downloadedBytes = artifact.sizeBytes,
                    totalBytes = artifact.sizeBytes,
                    sha256Hex = sha256,
                    localFilePath = artifact.localFilePath
                )
            )
            Result.success(artifact)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val offlineNow = !hasActiveInternetConnection()
            val msg = if (offlineNow) {
                MSG_INTERNET_INTERRUPTED
            } else {
                "Download failed for '$title': ${e.localizedMessage ?: "Network error"}"
            }
            onProgress(
                DownloadTaskState(
                    movieId = movieId,
                    title = title,
                    hlsManifestUrl = cleanUrl,
                    qualityLabel = qualityLabel,
                    status = if (offlineNow) DownloadTaskStatus.PAUSED else DownloadTaskStatus.FAILED,
                    downloadedBytes = partFile.length(),
                    errorMessage = msg
                )
            )
            Result.failure(IllegalStateException(msg, e))
        } finally {
            conn?.disconnect()
        }
    }

    fun deleteLocalDownload(movieId: String) {
        cancelFlags.remove(movieId)
        pauseFlags.remove(movieId)
        File(offlineRoot, sanitizeId(movieId)).deleteRecursively()
    }

    fun totalUsedBytes(): Long = try {
        offlineRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    } catch (_: Exception) {
        0L
    }

    private fun targetFileName(url: String): String =
        if (url.contains(".mp4", ignoreCase = true)) "offline_stream.mp4" else "offline_master.m3u8"

    private fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "item" }

    companion object {
        const val MSG_INTERNET_REQUIRED = "Internet connection required to download."
        const val MSG_INTERNET_INTERRUPTED = "Your internet connection was interrupted. Reconnect to continue downloading."
        private const val MIN_FREE_STORAGE_BYTES = 25L * 1024L * 1024L

        fun formatBytes(bytes: Long): String = when {
            bytes >= 1_073_741_824L -> "%.2f GB".format(bytes / 1_073_741_824.0)
            bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
            bytes >= 1_024L -> "%.0f KB".format(bytes / 1_024.0)
            else -> "$bytes B"
        }

        fun formatEta(seconds: Long?): String {
            if (seconds == null || seconds <= 0L) return ""
            val m = seconds / 60L
            val s = seconds % 60L
            return if (m > 0L) "${m}m ${s}s left" else "${s}s left"
        }
    }
}
