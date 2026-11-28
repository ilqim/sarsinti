package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.ExpiryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KitRemindersTest {

    private val today = 20_000L
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun `durum - tarih yok, uzak, 30 gün, bugün, dün`() {
        assertEquals(ExpiryStatus.OK, KitReminders.status(null, today))
        assertEquals(ExpiryStatus.OK, KitReminders.status(today + 31, today))
        assertEquals(ExpiryStatus.SOON, KitReminders.status(today + 30, today))
        assertEquals(ExpiryStatus.SOON, KitReminders.status(today, today))
        assertEquals(ExpiryStatus.EXPIRED, KitReminders.status(today - 1, today))
    }

    @Test
    fun `aşamalar sırayla ve birer kez`() {
        val expiry = today + 30
        assertEquals(KitReminders.STAGE_30_DAYS, KitReminders.dueStage(expiry, today, KitReminders.STAGE_NONE))
        assertNull(KitReminders.dueStage(expiry, today, KitReminders.STAGE_30_DAYS))
        assertEquals(KitReminders.STAGE_7_DAYS, KitReminders.dueStage(expiry, today + 23, KitReminders.STAGE_30_DAYS))
        assertEquals(KitReminders.STAGE_EXPIRED, KitReminders.dueStage(expiry, today + 31, KitReminders.STAGE_7_DAYS))
        assertNull(KitReminders.dueStage(expiry, today + 40, KitReminders.STAGE_EXPIRED))
    }

    @Test
    fun `yakın bir tarih girilince yalnızca en acil aşama bildiriliyor`() {
        val expiry = today + 5
        assertEquals(KitReminders.STAGE_7_DAYS, KitReminders.dueStage(expiry, today, KitReminders.STAGE_NONE))
        assertNull(KitReminders.dueStage(expiry, today + 1, KitReminders.STAGE_7_DAYS))
    }

    @Test
    fun `uzak tarih ve tarihsiz madde için bildirim yok`() {
        assertNull(KitReminders.dueStage(today + 100, today, KitReminders.STAGE_NONE))
        assertNull(KitReminders.dueStage(null, today, KitReminders.STAGE_NONE))
    }

    @Test
    fun `genel kontrol 6 ay sonra ve dönem başına bir kez`() {
        val checked = 1_000_000L
        assertFalse(KitReminders.isCheckReminderDue(null, null, checked + 400 * day))
        assertFalse(KitReminders.isCheckReminderDue(checked, null, checked + 100 * day))
        assertTrue(KitReminders.isCheckReminderDue(checked, null, checked + 182 * day))
        assertFalse(KitReminders.isCheckReminderDue(checked, checked + 182 * day, checked + 190 * day))
        // Kullanıcı yeniden "Kontrol ettim" dedi: yeni dönem
        val rechecked = checked + 200 * day
        assertFalse(KitReminders.isCheckReminderDue(rechecked, checked + 182 * day, rechecked + 10 * day))
        assertTrue(KitReminders.isCheckReminderDue(rechecked, checked + 182 * day, rechecked + 183 * day))
    }
}
