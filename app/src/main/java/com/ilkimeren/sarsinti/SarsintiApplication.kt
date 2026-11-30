package com.ilkimeren.sarsinti

import android.app.Application
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.ilkimeren.sarsinti.di.AppContainer
import com.ilkimeren.sarsinti.di.AppInfo
import com.ilkimeren.sarsinti.di.DefaultAppContainer
import com.ilkimeren.sarsinti.ui.map.OsmdroidSetup
import com.ilkimeren.sarsinti.widget.CircleWidget
import com.ilkimeren.sarsinti.widget.SarsintiWidget
import kotlinx.coroutines.CancellationException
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
        // Ana ekran widget'ı (16): son deprem ya da çanta değişince güncellenir. Arka plan kontrolü
        // (07) yeni depremi Room'a yazınca da bu akış tetiklenir (süreç o sırada ayaktadır).
        container.applicationScope.launch {
            container.widgetDataSource.data.collect {
                try {
                    SarsintiWidget().updateAll(this@SarsintiApplication)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Widget güncellenemedi", e)
                }
            }
        }
        // Acil durum widget'ı (17g): yalnızca ana ekranda varsa Aile Çemberi dinlenir (Firestore okuması
        // gereksiz yere yapılmasın); yeni yanıt ya da yardım isteği gelince güncellenir.
        container.applicationScope.launch {
            val placed = try {
                GlanceAppWidgetManager(this@SarsintiApplication).getGlanceIds(CircleWidget::class.java).isNotEmpty()
            } catch (e: Exception) {
                false
            }
            if (!placed) return@launch
            container.circleWidgetDataSource.data.collect {
                try {
                    CircleWidget().updateAll(this@SarsintiApplication)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Acil durum widget'ı güncellenemedi", e)
                }
            }
        }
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

    private companion object {
        const val TAG = "SarsintiApplication"
    }

    /** FCM token yenilendiğinde ya da Ayarlar'daki "Tekrar dene" ile çağrılır. */
    fun syncAccount() {
        container.applicationScope.launch { container.accountRepository.sync() }
    }
}
