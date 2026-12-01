package com.ilkimeren.sarsinti.data.repository

import android.util.Log
import com.ilkimeren.sarsinti.data.firebase.AuthSource
import com.ilkimeren.sarsinti.data.firebase.FirestoreCircleSource
import com.ilkimeren.sarsinti.data.model.Circle
import com.ilkimeren.sarsinti.data.model.CircleMember
import com.ilkimeren.sarsinti.data.model.CircleResponse
import com.ilkimeren.sarsinti.data.model.CircleResponseEntry
import com.ilkimeren.sarsinti.data.model.Coordinates
import com.ilkimeren.sarsinti.util.CircleBoardBuilder
import com.ilkimeren.sarsinti.util.InviteCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

/** Aile Çemberi ekranının veri durumu. */
sealed interface CircleState {
    data object Loading : CircleState

    /** Sunucuya ulaşılamadı. */
    data object Error : CircleState

    data class NoCircle(val myUid: String) : CircleState

    /**
     * @property members Görünen adlar (ad kaydı henüz gelmemiş üye listede olmayabilir).
     * @property responses Son 24 saatin depremlerine verilen yanıtlar (12d).
     */
    data class InCircle(
        val circle: Circle,
        val members: List<CircleMember>,
        val responses: List<CircleResponseEntry>,
        val myUid: String,
    ) : CircleState {
        val isOwner: Boolean get() = circle.ownerUid == myUid
    }
}

enum class CircleResult {
    OK,

    /** Çevrimdışı: Firestore kaydı cihazda bekletir, bağlantı gelince gönderir. */
    QUEUED,
    NO_DISPLAY_NAME,
    INVALID_CODE,
    ALREADY_IN_CIRCLE,
    NOT_IN_CIRCLE,

    /** Kod doğru ama katılınamadı (çember dolu olabilir; kural reddetti). */
    JOIN_REJECTED,
    FAILED,
}

/** Aile Çemberi (bağlam 3.8). Uygulama açıkken Firestore dinleyicileriyle anlık. */
interface CircleRepository {
    fun observe(): Flow<CircleState>
    suspend fun create(name: String): CircleResult
    suspend fun join(code: String): CircleResult
    /** Deprem yanıtını çembere yazar; çemberde değilse [CircleResult.NOT_IN_CIRCLE]. */
    suspend fun setResponse(response: CircleResponse): CircleResult

    /** 18: Daha önce yazılan yanıta konumu ekler (durumu değiştirmez). */
    suspend fun setResponseLocation(eventId: String, location: Coordinates): CircleResult
    suspend fun leave(): CircleResult
    suspend fun removeMember(memberUid: String): CircleResult
    suspend fun deleteCircle(): CircleResult

    /** Görünen ad değişince çemberdeki kaydı güncellenir (çemberde değilse bir şey yapmaz). */
    suspend fun updateDisplayName(displayName: String)
}

@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseCircleRepository(
    private val auth: AuthSource,
    private val source: FirestoreCircleSource,
    private val settingsRepository: SettingsRepository,
) : CircleRepository {

    override fun observe(): Flow<CircleState> = flow {
        val uid = auth.signInAnonymously()
        emitAll(
            source.observeMyCircle(uid).flatMapLatest { circle ->
                if (circle == null) {
                    flowOf(CircleState.NoCircle(uid))
                } else {
                    val since = System.currentTimeMillis() - CircleBoardBuilder.WINDOW_MILLIS
                    combine(
                        source.observeMembers(circle.id).resilient(),
                        source.observeResponses(circle.id, since).resilient(),
                    ) { members, responses -> CircleState.InCircle(circle, members, responses, uid) }
                }
            },
        )
    }
        .onStart { emit(CircleState.Loading) }
        .catch { e ->
            Log.w(TAG, "Çember okunamadı", e)
            emit(CircleState.Error)
        }

    override suspend fun create(name: String): CircleResult = guarded {
        val displayName = displayName() ?: return CircleResult.NO_DISPLAY_NAME
        val uid = auth.signInAnonymously()
        if (source.findMyCircle(uid) != null) return CircleResult.ALREADY_IN_CIRCLE
        // Kod çakışırsa (kural reddeder) yeni kodla tekrar denenir.
        var lastError: Exception? = null
        repeat(CODE_ATTEMPTS) {
            try {
                val written = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) {
                    source.create(uid, name.trim(), InviteCode.generate(), displayName)
                }
                return if (written != null) CircleResult.OK else CircleResult.QUEUED
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        Log.w(TAG, "Çember oluşturulamadı", lastError)
        CircleResult.FAILED
    }

    override suspend fun join(code: String): CircleResult = guarded {
        val displayName = displayName() ?: return CircleResult.NO_DISPLAY_NAME
        val normalized = InviteCode.normalize(code)
        if (!InviteCode.isValid(normalized)) return CircleResult.INVALID_CODE
        val uid = auth.signInAnonymously()
        if (source.findMyCircle(uid) != null) return CircleResult.ALREADY_IN_CIRCLE
        val circleId = source.circleIdForCode(normalized) ?: return CircleResult.INVALID_CODE
        try {
            source.join(circleId, uid, displayName)
            CircleResult.OK
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Çembere katılınamadı", e)
            CircleResult.JOIN_REJECTED
        }
    }

    override suspend fun setResponse(response: CircleResponse): CircleResult = guarded {
        val uid = auth.signInAnonymously()
        val circle = source.findMyCircle(uid) ?: return CircleResult.NOT_IN_CIRCLE
        val displayName = displayName() ?: return CircleResult.NO_DISPLAY_NAME
        val written = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) {
            source.setResponse(circle.id, uid, displayName, response)
        }
        if (written != null) CircleResult.OK else CircleResult.QUEUED
    }

    override suspend fun setResponseLocation(eventId: String, location: Coordinates): CircleResult = guarded {
        val uid = auth.signInAnonymously()
        val circle = source.findMyCircle(uid) ?: return CircleResult.NOT_IN_CIRCLE
        val written = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) {
            source.updateResponseLocation(circle.id, uid, eventId, location)
        }
        if (written != null) CircleResult.OK else CircleResult.QUEUED
    }

    override suspend fun leave(): CircleResult = guarded {
        val uid = auth.signInAnonymously()
        val circle = source.findMyCircle(uid) ?: return CircleResult.NOT_IN_CIRCLE
        // Sahip ayrılamaz; çemberi siler (ekran bu durumda "Çemberi sil" gösterir).
        if (circle.ownerUid == uid) return CircleResult.FAILED
        val written = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { source.removeMember(circle.id, uid) }
        if (written != null) CircleResult.OK else CircleResult.QUEUED
    }

    override suspend fun removeMember(memberUid: String): CircleResult = guarded {
        val uid = auth.signInAnonymously()
        val circle = source.findMyCircle(uid) ?: return CircleResult.NOT_IN_CIRCLE
        if (circle.ownerUid != uid || memberUid == uid) return CircleResult.FAILED
        val written = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { source.removeMember(circle.id, memberUid) }
        if (written != null) CircleResult.OK else CircleResult.QUEUED
    }

    override suspend fun deleteCircle(): CircleResult = guarded {
        val uid = auth.signInAnonymously()
        val circle = source.findMyCircle(uid) ?: return CircleResult.NOT_IN_CIRCLE
        if (circle.ownerUid != uid) return CircleResult.FAILED
        val written = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { source.delete(circle) }
        if (written != null) CircleResult.OK else CircleResult.QUEUED
    }

    override suspend fun updateDisplayName(displayName: String) {
        try {
            val uid = auth.currentUid ?: return
            val circle = source.findMyCircle(uid) ?: return
            withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { source.updateDisplayName(circle.id, uid, displayName) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Çemberdeki ad güncellenemedi", e)
        }
    }

    private suspend fun displayName(): String? = settingsRepository.settings.first().displayName

    /**
     * Katılırken sunucu üyeliği onaylamadan bir an önce okunursa yetki hatası gelir: birkaç kez
     * yeniden denenir (12b). Çemberden çıkarılınca da aynı hata gelir; o zaman çember dinleyicisi
     * zaten "çembersiz" yayımlar, bu kısa an boş listeyle geçilir.
     */
    private fun <T> Flow<List<T>>.resilient(): Flow<List<T>> = this
        .retryWhen { _, attempt ->
            (attempt < STATUS_RETRIES).also { retry -> if (retry) delay(STATUS_RETRY_DELAY_MILLIS * (attempt + 1)) }
        }
        .catch { emit(emptyList()) }

    /** Beklenmeyen hatalar (ağ, kural) tek yerde [CircleResult.FAILED] olur. */
    private inline fun guarded(block: () -> CircleResult): CircleResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Çember işlemi başarısız", e)
        CircleResult.FAILED
    }

    private companion object {
        const val TAG = "CircleRepository"
        const val CODE_ATTEMPTS = 3
        const val STATUS_RETRIES = 4L
        const val STATUS_RETRY_DELAY_MILLIS = 1_000L
        const val WRITE_TIMEOUT_MILLIS = 10_000L
    }
}

/** Önizleme ve testler için; ağa çıkmaz. */
class FakeCircleRepository(initial: CircleState = CircleState.NoCircle("me")) : CircleRepository {
    private val state = MutableStateFlow(initial)
    override fun observe(): Flow<CircleState> = state
    override suspend fun create(name: String): CircleResult {
        val circle = Circle("fake", name, "me", "123456", listOf("me"))
        state.value = CircleState.InCircle(circle, listOf(CircleMember("me", "Ben")), emptyList(), "me")
        return CircleResult.OK
    }
    override suspend fun join(code: String): CircleResult = CircleResult.INVALID_CODE
    override suspend fun setResponse(response: CircleResponse): CircleResult {
        state.update { current ->
            if (current !is CircleState.InCircle) return CircleResult.NOT_IN_CIRCLE
            val entry = CircleResponseEntry(
                "me", "Ben", response.eventId, response.eventLabel, response.eventTimeMillis,
                response.status, response.intensity, response.location, System.currentTimeMillis(),
            )
            current.copy(responses = current.responses.filterNot { it.uid == "me" && it.eventId == response.eventId } + entry)
        }
        return CircleResult.OK
    }
    override suspend fun setResponseLocation(eventId: String, location: Coordinates): CircleResult {
        state.update { current ->
            if (current !is CircleState.InCircle) return CircleResult.NOT_IN_CIRCLE
            current.copy(
                responses = current.responses.map {
                    if (it.uid == "me" && it.eventId == eventId) it.copy(location = location) else it
                },
            )
        }
        return CircleResult.OK
    }
    override suspend fun leave(): CircleResult = CircleResult.OK.also { state.value = CircleState.NoCircle("me") }
    override suspend fun removeMember(memberUid: String): CircleResult = CircleResult.OK
    override suspend fun deleteCircle(): CircleResult = CircleResult.OK.also { state.value = CircleState.NoCircle("me") }
    override suspend fun updateDisplayName(displayName: String) = Unit
}
