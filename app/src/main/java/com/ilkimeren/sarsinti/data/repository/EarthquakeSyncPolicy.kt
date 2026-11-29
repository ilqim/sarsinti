package com.ilkimeren.sarsinti.data.repository

/**
 * AFAD'dan ne kadar veri çekileceği ve ne kadar saklanacağı. Saf Kotlin, birim testli.
 */
object EarthquakeSyncPolicy {

    /**
     * Önbellekte tutulan süre: son 8 gün. Listedeki tarih seçenekleri (24 saat / 7 gün), harita ve
     * istatistikler bu veriden internetsiz çalışır.
     *
     * Oturum 03'te 30 gün olarak kuruldu; 05'te AFAD `apiv2`'nin yalnızca ~son 8 günü verdiği
     * ölçüldü (eski tarihler `[]` dönüyor, katalog servisi giriş istiyor). Kullanıcı kararıyla
     * 30 gün seçeneği kaldırıldı. 7 günlük takvim istatistiği için bir günlük pay bırakıldı.
     */
    const val RETENTION_DAYS: Int = 8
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
     * - 2: Oturum 03 (30 gün, M2+); 05'te saklama 8 güne indi (indirme gerekmediği için sürüm aynı).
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
     * ([cacheVersion] ≠ [CACHE_VERSION]) saklama süresinin tamamı istenir. Sonraki yenilemelerde
     * yalnızca önceki yenilemeden [REFRESH_OVERLAP_MILLIS] öncesinden itibaren istenir; böylece her
     * yenilemede tüm aralık yerine birkaç KB indirilir (bağlam 2.1, "Nezaket").
     */
    fun windowStart(nowMillis: Long, lastRefreshMillis: Long?, cacheVersion: Int?): Long {
        val fullWindowStart = nowMillis - RETENTION_MILLIS
        if (cacheVersion != CACHE_VERSION) return fullWindowStart
        if (lastRefreshMillis == null || lastRefreshMillis > nowMillis) return fullWindowStart
        return maxOf(fullWindowStart, lastRefreshMillis - REFRESH_OVERLAP_MILLIS)
    }

    /**
     * 17 (cihaz denemesi): son veri bundan yeniyse tek bir başarısız yenileme için kırmızı uyarı
     * gösterilmez (veri zaten güncel; ör. 19:59'da güncellenmişken 20:00'deki tek bir zaman aşımı).
     */
    const val ERROR_BANNER_AFTER_MILLIS: Long = 10L * 60 * 1000

    /** Yenileme hatası ekranda uyarı olarak gösterilsin mi? Hiç veri alınmadıysa ya da veri eskiyse evet. */
    fun shouldShowRefreshError(lastRefreshMillis: Long?, nowMillis: Long): Boolean =
        lastRefreshMillis == null || nowMillis - lastRefreshMillis >= ERROR_BANNER_AFTER_MILLIS
}
