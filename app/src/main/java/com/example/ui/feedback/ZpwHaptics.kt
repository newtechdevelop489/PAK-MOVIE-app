package com.example.ui.feedback

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

enum class ZpwHapticType {
    NavChange,
    ButtonTap,
    Success,
    Impact,
    Reject
}

class ZpwHaptics(var enabled: Boolean = true) {
    fun perform(view: View?, type: ZpwHapticType) {
        if (!enabled || view == null) return
        val constant = when (type) {
            ZpwHapticType.NavChange -> HapticFeedbackConstants.CLOCK_TICK
            ZpwHapticType.ButtonTap -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                HapticFeedbackConstants.CONTEXT_CLICK
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            ZpwHapticType.Success -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            ZpwHapticType.Impact -> HapticFeedbackConstants.LONG_PRESS
            ZpwHapticType.Reject -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
        }
        try {
            view.performHapticFeedback(constant)
        } catch (_: Exception) {
            // Gracefully ignore on devices without vibrator hardware
        }
    }
}
