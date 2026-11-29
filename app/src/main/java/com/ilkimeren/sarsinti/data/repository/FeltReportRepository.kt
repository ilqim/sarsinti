package com.ilkimeren.sarsinti.data.repository

import android.util.Log
import com.ilkimeren.sarsinti.data.firebase.AuthSource
import com.ilkimeren.sarsinti.data.firebase.FirestoreFeltReportSource
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.FeltReport
import com.ilkimeren.sarsinti.util.DemoFeltReports
import com.ilkimeren.sarsinti.util.Distance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

/** Bir depremin yanıtları. */
sealed interface FeltReportsState {
    data object Loading : FeltReportsState

    /** @property myUid Bu cihazın anonim kimliği (kendi yanıtını bulmak için). */
    data class Loaded(val reports: List<FeltReport>, val myUid: String) : FeltReportsState

    /** Sunucuya ulaşılamadı. */
    data object Error : FeltReportsState
}

enum class FeltSubmitResult {
    SENT,

    /** Çevrimdışı: Firestore kaydı cihazda bekletir, bağlantı gelince gönderir. */
    QUEUED,

    /** Konumum yok (il/ilçe gerekli). */
    NO_HOME,
    FAILED,
}

/**
 * "Hissettiniz mi?" yanıtları (bağlam 3.7). Demo kayıtları (11 kararı) yalnızca bellekte tutulur,
 * sunucuya gönderilmez ve uygulama kapanınca silinir.
 */
interface FeltReportRepository {
    fun observe(eventId: String): Flow<FeltReportsState>

    /** Kaydı Konumum'daki il/ilçeyle gönderir; [intensity] yalnızca [felt] `true` ise. */
    suspend fun submit(eventId: String, felt: Boolean, intensity: Int?): FeltSubmitResult

    /** @return Üretildiyse `true` (il bulunamazsa `false`). */
    suspend fun generateDemo(earthquake: Earthquake): Boolean

    fun clearDemo(eventId: String)
}

class FirebaseFeltReportRepository(
    private val auth: AuthSource,
    private val source: FirestoreFeltReportSource,
    private val settingsRepository: SettingsRepository,
    private val locationRepository: LocationRepository,
) : FeltReportRepository {

    private val demoReports = MutableStateFlow<Map<String, List<FeltReport>>>(emptyMap())

    override fun observe(eventId: String): Flow<FeltReportsState> {
        val remote: Flow<FeltReportsState> = flow {
            emit(FeltReportsState.Loading)
            val uid = auth.signInAnonymously()
            source.observe(eventId).collect { emit(FeltReportsState.Loaded(it, uid)) }
        }.catch { e ->
            Log.w(TAG, "Yanıtlar okunamadı", e)
            emit(FeltReportsState.Error)
        }
        return combine(remote, demoReports.map { it[eventId].orEmpty() }) { state, demo ->
            when {
                state is FeltReportsState.Loaded -> state.copy(reports = state.reports + demo)
                // Sunucuya ulaşılamasa da sunumda demo verisi gösterilebilsin.
                state is FeltReportsState.Error && demo.isNotEmpty() -> FeltReportsState.Loaded(demo, myUid = "")
                else -> state
            }
        }
    }

    override suspend fun submit(eventId: String, felt: Boolean, intensity: Int?): FeltSubmitResult {
        val home = settingsRepository.settings.first().homeLocation ?: return FeltSubmitResult.NO_HOME
        return try {
            val uid = auth.signInAnonymously()
            val report = FeltReport(
                uid = uid,
                felt = felt,
                intensity = intensity?.takeIf { felt },
                province = home.province,
                district = home.district,
            )
            // Çevrimdışıyken await() bağlantı gelene kadar dönmez; kayıt yine de cihazda bekletilir.
            val written = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { source.write(eventId, report) }
            if (written != null) FeltSubmitResult.SENT else FeltSubmitResult.QUEUED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Yanıt gönderilemedi", e)
            FeltSubmitResult.FAILED
        }
    }

    override suspend fun generateDemo(earthquake: Earthquake): Boolean {
        val provinces = locationRepository.provinces()
        // Denizdeki depremlerde il yok: merkez üssüne en yakın il.
        val province = provinces.firstOrNull { it.name == earthquake.province }
            ?: provinces.minByOrNull {
                Distance.km(it.latitude, it.longitude, earthquake.latitude, earthquake.longitude)
            }
            ?: return false
        val reports = DemoFeltReports.generate(earthquake, province)
        if (reports.isEmpty()) return false
        demoReports.update { it + (earthquake.eventId to reports) }
        return true
    }

    override fun clearDemo(eventId: String) {
        demoReports.update { it - eventId }
    }

    private companion object {
        const val TAG = "FeltReportRepository"
        const val WRITE_TIMEOUT_MILLIS = 10_000L
    }
}

/** Önizleme ve testler için; ağa çıkmaz. */
class FakeFeltReportRepository(
    reports: List<FeltReport> = emptyList(),
    private val myUid: String = "me",
) : FeltReportRepository {
    private val state = MutableStateFlow(reports)

    override fun observe(eventId: String): Flow<FeltReportsState> =
        state.map { FeltReportsState.Loaded(it, myUid) }

    override suspend fun submit(eventId: String, felt: Boolean, intensity: Int?): FeltSubmitResult {
        state.update { list ->
            list.filterNot { it.uid == myUid } + FeltReport(myUid, felt, intensity?.takeIf { felt }, "Ankara", "Çankaya")
        }
        return FeltSubmitResult.SENT
    }

    override suspend fun generateDemo(earthquake: Earthquake): Boolean = false

    override fun clearDemo(eventId: String) = Unit
}
