package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

data class FcmSyncResult(
    val isRegistered: Boolean,
    val tokenPreview: String,
    val notificationsPermissionGranted: Boolean,
    val statusMessage: String
)

/**
 * Manages Firebase Cloud Messaging (FCM) client registration, notification channel setup,
 * runtime permission checks, and owner-scoped device token persistence in Firestore.
 *
 * Note: Client-side registration and incoming push display run on the Firebase free tier.
 * Automated server-side fan-out requires a backend Admin SDK / Cloud Functions sender.
 */
object ZpwFcmManager {
    const val CHANNEL_ID = "zpw_alerts"
    const val CHANNEL_NAME = "ZindaPakWatch Alerts"
    private const val CHANNEL_DESCRIPTION = "Movie releases, Shorts replies, friend requests, and platform alerts."

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = CHANNEL_DESCRIPTION
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Generates a stable, non-PII Firestore document ID from the FCM token so each
     * app install updates its own record cleanly without leaking the raw token in paths.
     */
    fun deriveDeviceDocId(fcmToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(fcmToken.trim().toByteArray(Charsets.UTF_8))
        return "android_" + digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun formatTokenPreview(fcmToken: String): String {
        val clean = fcmToken.trim()
        if (clean.length <= 12) return if (clean.isEmpty()) "" else "••••"
        return "${clean.take(6)}…${clean.takeLast(6)}"
    }

    private fun firestoreDb(context: Context): FirebaseFirestore {
        val appContext = context.applicationContext
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        return FirebaseFirestore.getInstance(
            appContext.getString(R.string.firestore_database_id)
        )
    }

    suspend fun syncDeviceToken(context: Context, userId: String): FcmSyncResult {
        ensureNotificationChannel(context)
        val permissionGranted = hasNotificationPermission(context)
        if (userId.isBlank()) {
            return FcmSyncResult(
                isRegistered = false,
                tokenPreview = "",
                notificationsPermissionGranted = permissionGranted,
                statusMessage = "Sign in to register this device for push notifications."
            )
        }
        return try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isBlank()) {
                return FcmSyncResult(
                    isRegistered = false,
                    tokenPreview = "",
                    notificationsPermissionGranted = permissionGranted,
                    statusMessage = "FCM returned an empty token. Verify Play Services & network."
                )
            }
            saveTokenToFirestore(context, userId, token, permissionGranted)
            FcmSyncResult(
                isRegistered = true,
                tokenPreview = formatTokenPreview(token),
                notificationsPermissionGranted = permissionGranted,
                statusMessage = if (permissionGranted) {
                    "FCM Push Connected · Device registered"
                } else {
                    "FCM token saved · Allow notification permission to display alerts"
                }
            )
        } catch (e: Exception) {
            FcmSyncResult(
                isRegistered = false,
                tokenPreview = "",
                notificationsPermissionGranted = permissionGranted,
                statusMessage = "FCM registration unavailable: ${e.message ?: "check network/Play Services"}"
            )
        }
    }

    suspend fun saveTokenToFirestore(
        context: Context,
        userId: String,
        token: String,
        notificationsEnabled: Boolean
    ) {
        if (userId.isBlank() || token.isBlank()) return
        val deviceId = deriveDeviceDocId(token)
        val payload = hashMapOf<String, Any>(
            "deviceId" to deviceId,
            "userId" to userId,
            "fcmToken" to token,
            "platform" to "android",
            "notificationsEnabled" to notificationsEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestoreDb(context)
            .collection("users")
            .document(userId)
            .collection("devices")
            .document(deviceId)
            .set(payload, SetOptions.merge())
            .await()
    }

    suspend fun removeCurrentDeviceToken(context: Context, userId: String) {
        if (userId.isBlank()) return
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isNotBlank()) {
                val deviceId = deriveDeviceDocId(token)
                firestoreDb(context)
                    .collection("users")
                    .document(userId)
                    .collection("devices")
                    .document(deviceId)
                    .delete()
                    .await()
            }
        } catch (_: Exception) {
            // Non-blocking cleanup on sign-out
        }
    }

    fun showNotificationIfAllowed(context: Context, title: String, body: String, notificationId: Int) {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val pendingIntent = PendingIntent.getActivity(context, notificationId, launchIntent, pendingFlags)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "ZindaPakWatch" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked between check and notify
        }
    }

    fun persistRotatedTokenBestEffort(context: Context, token: String) {
        val uid = try {
            val appContext = context.applicationContext
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (uid.isBlank() || token.isBlank()) return
        val deviceId = deriveDeviceDocId(token)
        val payload = hashMapOf<String, Any>(
            "deviceId" to deviceId,
            "userId" to uid,
            "fcmToken" to token,
            "platform" to "android",
            "notificationsEnabled" to hasNotificationPermission(context),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            firestoreDb(context)
                .collection("users")
                .document(uid)
                .collection("devices")
                .document(deviceId)
                .set(payload, SetOptions.merge())
        } catch (_: Exception) {
            // Will re-sync on next app launch/sign-in
        }
    }
}
