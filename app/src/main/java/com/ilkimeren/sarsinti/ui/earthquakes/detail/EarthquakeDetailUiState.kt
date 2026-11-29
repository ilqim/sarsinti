package com.ilkimeren.sarsinti.ui.earthquakes.detail

import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.FeltEligibility
import com.ilkimeren.sarsinti.data.model.FeltReport
import com.ilkimeren.sarsinti.data.model.FeltSummary
import com.ilkimeren.sarsinti.data.model.NearbyEarthquake

/** Deprem detay ekranının durumu. */
data class EarthquakeDetailUiState(
    val isLoading: Boolean = true,
    /** `null` ve yükleme bittiyse deprem önbellekte yok (ör. saklama süresini geçip silindi). */
    val earthquake: Earthquake? = null,
    /** Aynı bölgedeki diğer depremler, en yenisi önce. */
    val nearby: List<NearbyEarthquake> = emptyList(),
    /** "x dk önce" metinleri için şimdiki zaman; dakikada bir güncellenir. */
    val nowMillis: Long = 0L,
    /** Konumum'a uzaklık; Konumum seçilmemişse `null`. */
    val distanceFromHomeKm: Double? = null,
    /** "Hissettiniz mi?" bölümü (11). */
    val felt: FeltUiState = FeltUiState(),
) {
    val isNotFound: Boolean
        get() = !isLoading && earthquake == null
}

/** Hissedilme bölümü (bağlam 3.7). */
data class FeltUiState(
    val isLoading: Boolean = true,
    /** Sunucuya ulaşılamadı. */
    val isError: Boolean = false,
    val summary: FeltSummary? = null,
    /** Bu kullanıcının yanıtı; yoksa `null`. */
    val myReport: FeltReport? = null,
    val eligibility: FeltEligibility = FeltEligibility.ELIGIBLE,
    /** Sunum modu: demo verisi üret / sil düğmeleri. */
    val demoMode: Boolean = false,
    val isSubmitting: Boolean = false,
    val message: FeltMessage? = null,
    /** 1–5 puan paneli açık mı (yalnızca yanıt verilebiliyorsa gösterilir). */
    val showRatingSheet: Boolean = false,
    /** Aile Çemberi'ndeki bu depreme yanıtım (12c/12d); çemberde değilse ya da yanıt yoksa `null`. */
    val myCircleStatus: CircleStatus? = null,
)

enum class FeltMessage {
    SENT,

    /** Yanıt kaydedildi ve Aile Çemberi'ne de yazıldı. */
    SENT_WITH_CIRCLE,
    QUEUED,
    FAILED,
    NO_HOME,
    DEMO_FAILED,
}
