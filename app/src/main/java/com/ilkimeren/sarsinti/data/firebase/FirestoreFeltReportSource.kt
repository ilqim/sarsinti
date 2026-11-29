package com.ilkimeren.sarsinti.data.firebase

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.ilkimeren.sarsinti.data.model.FeltReport
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * `feltReports/{eventId}/reports/{uid}` (bağlam 4.5). Belge kimliği uid olduğu için kişi başı tek kayıt;
 * tekrar gönderilirse güncellenir. Kurallar: `firestore.rules`.
 */
class FirestoreFeltReportSource(private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    private fun reports(eventId: String) =
        firestore.collection(FELT_REPORTS).document(eventId).collection(REPORTS)

    /** Depremin tüm yanıtları; değiştikçe yeniden yayımlanır (ekran açıkken anlık). */
    fun observe(eventId: String): Flow<List<FeltReport>> = callbackFlow {
        val registration = reports(eventId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.toFeltReport() })
        }
        awaitClose { registration.remove() }
    }

    suspend fun write(eventId: String, report: FeltReport) {
        val data = mapOf(
            FELT to report.felt,
            INTENSITY to report.intensity,
            PROVINCE to report.province,
            DISTRICT to report.district,
            CREATED_AT to FieldValue.serverTimestamp(),
            IS_DEMO to false,
        )
        reports(eventId).document(report.uid).set(data).await()
    }

    private fun DocumentSnapshot.toFeltReport(): FeltReport? {
        val felt = getBoolean(FELT) ?: return null
        return FeltReport(
            uid = id,
            felt = felt,
            intensity = getLong(INTENSITY)?.toInt()?.takeIf { felt },
            province = getString(PROVINCE),
            district = getString(DISTRICT),
            isDemo = getBoolean(IS_DEMO) ?: false,
        )
    }

    private companion object {
        const val FELT_REPORTS = "feltReports"
        const val REPORTS = "reports"
        const val FELT = "felt"
        const val INTENSITY = "intensity"
        const val PROVINCE = "province"
        const val DISTRICT = "district"
        const val CREATED_AT = "createdAt"
        const val IS_DEMO = "isDemo"
    }
}
