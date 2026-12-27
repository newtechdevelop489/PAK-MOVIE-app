package com.example

import com.example.data.notifications.ZpwFcmManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FcmRegistrationTest {

    @Test
    fun deriveDeviceDocId_isDeterministicAndSafe() {
        val tokenA = "fcm_token_sample_alpha_1234567890"
        val tokenB = "fcm_token_sample_beta_9876543210"
        val idA1 = ZpwFcmManager.deriveDeviceDocId(tokenA)
        val idA2 = ZpwFcmManager.deriveDeviceDocId("  $tokenA  ")
        val idB = ZpwFcmManager.deriveDeviceDocId(tokenB)

        assertEquals(idA1, idA2)
        assertNotEquals(idA1, idB)
        assertTrue(idA1.startsWith("android_"))
        assertTrue(!idA1.contains("/"))
    }

    @Test
    fun formatTokenPreview_redactsMiddleCharacters() {
        val preview = ZpwFcmManager.formatTokenPreview("abcdef1234567890zyxwvu")
        assertEquals("abcdef…zyxwvu", preview)
        assertEquals("", ZpwFcmManager.formatTokenPreview("   "))
        assertEquals("••••", ZpwFcmManager.formatTokenPreview("short"))
    }
}
