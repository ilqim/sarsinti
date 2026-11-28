package com.ilkimeren.sarsinti.data.repository

/**
 * AFAD'dan ne kadar veri çekileceği ve ne kadar saklanacağı. Saf Kotlin, birim testli.
 */
object EarthquakeSyncPolicy {

    /** Listede tutulan süre: son 7 gün (Oturum 02 kararı). İstatistikler (05) için 30 güne çıkacak. */
    const val RETENTION_DAYS: Int = 7
    const val RETENTION_MILLIS: Long = RETENTION_DAYS * 24L * 60 * 60 * 1000

    /** AFAD'dan istenen en küçük büyüklük. M1 altı mikro sarsıntılar listeye alınmaz (Oturum 02 kararı). */
    const val MIN_MAGNITUDE: Double = 1.0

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
     * İlk açılışta (veya uzun süre sonra) son 7 günün tamamı; sonraki yenilemelerde yalnızca
     * önceki yenilemeden [REFRESH_OVERLAP_MILLIS] öncesinden itibaren istenir. Böylece her
     * yenilemede ~250 KB yerine birkaç KB indirilir (bağlam 2.1, "Nezaket").
     */
    fun windowStart(nowMillis: Long, lastRefreshMillis: Long?): Long {
        val fullWindowStart = nowMillis - RETENTION_MILLIS
        if (lastRefreshMillis == null || lastRefreshMillis > nowMillis) return fullWindowStart
        return maxOf(fullWindowStart, lastRefreshMillis - REFRESH_OVERLAP_MILLIS)
    }
}
