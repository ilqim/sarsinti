package com.ilkimeren.sarsinti.data.repository

import android.util.Log
import com.ilkimeren.sarsinti.data.firebase.AuthSource
import com.ilkimeren.sarsinti.data.firebase.FirestoreUserSource
import com.ilkimeren.sarsinti.data.firebase.MessagingTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Firebase hesabının durumu (Ayarlar'da gösterilir). */
sealed interface AccountState {
    data object Connecting : AccountState
    data class SignedIn(val uid: String, val hasFcmToken: Boolean) : AccountState
    /** İnternet yok ya da Firebase'e ulaşılamadı; cihazdaki özellikler etkilenmez. */
    data object Unavailable : AccountState
}

/**
 * Anonim kimlik ve `users/{uid}` belgesi (10). Firebase'e ulaşılamazsa uygulama çalışmaya devam eder;
 * [sync] bir sonraki açılışta, görünen ad değişince, FCM token yenilenince ya da "Tekrar dene" ile yeniden çalışır.
 */
interface AccountRepository {
    val state: StateFlow<AccountState>

    /** Gerekirse anonim giriş yapar, ardından görünen ad ve FCM token'ı `users/{uid}` belgesine yazar. */
    suspend fun sync()
}

class FirebaseAccountRepository(
    private val auth: AuthSource,
    private val users: FirestoreUserSource,
    private val messaging: MessagingTokenSource,
    private val settingsRepository: SettingsRepository,
) : AccountRepository {

    private val _state = MutableStateFlow<AccountState>(AccountState.Connecting)
    override val state: StateFlow<AccountState> = _state.asStateFlow()

    private val mutex = Mutex()

    override suspend fun sync() {
        mutex.withLock { syncLocked() }
    }

    private suspend fun syncLocked() {
        if (_state.value !is AccountState.SignedIn) _state.value = AccountState.Connecting
        try {
            val uid = auth.signInAnonymously()
            // Token alınamazsa (ör. Play hizmetleri yok) belge yine yazılır; token sonra eklenir.
            val token = try {
                messaging.token()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "FCM token alınamadı", e)
                null
            }
            val displayName = settingsRepository.settings.first().displayName
            // Çevrimdışıyken Firestore yazmayı yerelde bekletir ve bağlantı gelince gönderir;
            // await() o ana kadar dönmediği için süre sınırı konur.
            val written = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { users.upsert(uid, displayName, token) }
            _state.value = if (written != null) {
                AccountState.SignedIn(uid, hasFcmToken = token != null)
            } else {
                AccountState.Unavailable
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firebase eşitlemesi başarısız", e)
            _state.value = AccountState.Unavailable
        }
    }

    private companion object {
        const val TAG = "AccountRepository"
        const val WRITE_TIMEOUT_MILLIS = 15_000L
    }
}

/** Önizleme ve testler için; ağa çıkmaz. */
class FakeAccountRepository(initial: AccountState = AccountState.SignedIn("fake-uid", true)) : AccountRepository {
    private val _state = MutableStateFlow(initial)
    override val state: StateFlow<AccountState> = _state.asStateFlow()
    override suspend fun sync() = Unit
}
