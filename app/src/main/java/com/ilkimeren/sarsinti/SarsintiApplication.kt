package com.ilkimeren.sarsinti

import android.app.Application
import com.ilkimeren.sarsinti.di.AppContainer
import com.ilkimeren.sarsinti.di.AppInfo
import com.ilkimeren.sarsinti.di.DefaultAppContainer
import com.ilkimeren.sarsinti.ui.map.OsmdroidSetup
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SarsintiApplication : Application() {

    /** Uygulama boyunca yaşayan bağımlılıklar. ViewModel fabrikaları buradan okur. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        OsmdroidSetup.configure(this, AppInfo.USER_AGENT)
        // Bildirimlerin yedek yolu (07): kanal ve ~15 dakikalık kontrol.
        container.earthquakeNotifier.createChannels()
        container.earthquakeCheckScheduler.schedule()
        // Çanta hatırlatmaları (09): kanal ve günlük kontrol.
        container.kitReminderNotifier.createChannel()
        container.kitReminderScheduler.schedule()
        // Firebase (10): açılışta ve görünen ad her değiştiğinde anonim giriş + users/{uid};
        // 12: ad değişince Aile Çemberi'ndeki kayıt da güncellenir.
        container.applicationScope.launch {
            container.settingsRepository.settings
                .map { it.displayName }
                .distinctUntilChanged()
                .collect { name ->
                    container.accountRepository.sync()
                    if (name != null) container.circleRepository.updateDisplayName(name)
                }
        }
    }

    /** FCM token yenilendiğinde ya da Ayarlar'daki "Tekrar dene" ile çağrılır. */
    fun syncAccount() {
        container.applicationScope.launch { container.accountRepository.sync() }
    }
}
