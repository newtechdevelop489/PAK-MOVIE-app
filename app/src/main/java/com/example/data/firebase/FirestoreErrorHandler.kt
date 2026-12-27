package com.example.data.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun handleFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String?,
        auth: FirebaseAuth = FirebaseAuth.getInstance()
    ): String {
        val currentUser = auth.currentUser
        val fsException = unwrapFirestoreException(error)
        val payload = JSONObject().apply {
            put("error", fsException?.message ?: error.message ?: "Unknown Firestore error")
            put("code", fsException?.code?.name ?: error::class.java.simpleName)
            put("operationType", operationType.value)
            put("path", path ?: "")
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid ?: "")
                    put("email", currentUser?.email ?: "")
                    put("emailVerified", currentUser?.isEmailVerified ?: false)
                    put("providerCount", currentUser?.providerData?.size ?: 0)
                }
            )
        }
        Log.e(TAG, payload.toString(), error)
        return when (fsException?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied by security rules (${operationType.value} $path)."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud database temporarily unreachable. Check your internet connection."
            else ->
                fsException?.localizedMessage ?: error.localizedMessage ?: "Database operation failed."
        }
    }
}
