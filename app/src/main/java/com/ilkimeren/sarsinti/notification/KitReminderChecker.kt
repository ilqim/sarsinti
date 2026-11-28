package com.ilkimeren.sarsinti.notification

import com.ilkimeren.sarsinti.data.kit.KitTemplate
import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.data.repository.KitExpiryRecord
import com.ilkimeren.sarsinti.data.repository.KitRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.util.KitReminders
import com.ilkimeren.sarsinti.util.TurkeyTime
import kotlinx.coroutines.flow.first

/**
 * Günlük çanta kontrolü (09): son kullanma tarihi yaklaşan/geçen malzemeler (30 gün, 7 gün, geçti;
 * her aşama bir kez, tek bir özet bildirim) ve 6 ayda bir genel kontrol hatırlatması.
 */
class KitReminderChecker(
    private val kitRepository: KitRepository,
    private val settingsRepository: SettingsRepository,
    private val notifier: KitReminderNotifier,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    suspend fun check() {
        val settings = settingsRepository.settings.first()
        val household = settings.household ?: return
        val now = clock()
        val today = TurkeyTime.todayEpochDay(now)

        val due = kitRepository.expiryRecords()
            .filter { it.isActive(household) }
            .mapNotNull { record ->
                KitReminders.dueStage(record.expiryEpochDay, today, record.notifiedStage)?.let { record to it }
            }
        // Bildirim gösterilemezse (izin yok) aşama kaydedilmez; izin verilince ertesi gün yeniden denenir.
        if (due.isNotEmpty() &&
            notifier.showExpiry(due.map { (record, stage) -> ExpiryAlert(record.templateId, record.customName, stage) })
        ) {
            due.forEach { (record, stage) -> kitRepository.setNotifiedStage(record, stage) }
        }

        if (KitReminders.isCheckReminderDue(settings.kitCheckedAtMillis, settings.kitCheckReminderSentAtMillis, now) &&
            notifier.showCheckReminder()
        ) {
            settingsRepository.setKitCheckReminderSent(now)
        }
    }

    /** Hanede olmayan duruma ait (ör. bebek kapatıldı) ya da artık tarih izlenmeyen maddeler bildirilmez. */
    private fun KitExpiryRecord.isActive(household: HouseholdInfo): Boolean {
        val templateId = templateId ?: return true
        val item = KitTemplate.allItems.firstOrNull { it.id == templateId } ?: return false
        if (!item.tracksExpiry) return false
        val condition = item.condition ?: KitTemplate.groupConditionOf(templateId)
        return condition == null || household.has(condition)
    }
}
