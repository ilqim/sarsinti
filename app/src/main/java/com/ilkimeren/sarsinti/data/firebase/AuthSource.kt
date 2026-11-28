package com.ilkimeren.sarsinti.data.firebase

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

/**
 * Firebase Authentication — yalnızca anonim giriş (bağlam 4.1). Kimlik cihazda kalıcıdır;
 * uygulama verisi silinir ya da kaldırılırsa yeni bir anonim kimlik oluşur.
 */
class AuthSource(private val auth: FirebaseAuth = FirebaseAuth.getInstance()) {

    val currentUid: String? get() = auth.currentUser?.uid

    /** Giriş yapılmışsa mevcut kimliği, yapılmamışsa yeni anonim kimliği döndürür (internet gerekir). */
    suspend fun signInAnonymously(): String {
        currentUid?.let { return it }
        val user = checkNotNull(auth.signInAnonymously().await().user) { "Anonim giriş kullanıcı döndürmedi." }
        return user.uid
    }
}
