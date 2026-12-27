package com.example.data.network

import com.example.data.config.BackendEnvironmentConfig
import com.example.data.model.AudioTrackDto
import com.example.data.model.AuthSessionDto
import com.example.data.model.BackendConnectivityReport
import com.example.data.model.BackendResult
import com.example.data.model.PlaybackAuthorizationDto
import com.example.data.model.PlaybackProgressSyncDto
import com.example.data.model.ResumeSessionDto
import com.example.data.model.SeriesEpisodeDto
import com.example.data.model.SkipSegmentsDto
import com.example.data.model.SubtitleTrackDto
import com.example.data.model.VideoUploadRequest
import com.example.data.model.VideoUploadTicket
import com.example.data.model.ViewingProfileDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class ZpwSupabaseClient(
    private val config: BackendEnvironmentConfig = BackendEnvironmentConfig(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun checkConnectivity(): BackendConnectivityReport = withContext(ioDispatcher) {
        if (!config.isSupabaseConfigured) {
            return@withContext BackendConnectivityReport(
                environment = config.environment,
                supabaseConfigured = false,
                supabaseReachable = false,
                missingClientKeys = config.missingClientKeys,
                statusDetail = "Awaiting ${config.missingClientKeys.joinToString(", ")} configuration"
            )
        }

        val response = executeJsonRequest(
            urlString = config.authEndpoint("settings"),
            method = "GET",
            bearerToken = null,
            bodyMap = null
        )

        if (response.statusCode in 200..299) {
            BackendConnectivityReport(
                environment = config.environment,
                supabaseConfigured = true,
                supabaseReachable = true,
                missingClientKeys = emptyList(),
                statusDetail = "Supabase Auth & API reachable (HTTP ${response.statusCode})"
            )
        } else {
            BackendConnectivityReport(
                environment = config.environment,
                supabaseConfigured = true,
                supabaseReachable = false,
                missingClientKeys = emptyList(),
                statusDetail = "Supabase connection failed (HTTP ${response.statusCode}): ${response.errorMessage}"
            )
        }
    }

    suspend fun signInWithPassword(
        email: String,
        password: String
    ): BackendResult<AuthSessionDto> = withContext(ioDispatcher) {
        if (!config.isSupabaseConfigured) {
            return@withContext BackendResult.NotConfigured(
                missingKeys = config.missingClientKeys,
                detail = "Supabase URL and Publishable Key must be configured before sign-in."
            )
        }

        val payload = mapOf(
            "email" to email.trim(),
            "password" to password
        )

        val response = executeJsonRequest(
            urlString = config.authEndpoint("token?grant_type=password"),
            method = "POST",
            bearerToken = null,
            bodyMap = payload
        )

        val json = response.json
        if (response.statusCode !in 200..299 || json == null) {
            return@withContext BackendResult.Failure(
                code = response.statusCode,
                message = response.errorMessage ?: "Sign-in failed"
            )
        }

        val userObj = json.obj("user")
        val accessToken = json.str("access_token")
        if (accessToken.isEmpty() || userObj == null) {
            return@withContext BackendResult.Failure(500, "Invalid authentication response")
        }

        BackendResult.Success(
            AuthSessionDto(
                userId = userObj.str("id"),
                email = userObj.str("email").ifEmpty { email.trim() },
                accessToken = accessToken
            )
        )
    }

    suspend fun signUp(
        fullName: String,
        email: String,
        password: String
    ): BackendResult<String> = withContext(ioDispatcher) {
        if (!config.isSupabaseConfigured) {
            return@withContext BackendResult.NotConfigured(
                missingKeys = config.missingClientKeys,
                detail = "Supabase URL and Publishable Key must be configured before registration."
            )
        }

        val payload = mapOf(
            "email" to email.trim(),
            "password" to password,
            "data" to mapOf("display_name" to fullName.trim())
        )

        val response = executeJsonRequest(
            urlString = config.authEndpoint("signup"),
            method = "POST",
            bearerToken = null,
            bodyMap = payload
        )

        if (response.statusCode !in 200..299) {
            return@withContext BackendResult.Failure(
                code = response.statusCode,
                message = response.errorMessage ?: "Registration failed"
            )
        }

        BackendResult.Success("Account created. Check your inbox if email verification is enabled.")
    }

    suspend fun fetchViewingProfiles(
        accessToken: String
    ): BackendResult<List<ViewingProfileDto>> = withContext(ioDispatcher) {
        if (!config.isSupabaseConfigured) {
            return@withContext BackendResult.NotConfigured(
                missingKeys = config.missingClientKeys,
                detail = "Supabase configuration required for viewing profiles."
            )
        }

        val url = "${config.normalizedSupabaseUrl}/rest/v1/viewing_profiles?select=id,profile_name,is_kids,max_age_rating"
        val response = executeRawRequest(
            urlString = url,
            method = "GET",
            bearerToken = accessToken,
            bodyMap = null
        )
        if (response.statusCode !in 200..299) {
            return@withContext BackendResult.Failure(
                code = response.statusCode,
                message = response.errorMessage ?: "Failed to load viewing profiles"
            )
        }
        val wrapped = ZpwJson.parseObject("{\"items\":${response.rawText.ifBlank { "[]" }}}")
        val profiles = wrapped?.objList("items")?.map { row ->
            ViewingProfileDto(
                id = row.str("id"),
                profileName = row.str("profile_name").ifEmpty { "Profile" },
                isKids = row.bool("is_kids", false),
                maxAgeRating = row.str("max_age_rating").ifEmpty { "TV-MA" }
            )
        }.orEmpty()
        BackendResult.Success(profiles)
    }

    suspend fun requestUploadTicket(
        accessToken: String,
        request: VideoUploadRequest
    ): BackendResult<VideoUploadTicket> = withContext(ioDispatcher) {
        if (!request.rights.isValidForUpload()) {
            return@withContext BackendResult.Failure(
                code = 403,
                message = "Content ownership and verified streaming rights are required before upload."
            )
        }
        if (!config.isSupabaseConfigured) {
            return@withContext BackendResult.NotConfigured(
                missingKeys = config.missingClientKeys,
                detail = "Supabase configuration required to request authorized Cloudflare upload URL."
            )
        }

        val payload = mapOf(
            "contentId" to request.contentId,
            "seasonId" to request.seasonId,
            "episodeId" to request.episodeId,
            "assetCategory" to request.assetCategory.apiValue,
            "filename" to request.filename,
            "maxDurationSeconds" to request.maxDurationSeconds,
            "ownershipType" to request.rights.ownershipType.apiValue,
            "rightsHolder" to request.rights.rightsHolder,
            "rightsVerified" to request.rights.rightsVerified
        )

        val response = executeJsonRequest(
            urlString = config.edgeFunctionUrl("create-video-upload"),
            method = "POST",
            bearerToken = accessToken,
            bodyMap = payload
        )

        val json = response.json
        if (response.statusCode !in 200..299 || json == null) {
            return@withContext BackendResult.Failure(
                code = response.statusCode,
                message = response.errorMessage ?: "Upload authorization failed"
            )
        }

        BackendResult.Success(
            VideoUploadTicket(
                videoAssetId = json.str("videoAssetId"),
                cloudflareUid = json.str("cloudflareUid"),
                uploadUrl = json.str("uploadUrl"),
                expiresAt = json.str("expiresAt")
            )
        )
    }

    suspend fun requestPlaybackAuthorization(
        accessToken: String?,
        videoAssetId: String,
        viewingProfileId: String? = null
    ): BackendResult<PlaybackAuthorizationDto> = withContext(ioDispatcher) {
        if (!config.isSupabaseConfigured) {
            return@withContext BackendResult.NotConfigured(
                missingKeys = config.missingClientKeys,
                detail = "Supabase configuration required for playback token authorization."
            )
        }

        val payload = buildMap<String, Any?> {
            put("videoAssetId", videoAssetId)
            if (!viewingProfileId.isNullOrBlank()) {
                put("viewingProfileId", viewingProfileId)
            }
        }
        val response = executeJsonRequest(
            urlString = config.edgeFunctionUrl("get-playback-authorization"),
            method = "POST",
            bearerToken = accessToken,
            bodyMap = payload
        )

        val json = response.json
        if (response.statusCode !in 200..299 || json == null) {
            return@withContext BackendResult.Failure(
                code = response.statusCode,
                message = response.errorMessage ?: "Playback authorization failed"
            )
        }

        BackendResult.Success(parsePlaybackAuthorization(json))
    }

    suspend fun syncPlaybackProgress(
        accessToken: String,
        sync: PlaybackProgressSyncDto
    ): BackendResult<Boolean> = withContext(ioDispatcher) {
        if (!config.isSupabaseConfigured) {
            return@withContext BackendResult.NotConfigured(
                missingKeys = config.missingClientKeys,
                detail = "Supabase configuration required for progress sync."
            )
        }

        val payload = mapOf(
            "videoAssetId" to sync.videoAssetId,
            "contentId" to sync.contentId,
            "viewingProfileId" to sync.viewingProfileId,
            "episodeId" to sync.episodeId,
            "positionSeconds" to sync.positionSeconds,
            "durationSeconds" to sync.durationSeconds,
            "selectedSubtitleLang" to sync.selectedSubtitleLang,
            "selectedAudioLang" to sync.selectedAudioLang,
            "devicePlatform" to sync.devicePlatform
        )

        val response = executeJsonRequest(
            urlString = config.edgeFunctionUrl("sync-playback-progress"),
            method = "POST",
            bearerToken = accessToken,
            bodyMap = payload
        )

        if (response.statusCode !in 200..299) {
            return@withContext BackendResult.Failure(
                code = response.statusCode,
                message = response.errorMessage ?: "Progress sync failed"
            )
        }
        BackendResult.Success(true)
    }

    private fun executeJsonRequest(
        urlString: String,
        method: String,
        bearerToken: String?,
        bodyMap: Map<String, Any?>?
    ): RawHttpResult = executeRawRequest(urlString, method, bearerToken, bodyMap)

    private fun executeRawRequest(
        urlString: String,
        method: String,
        bearerToken: String?,
        bodyMap: Map<String, Any?>?
    ): RawHttpResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("apikey", config.supabasePublishableKey)
                setRequestProperty("Content-Type", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (bodyMap != null) {
                    doOutput = true
                }
            }

            if (bodyMap != null) {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(ZpwJson.encodeObject(bodyMap))
                    writer.flush()
                }
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            val parsed = ZpwJson.parseObject(text)
            val errMsg = parsed?.str("error")?.ifEmpty {
                parsed.str("error_description").ifEmpty { parsed.str("msg") }
            }

            RawHttpResult(statusCode = code, json = parsed, rawText = text, errorMessage = errMsg?.ifEmpty { text })
        } catch (e: Exception) {
            RawHttpResult(statusCode = 0, json = null, rawText = "", errorMessage = e.message ?: "Network error")
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        internal fun parsePlaybackAuthorization(json: Map<String, Any?>): PlaybackAuthorizationDto {
            val subtitles = json.objList("subtitles").map { obj ->
                SubtitleTrackDto(
                    id = obj.str("id"),
                    languageCode = obj.str("language_code"),
                    label = obj.str("label"),
                    vttUrl = obj.str("vtt_url"),
                    isDefault = obj.bool("is_default", false)
                )
            }

            val audioTracks = json.objList("audioTracks").map { obj ->
                AudioTrackDto(
                    id = obj.str("id"),
                    languageCode = obj.str("language_code"),
                    label = obj.str("label"),
                    codec = obj.str("codec").ifEmpty { "aac" },
                    channels = obj.intOrNull("channels") ?: 2,
                    isDefault = obj.bool("is_default", false)
                )
            }

            val resumeObj = json.obj("resumeSession")
            val resume = if (resumeObj != null) {
                ResumeSessionDto(
                    positionSeconds = resumeObj.doubleVal("position_seconds", 0.0),
                    progressRatio = resumeObj.doubleVal("progress_ratio", 0.0).toFloat(),
                    selectedSubtitleLang = resumeObj.nullableStr("selected_subtitle_lang"),
                    selectedAudioLang = resumeObj.nullableStr("selected_audio_lang")
                )
            } else {
                null
            }

            val skipObj = json.obj("skipSegments")
            val skipSegments = if (skipObj != null) {
                SkipSegmentsDto(
                    introStartSeconds = (skipObj["introStartSeconds"] as? Number)?.toDouble(),
                    introEndSeconds = (skipObj["introEndSeconds"] as? Number)?.toDouble(),
                    creditsStartSeconds = (skipObj["creditsStartSeconds"] as? Number)?.toDouble()
                )
            } else {
                null
            }

            val seriesEpisodes = json.objList("seriesEpisodes").map { ep ->
                val seasonMeta = ep.obj("seasons")
                val epAssets = ep.objList("video_assets")
                val readyAsset = epAssets.firstOrNull { it.str("status") == "ready" } ?: epAssets.firstOrNull()
                val epIntroStart = (ep["intro_start_seconds"] as? Number)?.toDouble()
                val epIntroEnd = (ep["intro_end_seconds"] as? Number)?.toDouble()
                val epCreditsStart = (ep["credits_start_seconds"] as? Number)?.toDouble()
                SeriesEpisodeDto(
                    id = ep.str("id"),
                    seasonId = ep.str("season_id"),
                    seasonNumber = seasonMeta?.intOrNull("season_number") ?: 1,
                    episodeNumber = ep.intOrNull("episode_number") ?: 1,
                    title = ep.str("title"),
                    durationSeconds = ep.doubleVal("duration_seconds", 0.0),
                    videoAssetId = readyAsset?.str("id").orEmpty(),
                    skipSegments = if (epIntroStart != null || epCreditsStart != null) {
                        SkipSegmentsDto(epIntroStart, epIntroEnd, epCreditsStart)
                    } else {
                        null
                    }
                )
            }

            return PlaybackAuthorizationDto(
                videoAssetId = json.str("videoAssetId"),
                hlsManifestUrl = json.str("hlsManifestUrl"),
                playbackTokenExpiresInSeconds = json.intOrNull("playbackTokenExpiresInSeconds"),
                thumbnailUrl = json.nullableStr("thumbnailUrl"),
                durationSeconds = json.doubleVal("durationSeconds", 0.0),
                ageRating = json.str("ageRating").ifEmpty { "PG-13" },
                skipSegments = skipSegments,
                subtitles = subtitles,
                audioTracks = audioTracks,
                resumeSession = resume,
                seriesEpisodes = seriesEpisodes
            )
        }
    }

    private data class RawHttpResult(
        val statusCode: Int,
        val json: Map<String, Any?>?,
        val rawText: String,
        val errorMessage: String?
    )
}
