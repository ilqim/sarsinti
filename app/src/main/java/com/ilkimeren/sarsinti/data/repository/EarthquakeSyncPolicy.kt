package com.ilkimeren.sarsinti.data.repository

/**
 * AFAD'dan ne kadar veri çekileceği ve ne kadar saklanacağı. Saf Kotlin, birim testli.
 */
object EarthquakeSyncPolicy {

    /**
     * Önbellekte tutulan süre: son 30 gün (Oturum 03 kararı). Listedeki tüm tarih seçenekleri
     * (24 saat / 7 gün / 30 gün) ve istatistikler (05) bu veriden internetsiz çalışır.
     */
    const val RETENTION_DAYS: Int = 30
    const val RETENTION_MILLIS: Long = RETENTION_DAYS * 24L * 60 * 60 * 1000

    /**
     * Taban büyüklük (Oturum 03 kararı). AFAD'dan `minmag=2` ile istenir; M2 altı genellikle
     * hissedilmediği için ne listede ne istatistiklerde yer alır.
     */
    const val MIN_MAGNITUDE: Double = 2.0

    /**
     * Önbelleğin hangi kurallarla doldurulduğu. [RETENTION_DAYS] veya [MIN_MAGNITUDE] değişince
     * bir artırılır; kayıtlı sürüm farklıysa bir sonraki yenilemede saklama süresinin tamamı
     * yeniden indirilir.
     *
     * - 1: Oturum 02 (7 gün, M1+). Bu sürüm DataStore'a hiç yazılmadı; kayıt yoksa 1 sayılır.
     * - 2: Oturum 03 (30 gün, M2+).
     *
     * Room şemasından bağımsızdır: şema değişmediği için veritabanı sürümü artırılmaz.
     */
    const val CACHE_VERSION: Int = 2

    /**
     * Önceki yenilemeden bu yana geçen süreye ek olarak geriye doğru bu kadar daha istenir.
     * AFAD'ın son saatlerde yaptığı büyüklük/konum düzeltmeleri böylece önbelleğe de yansır.
     */
    const val REFRESH_OVERLAP_MILLIS: Long = 6L * 60 * 60 * 1000

    /** Cihaz saati biraz geride olsa da en yeni depremler kaçmasın diye `end` biraz ileri alınır. */
    const val END_MARGIN_MILLIS: Long = 60L * 60 * 1000

    /**
     * AFAD'a gidecek isteğin başlangıç zamanı.
     *
     * İlk açılışta, uzun aradan sonra veya önbellek eski kurallarla doldurulmuşsa
     * ([cacheVersion] ≠ [CACHE_VERSION]) son 30 günün tamamı istenir. Sonraki yenilemelerde
     * yalnızca önceki yenilemeden [REFRESH_OVERLAP_MILLIS] öncesinden itibaren istenir; böylece her
     * yenilemede tüm aralık yerine birkaç KB indirilir (bağlam 2.1, "Nezaket").
     */
    fun windowStart(nowMillis: Long, lastRefreshMillis: Long?, cacheVersion: Int?): Long {
        val fullWindowStart = nowMillis - RETENTION_MILLIS
        if (cacheVersion != CACHE_VERSION) return fullWindowStart
        if (lastRefreshMillis == null || lastRefreshMillis > nowMillis) return fullWindowStart
        return maxOf(fullWindowStart, lastRefreshMillis - REFRESH_OVERLAP_MILLIS)
    }
}
