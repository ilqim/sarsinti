package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy.CACHE_VERSION
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy.REFRESH_OVERLAP_MILLIS
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy.RETENTION_MILLIS
import org.junit.Assert.assertEquals
import org.junit.Test

class EarthquakeSyncPolicyTest {

    private val now = 1_795_864_980_000L // 28.11.2026 11:23 UTC
    private val hour = 60 * 60 * 1000L
    private val day = 24 * hour

    @Test
    fun `M2 tabanı ve 8 günlük önbellek (AFAD apiv2 sınırı)`() {
        assertEquals(2.0, EarthquakeSyncPolicy.MIN_MAGNITUDE, 0.0)
        assertEquals(8, EarthquakeSyncPolicy.RETENTION_DAYS)
        assertEquals(8 * day, RETENTION_MILLIS)
    }

    @Test
    fun `ilk yenilemede saklama süresinin tamamı isteniyor`() {
        assertEquals(now - 8 * day, EarthquakeSyncPolicy.windowStart(now, lastRefreshMillis = null, cacheVersion = null))
    }

    @Test
    fun `sonraki yenilemede yalnızca son kısım ve pay isteniyor`() {
        val last = now - 10 * 60 * 1000L // 10 dk önce

        assertEquals(last - REFRESH_OVERLAP_MILLIS, EarthquakeSyncPolicy.windowStart(now, last, CACHE_VERSION))
    }

    @Test
    fun `oturum 02 önbelleği - yeni yenilenmiş olsa da tüm süre baştan isteniyor`() {
        // 02 sürümü DataStore'a önbellek sürümü yazmıyordu.
        val last = now - 10 * 60 * 1000L

        assertEquals(now - RETENTION_MILLIS, EarthquakeSyncPolicy.windowStart(now, last, cacheVersion = null))
    }

    @Test
    fun `eski bir önbellek sürümü tam aralık istetiyor`() {
        val last = now - hour

        assertEquals(now - RETENTION_MILLIS, EarthquakeSyncPolicy.windowStart(now, last, CACHE_VERSION - 1))
    }

    @Test
    fun `uzun aradan sonra saklama süresinden geriye gidilmiyor`() {
        val last = now - 45 * day

        assertEquals(now - RETENTION_MILLIS, EarthquakeSyncPolicy.windowStart(now, last, CACHE_VERSION))
    }

    @Test
    fun `gelecekte görünen son yenileme tam aralıkla düzeltiliyor`() {
        // Cihaz saati geri alınmışsa
        assertEquals(now - RETENTION_MILLIS, EarthquakeSyncPolicy.windowStart(now, now + hour, CACHE_VERSION))
    }

    @Test
    fun `veri yeniyse tek hata için uyarı gösterilmiyor, eskiyse ya da hiç yoksa gösteriliyor`() {
        val minute = 60_000L
        assertEquals(false, EarthquakeSyncPolicy.shouldShowRefreshError(now - minute, now))
        assertEquals(false, EarthquakeSyncPolicy.shouldShowRefreshError(now - 9 * minute, now))
        assertEquals(true, EarthquakeSyncPolicy.shouldShowRefreshError(now - 10 * minute, now))
        assertEquals(true, EarthquakeSyncPolicy.shouldShowRefreshError(null, now))
    }
}
