package com.ilkimeren.sarsinti.notification

import com.ilkimeren.sarsinti.data.local.NotifiedEventDao
import com.ilkimeren.sarsinti.data.local.NotifiedEventEntity
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.util.NotificationRuleEvaluator
import kotlinx.coroutines.flow.first

/**
 * Yeni depremleri kurala göre bildirir (bağlam 3.6). WorkManager (07, yaklaşık 15 dakikada bir)
 * çağırır; 13'te FCM mesajı geldiğinde de aynısı kullanılacak. Karar [NotificationRuleEvaluator]'da.
 */
class EarthquakeAlertChecker(
    private val earthquakeRepository: EarthquakeRepository,
    private val settingsRepository: SettingsRepository,
    private val notifiedEventDao: NotifiedEventDao,
    private val notifier: AlertNotifier,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /**
     * @param refresh Önce AFAD'dan yenile (ağ hatasında `IOException` fırlatır). Geliştirici
     *   araçlarındaki sahte deprem denemesinde `false`.
     * @return Bildirim gönderilen deprem sayısı.
     */
    suspend fun check(refresh: Boolean = true): Int {
        if (refresh) earthquakeRepository.refresh()
        val now = clock()
        val settings = settingsRepository.settings.first()
        val recent = earthquakeRepository.recentEarthquakes(now - NotificationRuleEvaluator.MAX_AGE_MILLIS)
        val alreadyNotified = if (recent.isEmpty()) {
            emptySet()
        } else {
            notifiedEventDao.findNotified(recent.map { it.eventId }).toSet()
        }
        val alerts = NotificationRuleEvaluator.select(recent, settings, alreadyNotified, now)

        // Büyük bir depremin ardından çok sayıda artçı gelebilir: en yeni birkaçı bildirilir,
        // hepsi "bildirildi" sayılır (bir sonraki kontrolde yığılma olmasın).
        var shown = 0
        alerts.take(MAX_NOTIFICATIONS_PER_CHECK).forEach { if (notifier.show(it)) shown++ }
        alerts.forEach { notifiedEventDao.insert(NotifiedEventEntity(it.earthquake.eventId, now)) }
        notifiedEventDao.deleteOlderThan(now - EarthquakeSyncPolicy.RETENTION_MILLIS)
        return shown
    }

    /** Geliştirici araçları: sahte depremleri ve bildirim kayıtlarını siler. */
    suspend fun deleteTestData() {
        earthquakeRepository.deleteTestEarthquakes()
        notifiedEventDao.deleteTestEvents()
    }

    private companion object {
        const val MAX_NOTIFICATIONS_PER_CHECK = 5
    }
}
