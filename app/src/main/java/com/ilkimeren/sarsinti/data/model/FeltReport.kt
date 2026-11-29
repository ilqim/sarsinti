package com.ilkimeren.sarsinti.data.model

/**
 * "Hissettiniz mi?" yanıtı (bağlam 3.7). Firestore'da `feltReports/{eventId}/reports/{uid}`.
 * Tam konum yoktur; il ve ilçe Konumum'dan gelir.
 *
 * @property intensity 1–5; [felt] `false` ise `null`.
 * @property isDemo Sunum için cihazda üretilen kayıt (sunucuya gönderilmez).
 */
data class FeltReport(
    val uid: String,
    val felt: Boolean,
    val intensity: Int?,
    val province: String?,
    val district: String?,
    val isDemo: Boolean = false,
) {
    companion object {
        const val MIN_INTENSITY = 1
        const val MAX_INTENSITY = 5
    }
}

/** Bir ilçede depremi hissedenlerin ortalama şiddeti. */
data class DistrictFelt(
    val province: String?,
    val district: String,
    val averageIntensity: Double,
    val count: Int,
)

/** Bir depremin hissedilme özeti; istemcide hesaplanır (`util/FeltSummaryCalculator`). */
data class FeltSummary(
    val total: Int,
    val feltCount: Int,
    val notFeltCount: Int,
    /** Ortalama şiddete göre azalan. */
    val districts: List<DistrictFelt>,
    /** "En çok hissedilen ilçeler" cümlesindeki (en çok 2) ilçe. */
    val mostFelt: List<DistrictFelt>,
    val includesDemo: Boolean,
) {
    /** Hissetmeyenlerin yüzdesi (0–100, yuvarlanmış). */
    val notFeltPercent: Int
        get() = if (total == 0) 0 else Math.round(notFeltCount * 100.0 / total).toInt()
}

/** Kullanıcının bu deprem için yanıt verip veremeyeceği. */
enum class FeltEligibility {
    ELIGIBLE,

    /** Konumum yok: kayıttaki il/ilçe Konumum'dan geldiği için gerekli. */
    NO_HOME,

    /** Deprem 24 saatten eski. */
    TOO_OLD,

    /** Bildirim kuralına uymuyor ve Konumum'a 200 km'den uzak. */
    TOO_FAR,
}
