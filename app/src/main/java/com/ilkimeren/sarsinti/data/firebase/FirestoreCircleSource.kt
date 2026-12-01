package com.ilkimeren.sarsinti.data.firebase

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.ilkimeren.sarsinti.data.model.Circle
import com.ilkimeren.sarsinti.data.model.CircleResponse
import com.ilkimeren.sarsinti.data.model.CircleResponseEntry
import com.ilkimeren.sarsinti.data.model.CircleMember
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.Coordinates
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Aile Çemberi (bağlam 4.5): `circles/{id}`, `circles/{id}/statuses/{uid}` (üyenin görünen adı),
 * `circles/{id}/responses/{eventId}_{uid}` (deprem yanıtları, 12d), `inviteCodes/{code}`.
 * Birden çok belgeye dokunan işlemler toplu yazma (batch) ile yapılır; kurallar `getAfter` ile
 * toplu yazmanın sonucunu denetler (`firestore.rules`).
 */
class FirestoreCircleSource(private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    private val circles get() = firestore.collection(CIRCLES)
    private fun statuses(circleId: String) = circles.document(circleId).collection(STATUSES)
    private fun responses(circleId: String) = circles.document(circleId).collection(RESPONSES)
    private fun inviteCode(code: String) = firestore.collection(INVITE_CODES).document(code)

    /** Kullanıcının üye olduğu çember (yoksa `null`); değiştikçe yeniden yayımlanır. */
    fun observeMyCircle(uid: String): Flow<Circle?> = callbackFlow {
        val registration = circles.whereArrayContains(MEMBER_UIDS, uid).limit(1)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) trySend(snapshot.documents.firstOrNull()?.toCircle())
            }
        awaitClose { registration.remove() }
    }

    /** [sinceMillis] (deprem zamanı) sonrasındaki yanıtlar; değiştikçe yeniden yayımlanır. */
    fun observeResponses(circleId: String, sinceMillis: Long): Flow<List<CircleResponseEntry>> = callbackFlow {
        val registration = responses(circleId).whereGreaterThanOrEqualTo(EVENT_TIME, sinceMillis)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.toResponse() })
            }
        awaitClose { registration.remove() }
    }

    fun observeMembers(circleId: String): Flow<List<CircleMember>> = callbackFlow {
        val registration = statuses(circleId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) trySend(snapshot.documents.map { it.toMember() })
        }
        awaitClose { registration.remove() }
    }

    /** Tek seferlik okuma (işlemlerden önce); çevrimdışıyken önbellekten. */
    suspend fun findMyCircle(uid: String): Circle? = try {
        circles.whereArrayContains(MEMBER_UIDS, uid).limit(1).get().await().documents.firstOrNull()?.toCircle()
    } catch (e: Exception) {
        circles.whereArrayContains(MEMBER_UIDS, uid).limit(1).get(Source.CACHE).await().documents.firstOrNull()?.toCircle()
    }

    /** Davet kodunun çemberi; kod yoksa `null`. İnternet gerekir. */
    suspend fun circleIdForCode(code: String): String? =
        inviteCode(code).get(Source.SERVER).await().getString(CIRCLE_ID)

    /**
     * Çember + davet kodu + kurucunun durumsuz kaydı tek seferde yazılır. Kod başka çemberde
     * kullanılıyorsa kural reddeder (var olan belgeye yazmak "güncelleme" sayılır); çağıran yeni kodla dener.
     */
    suspend fun create(uid: String, name: String, code: String, displayName: String) {
        val circle = circles.document()
        firestore.batch()
            .set(
                circle,
                mapOf(
                    NAME to name,
                    OWNER_UID to uid,
                    INVITE_CODE to code,
                    MEMBER_UIDS to listOf(uid),
                    CREATED_AT to FieldValue.serverTimestamp(),
                ),
            )
            .set(inviteCode(code), mapOf(CIRCLE_ID to circle.id, CREATED_AT to FieldValue.serverTimestamp()))
            .set(statuses(circle.id).document(uid), emptyStatus(displayName))
            .commit()
            .await()
    }

    suspend fun join(circleId: String, uid: String, displayName: String) {
        firestore.batch()
            .update(circles.document(circleId), MEMBER_UIDS, FieldValue.arrayUnion(uid))
            .set(statuses(circleId).document(uid), emptyStatus(displayName))
            .commit()
            .await()
    }

    /**
     * Bir depreme verilen yanıt (12d): her deprem için ayrı belge (`{eventId}_{uid}`), böylece sonraki
     * depremin yanıtı öncekini (ör. açık bir yardım isteğini) silmez. Aynı depreme yeniden yanıt güncellenir.
     */
    suspend fun setResponse(circleId: String, uid: String, displayName: String, response: CircleResponse) {
        responses(circleId).document("${response.eventId}_$uid").set(
            mapOf(
                UID to uid,
                DISPLAY_NAME to displayName,
                EVENT_ID to response.eventId,
                EVENT_LABEL to response.eventLabel,
                EVENT_TIME to response.eventTimeMillis,
                STATUS to response.status.name,
                INTENSITY to response.intensity,
                LAT to response.location?.latitude,
                LON to response.location?.longitude,
                UPDATED_AT to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    /**
     * 18: Yanıt konumsuz yazıldıktan sonra konum gelince yalnızca konum eklenir. Yanıtın durumu
     * değişmez: arada "Artık güvendeyim" denmişse geç gelen konum onu yardım isteğine çevirmez.
     */
    suspend fun updateResponseLocation(circleId: String, uid: String, eventId: String, location: Coordinates) {
        responses(circleId).document("${eventId}_$uid").update(
            mapOf(
                LAT to location.latitude,
                LON to location.longitude,
                UPDATED_AT to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    /** Görünen ad değişince kendi kaydındaki ad güncellenir (durum ve zaman korunur). */
    suspend fun updateDisplayName(circleId: String, uid: String, displayName: String) {
        statuses(circleId).document(uid).update(DISPLAY_NAME, displayName).await()
    }

    /** Ayrılma (kendisi) ya da çıkarma (sahip): üyelikten, ad kaydından ve yanıtlarından silinir. */
    suspend fun removeMember(circleId: String, memberUid: String) {
        val memberResponses = responses(circleId).whereEqualTo(UID, memberUid).get().await().documents
        val batch = firestore.batch()
            .update(circles.document(circleId), MEMBER_UIDS, FieldValue.arrayRemove(memberUid))
            .delete(statuses(circleId).document(memberUid))
        memberResponses.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    /** Yalnızca sahip: tüm ad kayıtları, yanıtlar, davet kodu ve çember silinir. */
    suspend fun delete(circle: Circle) {
        val allResponses = responses(circle.id).get().await().documents
        val batch = firestore.batch()
        circle.memberUids.forEach { batch.delete(statuses(circle.id).document(it)) }
        allResponses.forEach { batch.delete(it.reference) }
        batch.delete(inviteCode(circle.inviteCode))
        batch.delete(circles.document(circle.id))
        batch.commit().await()
    }

    private fun emptyStatus(displayName: String) = mapOf(
        DISPLAY_NAME to displayName,
        UPDATED_AT to FieldValue.serverTimestamp(),
    )

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toCircle(): Circle? {
        val ownerUid = getString(OWNER_UID) ?: return null
        return Circle(
            id = id,
            name = getString(NAME).orEmpty(),
            ownerUid = ownerUid,
            inviteCode = getString(INVITE_CODE).orEmpty(),
            memberUids = (get(MEMBER_UIDS) as? List<String>).orEmpty(),
        )
    }

    private fun DocumentSnapshot.toMember(): CircleMember = CircleMember(uid = id, displayName = getString(DISPLAY_NAME))

    private fun DocumentSnapshot.toResponse(): CircleResponseEntry? {
        val status = getString(STATUS)?.let { value -> CircleStatus.entries.firstOrNull { it.name == value } } ?: return null
        val lat = getDouble(LAT)
        val lon = getDouble(LON)
        return CircleResponseEntry(
            uid = getString(UID) ?: return null,
            displayName = getString(DISPLAY_NAME),
            eventId = getString(EVENT_ID) ?: return null,
            eventLabel = getString(EVENT_LABEL),
            eventTimeMillis = getLong(EVENT_TIME) ?: return null,
            status = status,
            intensity = getLong(INTENSITY)?.toInt(),
            location = if (lat != null && lon != null) Coordinates(lat, lon) else null,
            // Sunucu zamanı henüz gelmediyse (yerel yazma) tahmini zaman.
            updatedAtMillis = getTimestamp(UPDATED_AT, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time,
        )
    }

    private companion object {
        const val CIRCLES = "circles"
        const val STATUSES = "statuses"
        const val RESPONSES = "responses"
        const val UID = "uid"
        const val EVENT_TIME = "eventTimeMillis"
        const val INVITE_CODES = "inviteCodes"
        const val NAME = "name"
        const val OWNER_UID = "ownerUid"
        const val INVITE_CODE = "inviteCode"
        const val MEMBER_UIDS = "memberUids"
        const val CREATED_AT = "createdAt"
        const val CIRCLE_ID = "circleId"
        const val DISPLAY_NAME = "displayName"
        const val STATUS = "status"
        const val LAT = "lat"
        const val LON = "lon"
        const val UPDATED_AT = "updatedAt"
        const val INTENSITY = "intensity"
        const val EVENT_ID = "eventId"
        const val EVENT_LABEL = "eventLabel"
    }
}
