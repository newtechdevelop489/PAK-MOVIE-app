package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ZpwGeminiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class StructuredAgentAiOutput(
    val modelUsed: String,
    val healthScoreLabel: String,
    val summary: String,
    val findings: List<AiFinding>,
    val recommendations: List<String>,
    val planSteps: List<String> = emptyList(),
    val confidencePercent: Int = 85,
    val uncertaintyNotes: String = "",
    val delegateToAgentId: String = "",
    val delegateReason: String = ""
)

data class StructuredRecommendationAiOutput(
    val modelUsed: String,
    val summary: String,
    val recommendations: List<MovieRecommendationResult>
)

/**
 * Firebase AI Logic client powering all 13 existing ZINDAPAKWATCH / PAKMOVIES AI agents.
 * Uses App Check attestation (zero API key required), gemini-4-hydrogen (LOW) primary
 * with automatic failover to gemini-3.5-flash-lite (MINIMAL) on transient errors only.
 */
class ZpwGeminiEngine {

    private val sharedSystemInstruction = content {
        text(
            "You are part of the Zindapakwatch AI CONTROL CENTRE for ZindaPakWatch. " +
                "STRICT RULES: " +
                "1. The Movies pillar is EXCLUSIVELY for standalone MOVIES, short films, and documentaries. Never recommend or introduce series, anime, seasons, or episodic content. " +
                "2. Never fabricate metrics, cast names, release dates, trailers, checksums, or server incidents. Analyze ONLY the verified snapshot provided. " +
                "3. Never output passwords, API keys, tokens, or private user PII. " +
                "4. Mark sensitive changes (security, moderation, config edits, deletions, quota overrides) as requiresApproval=true. " +
                "5. Report honest confidencePercent (0-100) and state clearly in uncertaintyNotes anything that cannot be verified without external tools/credentials. " +
                "6. Respect strict free-tier limits: never suggest enabling paid billing or claiming unlimited storage."
        )
    }

    private val agentReportSchema = Schema.obj(
        properties = mapOf(
            "healthScoreLabel" to Schema.enumeration(
                values = listOf("Healthy", "Advisory", "Attention Needed", "Critical"),
                description = "Overall assessment label grounded strictly in the provided data"
            ),
            "summary" to Schema.string(description = "Concise 1-2 sentence executive diagnostic summary"),
            "planSteps" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concise planning steps used to analyze this task"
            ),
            "confidencePercent" to Schema.integer(description = "Honest confidence 0..100 grounded in completeness of provided snapshot"),
            "uncertaintyNotes" to Schema.string(description = "Brief honest note on any missing data or unconfigured external service limiting certainty"),
            "delegateToAgentId" to Schema.string(description = "Optional existing agent ID (e.g. stream_ai, movie_library, security_sentinel, database_intelligence, media_processing_ai) for follow-up handoff, or empty string"),
            "delegateReason" to Schema.string(description = "Short reason if delegating to another existing agent, else empty string"),
            "findings" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "severity" to Schema.enumeration(values = listOf("INFO", "WARNING", "HIGH")),
                        "title" to Schema.string(description = "Short finding title"),
                        "detail" to Schema.string(description = "Observed fact from the supplied snapshot"),
                        "recommendation" to Schema.string(description = "Actionable, safe remediation step"),
                        "requiresApproval" to Schema.boolean(description = "True if human Admin approval is required")
                    )
                ),
                description = "0 to 4 grounded diagnostic findings"
            ),
            "recommendations" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 prioritized recommendations"
            )
        )
    )

    private val recommendationSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Short line explaining the movie curation strategy"),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "movieId" to Schema.string(description = "Exact id from the provided movie catalog list"),
                        "title" to Schema.string(description = "Exact movie title from the provided catalog list"),
                        "reason" to Schema.string(description = "Concise 1-sentence reason tailored to preferences"),
                        "matchTag" to Schema.string(description = "Short 1-2 word badge like 'Top Match' or 'Hidden Gem'")
                    )
                ),
                description = "Up to 5 recommended movies ONLY from the provided catalog"
            )
        )
    )

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = sharedSystemInstruction,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryReportModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, agentReportSchema)
    }
    private val fallbackReportModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, agentReportSchema)
    }

    private val primaryRecModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, recommendationSchema)
    }
    private val fallbackRecModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, recommendationSchema)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        primaryName: String,
        fallback: GenerativeModel,
        fallbackName: String,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model $primaryName hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackName) }
    }

    suspend fun runAgentDiagnostic(
        agentId: AiAgentId,
        sanitizedSnapshot: String,
        timeoutOverrideMs: Long? = null,
        authorizedToolLabels: List<String> = emptyList(),
        feedbackContext: List<String> = emptyList(),
        onStreamChunk: (String) -> Unit
    ): Result<StructuredAgentAiOutput> {
        val safePrompt = buildString {
            append("Agent Identity: ${agentId.displayName} (id=${agentId.id})\n")
            append("Agent Mandate: ${agentId.roleSummary}\n")
            append("Permitted Actions: ${agentId.permittedActions.joinToString { it.label }}\n")
            if (authorizedToolLabels.isNotEmpty()) {
                append("Authorized Tools: ${authorizedToolLabels.joinToString()}\n")
            }
            if (feedbackContext.isNotEmpty()) {
                append("Prior Verified Operational Feedback:\n")
                feedbackContext.takeLast(3).forEach { append("- ${AiPrivacyRedactor.redact(it)}\n") }
            }
            append("\nVerified Live Snapshot:\n")
            append(AiPrivacyRedactor.redact(sanitizedSnapshot))
            append("\n\nFirst break the diagnostic into planSteps, then return the structured JSON report with honest confidencePercent and uncertaintyNotes.")
        }

        val effectivePrimaryTimeout = (timeoutOverrideMs ?: PRIMARY_TIMEOUT_MS).coerceIn(5_000L, 45_000L)

        return try {
            val (modelUsed, rawJson) = runWithFallback(
                primary = primaryReportModel,
                primaryName = "gemini-4-hydrogen",
                fallback = fallbackReportModel,
                fallbackName = "gemini-3.5-flash-lite"
            ) { model, name ->
                withTimeout(if (name == "gemini-4-hydrogen") effectivePrimaryTimeout else FALLBACK_TIMEOUT_MS) {
                    val buffer = StringBuilder()
                    model.generateContentStream(safePrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            onStreamChunk(buffer.toString())
                        }
                    }
                    name to buffer.toString()
                }
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Model returned an empty response."))
            }

            val json = JSONObject(rawJson)
            val healthLabel = json.optString("healthScoreLabel", "Advisory")
            val summary = json.optString("summary", "Diagnostic complete.")
            val planArray = json.optJSONArray("planSteps")
            val planSteps = buildList {
                if (planArray != null) {
                    for (i in 0 until planArray.length()) {
                        val s = planArray.optString(i, "").trim()
                        if (s.isNotEmpty()) add(s)
                    }
                }
            }
            val confidence = json.optInt("confidencePercent", 80).coerceIn(0, 100)
            val uncertainty = json.optString("uncertaintyNotes", "").trim()
            val delegateTarget = json.optString("delegateToAgentId", "").trim()
            val delegateReason = json.optString("delegateReason", "").trim()
            val findingsArray = json.optJSONArray("findings")
            val findings = buildList {
                if (findingsArray != null) {
                    for (i in 0 until findingsArray.length()) {
                        val obj = findingsArray.optJSONObject(i) ?: continue
                        add(
                            AiFinding(
                                severity = obj.optString("severity", "INFO"),
                                title = obj.optString("title", "Observation"),
                                detail = obj.optString("detail", ""),
                                recommendation = obj.optString("recommendation", ""),
                                requiresApproval = obj.optBoolean("requiresApproval", false)
                            )
                        )
                    }
                }
            }
            val recsArray = json.optJSONArray("recommendations")
            val recs = buildList {
                if (recsArray != null) {
                    for (i in 0 until recsArray.length()) {
                        val s = recsArray.optString(i, "").trim()
                        if (s.isNotEmpty()) add(s)
                    }
                }
            }

            Result.success(
                StructuredAgentAiOutput(
                    modelUsed = modelUsed,
                    healthScoreLabel = healthLabel,
                    summary = summary,
                    findings = findings,
                    recommendations = recs,
                    planSteps = planSteps,
                    confidencePercent = confidence,
                    uncertaintyNotes = uncertainty,
                    delegateToAgentId = delegateTarget,
                    delegateReason = delegateReason
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Agent ${agentId.id} timed out after fallback", e)
            Result.failure(IllegalStateException("AI analysis timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Agent ${agentId.id} Gemini call failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Firebase AI Logic request failed.", e))
        }
    }

    suspend fun generateMovieRecommendations(
        catalogJsonSummary: String,
        preferredGenres: List<String>,
        recentlyViewedTitles: List<String>,
        watchlistTitles: List<String>
    ): Result<StructuredRecommendationAiOutput> {
        val safePrompt = buildString {
            append("You are PAK MOVIE DISCOVERY AI for a MOVIES-ONLY streaming platform.\n")
            append("User preferred genres: ${preferredGenres.ifEmpty { listOf("Open to all movie genres") }.joinToString()}\n")
            append("Recently watched movies: ${recentlyViewedTitles.ifEmpty { listOf("None yet") }.joinToString()}\n")
            append("Watchlist movies: ${watchlistTitles.ifEmpty { listOf("None yet") }.joinToString()}\n\n")
            append("Available Movie Catalog (ONLY pick exact movieId & title from this list):\n")
            append(AiPrivacyRedactor.redact(catalogJsonSummary))
        }

        return try {
            val (modelUsed, rawJson) = runWithFallback(
                primary = primaryRecModel,
                primaryName = "gemini-4-hydrogen",
                fallback = fallbackRecModel,
                fallbackName = "gemini-3.5-flash-lite"
            ) { model, name ->
                val buffer = StringBuilder()
                model.generateContentStream(safePrompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                name to buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Recommendation model returned empty output."))
            }

            val json = JSONObject(rawJson)
            val summary = json.optString("summary", "Curated movies tailored for you.")
            val arr = json.optJSONArray("items")
            val items = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("movieId", "").trim()
                        val title = obj.optString("title", "").trim()
                        if (id.isNotEmpty() && title.isNotEmpty()) {
                            add(
                                MovieRecommendationResult(
                                    movieId = id,
                                    title = title,
                                    reason = obj.optString("reason", ""),
                                    matchTag = obj.optString("matchTag", "Pick")
                                )
                            )
                        }
                    }
                }
            }
            Result.success(
                StructuredRecommendationAiOutput(
                    modelUsed = modelUsed,
                    summary = summary,
                    recommendations = items
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Movie recommendation timed out", e)
            Result.failure(IllegalStateException("Recommendation request timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Movie recommendation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Could not load AI movie recommendations.", e))
        }
    }

    suspend fun analyzeMovieUploadWithAi(
        fileName: String,
        fileSizeLabel: String,
        adminHintTitle: String = "",
        adminHintLanguage: String = ""
    ): Result<MovieUploadAiAnalysis> {
        val safePrompt = buildString {
            append("You are ZPW METADATA INTELLIGENCE assisting ZindaPakWatch Movie Studio (standalone movies, short films, documentaries ONLY).\n")
            append("File name: ${AiPrivacyRedactor.redact(fileName)}\n")
            append("File size: $fileSizeLabel\n")
            if (adminHintTitle.isNotBlank()) append("Admin title hint: $adminHintTitle\n")
            if (adminHintLanguage.isNotBlank()) append("Admin language hint: $adminHintLanguage\n")
            append("STRICT RULE: Do NOT invent cast names, director names, release dates, or ratings. Only infer a clean title suggestion from the filename if obvious, suggest an appropriate genre label to review, draft a concise neutral synopsis marked as draft, and list missing verified fields (cast, director, release date, poster, backdrop, subtitles).")
        }
        val schema = Schema.obj(
            properties = mapOf(
                "suggestedTitle" to Schema.string(description = "Clean title derived from filename or hint"),
                "suggestedGenre" to Schema.string(description = "Suggested movie genre to confirm"),
                "synopsisDraft" to Schema.string(description = "Neutral draft synopsis clearly avoiding invented facts"),
                "missingMetadataNotes" to Schema.string(description = "Comma-separated list of missing verified metadata fields")
            )
        )
        return try {
            val model = buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, schema)
            val raw = withTimeout(PRIMARY_TIMEOUT_MS) {
                val buf = StringBuilder()
                model.generateContentStream(safePrompt).collect { buf.append(it.text.orEmpty()) }
                buf.toString()
            }
            val json = JSONObject(raw)
            Result.success(
                MovieUploadAiAnalysis(
                    suggestedTitle = json.optString("suggestedTitle", adminHintTitle.ifBlank { fileName.substringBeforeLast('.') }),
                    suggestedGenre = json.optString("suggestedGenre", "Drama"),
                    synopsisDraft = json.optString("synopsisDraft", "Draft awaiting verified Admin synopsis."),
                    missingMetadataNotes = json.optString("missingMetadataNotes", "director, cast, releaseDate, poster, subtitles")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Movie upload AI analysis failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "AI upload analysis unavailable.", e))
        }
    }

    suspend fun suggestShortMetadataWithAi(
        topicNote: String,
        genre: String
    ): Result<CreatorAiSuggestion> {
        val safePrompt = buildString {
            append("You are ZPW CREATOR AI helping a ZindaPakWatch Shorts creator write a clean title and engaging caption.\n")
            append("Creator topic/draft: ${AiPrivacyRedactor.redact(topicNote)}\n")
            append("Genre: $genre\n")
            append("Return concise, honest copy without clickbait or misleading claims.")
        }
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Concise Short title under 60 chars"),
                "caption" to Schema.string(description = "Short natural caption under 180 chars"),
                "suggestedGenre" to Schema.string(description = "Best matching Shorts category")
            )
        )
        return try {
            val model = buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, schema)
            val raw = withTimeout(PRIMARY_TIMEOUT_MS) {
                val buf = StringBuilder()
                model.generateContentStream(safePrompt).collect { buf.append(it.text.orEmpty()) }
                buf.toString()
            }
            val json = JSONObject(raw)
            Result.success(
                CreatorAiSuggestion(
                    title = json.optString("title", ""),
                    caption = json.optString("caption", ""),
                    suggestedGenre = json.optString("suggestedGenre", genre)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Creator AI unavailable.", e))
        }
    }
    suspend fun generateSocialPagePostWithAi(
        pageLabel: String,
        handle: String,
        platformName: String,
        pageUrl: String,
        pageDescription: String,
        catalogMovieSummaries: List<String>,
        recentPostTitles: List<String>
    ): Result<SocialAiPostDraft> {
        val safePrompt = buildString {
            append("You are ZPW SOCIAL PUBLISHER AI creating an engaging, authentic official post to publish INSIDE the ZindaPakWatch Android app.\n")
            append("Official Admin Social Page:\n")
            append("- Label: ${AiPrivacyRedactor.redact(pageLabel)}\n")
            if (handle.isNotBlank()) append("- Handle: ${AiPrivacyRedactor.redact(handle)}\n")
            append("- Platform: $platformName\n")
            append("- Official Page URL: $pageUrl\n")
            if (pageDescription.isNotBlank()) {
                append("- Page Notes: ${AiPrivacyRedactor.redact(pageDescription)}\n")
            }
            append("\nReal ZindaPakWatch Catalog Titles (reference ONLY titles from this list, or leave relatedMovieTitle empty):\n")
            if (catalogMovieSummaries.isEmpty()) {
                append("- (No uploaded catalog movies yet — write a welcoming community spotlight post promoting ZindaPakWatch standalone movies, short films, and documentaries and linking to the official page.)\n")
            } else {
                catalogMovieSummaries.take(8).forEach { append("- ${AiPrivacyRedactor.redact(it)}\n") }
            }
            if (recentPostTitles.isNotEmpty()) {
                append("\nAvoid repeating these recent post titles:\n")
                recentPostTitles.take(6).forEach { append("- ${AiPrivacyRedactor.redact(it)}\n") }
            }
            append(
                "\nSTRICT RULES:\n" +
                    "1. Movies-only platform: highlight ONLY standalone movies, short films, or documentaries. NEVER mention TV series, anime series, seasons, or episodes.\n" +
                    "2. Do NOT claim you scraped private posts or fetched live metrics from the external platform.\n" +
                    "3. Do NOT fabricate view counts, awards, cast names, or release dates not provided above.\n" +
                    "4. Invite viewers to explore ZindaPakWatch and visit the Admin's official $platformName page.\n" +
                    "5. Return crisp, warm, cinematic English copy ready for immediate in-app publishing."
            )
        }
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Catchy, honest headline under 70 characters"),
                "caption" to Schema.string(description = "2 to 4 crisp sentences (under 420 chars) promoting the movie/community update and official social page"),
                "hashtags" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 5 concise hashtags starting with #"
                ),
                "callToAction" to Schema.string(description = "Short CTA label like 'Visit Official YouTube' or 'Follow Our Page'"),
                "relatedMovieTitle" to Schema.string(description = "Exact title from the provided movie catalog if featured, otherwise empty string")
            )
        )
        return try {
            val primary = buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, schema)
            val fallback = buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, schema)
            val (modelUsed, rawJson) = runWithFallback(
                primary = primary,
                primaryName = "gemini-4-hydrogen",
                fallback = fallback,
                fallbackName = "gemini-3.5-flash-lite"
            ) { model, name ->
                val buf = StringBuilder()
                model.generateContentStream(safePrompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                name to buf.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty social post draft."))
            }
            val json = JSONObject(rawJson)
            val tagsArr = json.optJSONArray("hashtags")
            val tags = buildList {
                if (tagsArr != null) {
                    for (i in 0 until tagsArr.length()) {
                        val rawTag = tagsArr.optString(i, "").trim()
                        if (rawTag.isNotEmpty()) {
                            add(if (rawTag.startsWith("#")) rawTag else "#$rawTag")
                        }
                    }
                }
            }.distinct().take(6)
            Result.success(
                SocialAiPostDraft(
                    title = json.optString("title", "").trim().ifBlank { "$pageLabel Update" }.take(120),
                    caption = json.optString("caption", "").trim().ifBlank {
                        "Stay connected with our official $platformName page ($pageLabel) for standalone movie spotlights and ZindaPakWatch updates."
                    }.take(1000),
                    hashtags = tags.ifEmpty { listOf("#ZindaPakWatch", "#PakistaniCinema") },
                    callToAction = json.optString("callToAction", "Open $platformName Page").trim().take(80),
                    relatedMovieTitle = json.optString("relatedMovieTitle", "").trim().take(140),
                    modelUsed = modelUsed
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Social post AI generation timed out", e)
            Result.failure(IllegalStateException("AI post generation timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Social post AI generation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "AI social post generator unavailable.", e))
        }
    }
}

data class SocialAiPostDraft(
    val title: String,
    val caption: String,
    val hashtags: List<String>,
    val callToAction: String,
    val relatedMovieTitle: String,
    val modelUsed: String
)

data class MovieUploadAiAnalysis(
    val suggestedTitle: String,
    val suggestedGenre: String,
    val synopsisDraft: String,
    val missingMetadataNotes: String
)

data class CreatorAiSuggestion(
    val title: String,
    val caption: String,
    val suggestedGenre: String
)


