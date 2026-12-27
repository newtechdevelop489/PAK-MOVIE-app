package com.example.data.config

import com.example.BuildConfig

/**
 * Resolves public client-side backend configuration from BuildConfig.
 * Private server credentials (Supabase service_role key, Cloudflare API token,
 * Stream signing keys) are strictly excluded from client builds.
 */
data class BackendEnvironmentConfig(
    val environment: String = BuildConfig.ZPW_ENVIRONMENT,
    val supabaseUrl: String = BuildConfig.SUPABASE_URL,
    val supabasePublishableKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
    internal val allowLocalhostHttpForTest: Boolean = false
) {
    val normalizedSupabaseUrl: String
        get() = supabaseUrl.trim().trimEnd('/')

    val isSupabaseUrlValid: Boolean
        get() = (normalizedSupabaseUrl.startsWith("https://") ||
            (allowLocalhostHttpForTest && normalizedSupabaseUrl.startsWith("http://127.0.0.1:"))) &&
            !normalizedSupabaseUrl.contains("YOUR_PROJECT_REF") &&
            !normalizedSupabaseUrl.contains("unconfigured") &&
            !normalizedSupabaseUrl.endsWith(".invalid")

    val isPublishableKeyPresent: Boolean
        get() = supabasePublishableKey.trim().isNotEmpty() &&
            !supabasePublishableKey.contains("YOUR_SUPABASE") &&
            !supabasePublishableKey.contains("unconfigured")

    val isSupabaseConfigured: Boolean
        get() = isSupabaseUrlValid && isPublishableKeyPresent

    val missingClientKeys: List<String>
        get() = buildList {
            if (!isSupabaseUrlValid) add("SUPABASE_URL")
            if (!isPublishableKeyPresent) add("SUPABASE_PUBLISHABLE_KEY")
        }

    fun authEndpoint(path: String): String =
        "$normalizedSupabaseUrl/auth/v1/${path.trimStart('/')}"

    fun edgeFunctionUrl(functionName: String): String =
        "$normalizedSupabaseUrl/functions/v1/${functionName.trimStart('/')}"
}
