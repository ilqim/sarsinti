package com.ilkimeren.sarsinti.data.firebase

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * `users/{uid}` belgesi (bağlam 4.5). Yalnızca görünen ad, FCM token ve zamanlar tutulur;
 * konum, il ve ilçe **gönderilmez** (10 kararı). Kurallar: `firestore.rules`.
 */
class FirestoreUserSource(private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    suspend fun upsert(uid: String, displayName: String?, fcmToken: String?) {
        val document = firestore.collection(USERS).document(uid)
        val exists = document.get().await().exists()
        val data = buildMap<String, Any?> {
            put(DISPLAY_NAME, displayName)
            put(FCM_TOKEN, fcmToken)
            put(UPDATED_AT, FieldValue.serverTimestamp())
            if (!exists) put(CREATED_AT, FieldValue.serverTimestamp())
        }
        document.set(data, SetOptions.merge()).await()
    }

    private companion object {
        const val USERS = "users"
        const val DISPLAY_NAME = "displayName"
        const val FCM_TOKEN = "fcmToken"
        const val CREATED_AT = "createdAt"
        const val UPDATED_AT = "updatedAt"
    }
}
