package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy.REFRESH_OVERLAP_MILLIS
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy.RETENTION_MILLIS
import org.junit.Assert.assertEquals
import org.junit.Test

class EarthquakeSyncPolicyTest {

    private val now = 1_795_864_980_000L // 28.11.2026 11:23 UTC
    private val hour = 60 * 60 * 1000L

    @Test
    fun `ilk yenilemede son 7 günün tamamı isteniyor`() {
        assertEquals(now - RETENTION_MILLIS, EarthquakeSyncPolicy.windowStart(now, lastRefreshMillis = null))
    }

    @Test
    fun `sonraki yenilemede yalnızca son kısım ve pay isteniyor`() {
        val last = now - 10 * 60 * 1000L // 10 dk önce

        assertEquals(last - REFRESH_OVERLAP_MILLIS, EarthquakeSyncPolicy.windowStart(now, last))
    }

    @Test
    fun `uzun aradan sonra 7 günden geriye gidilmiyor`() {
        val last = now - 30 * 24 * hour

        assertEquals(now - RETENTION_MILLIS, EarthquakeSyncPolicy.windowStart(now, last))
    }

    @Test
    fun `gelecekte görünen son yenileme tam aralıkla düzeltiliyor`() {
        // Cihaz saati geri alınmışsa
        assertEquals(now - RETENTION_MILLIS, EarthquakeSyncPolicy.windowStart(now, now + hour))
    }
}
