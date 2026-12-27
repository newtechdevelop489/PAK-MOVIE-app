package com.example

import com.example.data.auth.ZpwCredentialAuthHelper
import com.example.data.network.ServerNodeRole
import com.example.data.network.ZpwServerClusterManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthAndSupplementaryCloudTest {

    @Test
    fun resolvePrimaryProvider_detectsAppleAndGoogleCorrectly() {
        assertEquals("apple", ZpwCredentialAuthHelper.resolvePrimaryProvider(listOf("apple.com")))
        assertEquals("google", ZpwCredentialAuthHelper.resolvePrimaryProvider(listOf("google.com")))
        assertEquals("google", ZpwCredentialAuthHelper.resolvePrimaryProvider(listOf("apple.com", "google.com")))
        assertEquals("google", ZpwCredentialAuthHelper.resolvePrimaryProvider(emptyList()))
    }

    @Test
    fun isPrivateRelayEmail_matchesAppleRelayDomainOnly() {
        assertTrue(ZpwCredentialAuthHelper.isPrivateRelayEmail("abc123@privaterelay.appleid.com"))
        assertTrue(ZpwCredentialAuthHelper.isPrivateRelayEmail("  XYZ@PRIVATERELAY.APPLEID.COM "))
        assertFalse(ZpwCredentialAuthHelper.isPrivateRelayEmail("ddgo4763@gmail.com"))
        assertFalse(ZpwCredentialAuthHelper.isPrivateRelayEmail(null))
        assertFalse(ZpwCredentialAuthHelper.isPrivateRelayEmail(""))
    }

    @Test
    fun canUnlinkProvider_blocksLockingOutLastSignInMethod() {
        assertFalse(ZpwCredentialAuthHelper.canUnlinkProvider(listOf("google.com"), "google.com"))
        assertFalse(ZpwCredentialAuthHelper.canUnlinkProvider(emptyList(), "apple.com"))
        assertTrue(ZpwCredentialAuthHelper.canUnlinkProvider(listOf("google.com", "apple.com"), "apple.com"))
        assertFalse(ZpwCredentialAuthHelper.canUnlinkProvider(listOf("google.com", "apple.com"), "password"))
    }

    @Test
    fun generateNonceHex_producesUniqueLowercaseHexTokens() {
        val a = ZpwCredentialAuthHelper.generateNonceHex(16)
        val b = ZpwCredentialAuthHelper.generateNonceHex(16)
        assertEquals(32, a.length)
        assertEquals(32, b.length)
        assertTrue(a.matches(Regex("^[0-9a-f]{32}$")))
        assertNotEquals(a, b)
    }

    @Test
    fun serverCluster_includesSupplementaryFreeCloudNodesAndExcludesThemFromHlsFailover() {
        val summary = ZpwServerClusterManager.summary.value
        assertTrue(summary.totalNodes >= 14)

        val cfNode = summary.nodes.firstOrNull { it.id == "srv_cloud_cf_13" }
        val googNode = summary.nodes.firstOrNull { it.id == "srv_cloud_goog_14" }
        assertTrue(cfNode != null && cfNode.role == ServerNodeRole.SUPPLEMENTARY_CLOUD)
        assertTrue(googNode != null && googNode.role == ServerNodeRole.SUPPLEMENTARY_CLOUD)

        val failoverUrls = ZpwServerClusterManager.getRankedFailoverUrls()
        assertFalse(failoverUrls.contains("https://www.cloudflare.com/cdn-cgi/trace"))
        assertFalse(failoverUrls.contains("https://dns.google/resolve?name=firebase.googleapis.com"))
        assertFalse(failoverUrls.contains("https://firebase.googleapis.com"))
        assertTrue(failoverUrls.size >= 10)
    }
}
