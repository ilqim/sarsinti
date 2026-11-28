package com.ilkimeren.sarsinti

import android.app.Application
import com.ilkimeren.sarsinti.di.AppContainer
import com.ilkimeren.sarsinti.di.DefaultAppContainer

class SarsintiApplication : Application() {

    /** Uygulama boyunca yaşayan bağımlılıklar. ViewModel fabrikaları buradan okur. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
