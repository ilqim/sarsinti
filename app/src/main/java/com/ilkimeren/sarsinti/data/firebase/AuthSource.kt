package com.ilkimeren.sarsinti.data.firebase

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * Firebase Authentication — yalnızca anonim giriş (bağlam 4.1). Kimlik cihazda kalıcıdır;
 * uygulama verisi silinir ya da kaldırılırsa yeni bir anonim kimlik oluşur.
 */
class AuthSource(private val auth: FirebaseAuth = FirebaseAuth.getInstance()) {

    val currentUid: String? get() = auth.currentUser?.uid

    /**
     * Giriş yapılmışsa mevcut kimliği, yapılmamışsa yeni anonim kimliği döndürür (internet gerekir).
     * v1.0.1: açılışta birkaç yer (hesap eşitlemesi, FCM token, çember dinleyicileri) aynı anda
     * çağırınca her biri ayrı anonim kullanıcı oluşturuyordu; girişler sıraya alınır, ilk giriş
     * bitince bekleyenler aynı kimliği kullanır.
     */
    suspend fun signInAnonymously(): String {
        currentUid?.let { return it }
        return signInMutex.withLock {
            currentUid ?: checkNotNull(auth.signInAnonymously().await().user) {
                "Anonim giriş kullanıcı döndürmedi."
            }.uid
        }
    }

    private companion object {
        /** Uygulama genelinde tek giriş (aynı anda birden çok anonim kullanıcı oluşmasın). */
        val signInMutex = Mutex()
    }
}
