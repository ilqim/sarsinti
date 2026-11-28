package com.ilkimeren.sarsinti.messaging

import com.google.firebase.messaging.FirebaseMessagingService
import com.ilkimeren.sarsinti.SarsintiApplication

/**
 * FCM hizmeti. 10: yenilenen token `users/{uid}` belgesine yazılır.
 * 13: `deprem` konusundan gelen data mesajları (`onMessageReceived`) burada işlenecek.
 */
class SarsintiMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        (application as SarsintiApplication).syncAccount()
    }
}
