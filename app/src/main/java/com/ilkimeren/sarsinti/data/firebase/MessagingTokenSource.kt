package com.ilkimeren.sarsinti.data.firebase

import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

/** Bu cihazın FCM token'ı. Aile Çemberi bildirimleri (14) bu token'a gönderilir. */
class MessagingTokenSource(private val messaging: FirebaseMessaging = FirebaseMessaging.getInstance()) {
    suspend fun token(): String = messaging.token.await()
}
