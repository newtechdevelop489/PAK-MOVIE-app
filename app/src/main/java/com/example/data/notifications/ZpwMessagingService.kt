package com.example.data.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives live Firebase Cloud Messaging (FCM) push notifications and token rotations
 * for the ZindaPakWatch Android client.
 */
class ZpwMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        ZpwFcmManager.persistRotatedTokenBestEffort(applicationContext, token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "ZindaPakWatch"
        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: remoteMessage.data["message"]
            ?: return
        val notifId = (remoteMessage.messageId ?: title).hashCode()
        ZpwFcmManager.showNotificationIfAllowed(applicationContext, title, body, notifId)
    }
}
