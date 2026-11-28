package com.ilkimeren.sarsinti

import android.app.Application
import com.ilkimeren.sarsinti.di.AppContainer
import com.ilkimeren.sarsinti.di.AppInfo
import com.ilkimeren.sarsinti.di.DefaultAppContainer
import com.ilkimeren.sarsinti.ui.map.OsmdroidSetup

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
    }
}
