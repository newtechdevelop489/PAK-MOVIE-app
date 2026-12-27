package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.data.ai.configureAppCheck
import com.example.ui.navigation.ZpwAppShell
import com.example.ui.theme.ZindapakwatchTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

interface ZpwPipHost {
    fun requestPictureInPicture(): Boolean
    fun setAutoPipEnabled(enabled: Boolean)
}

val LocalZpwPipHost = compositionLocalOf<ZpwPipHost?> { null }

class MainActivity : ComponentActivity(), ZpwPipHost {
    private var autoPipActive = false
    private var pendingDeepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        pendingDeepLink = intent?.data?.toString()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalZpwPipHost provides this) {
                ZpwAppShell(
                    pendingDeepLink = pendingDeepLink,
                    onDeepLinkConsumed = { pendingDeepLink = null }
                )
            }
        }
        window.decorView.post {
            lifecycleScope.launch(Dispatchers.IO) {
                com.example.data.notifications.ZpwFcmManager.ensureNotificationChannel(applicationContext)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val uriStr = intent.data?.toString()
        if (!uriStr.isNullOrBlank()) {
            pendingDeepLink = uriStr
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (autoPipActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            requestPictureInPicture()
        }
    }

    override fun requestPictureInPicture(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setSeamlessResizeEnabled(true)
                    }
                }
                .build()
            enterPictureInPictureMode(params)
        } catch (_: IllegalStateException) {
            false
        }
    }

    override fun setAutoPipEnabled(enabled: Boolean) {
        autoPipActive = enabled
    }
}
