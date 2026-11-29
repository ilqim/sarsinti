package com.ilkimeren.sarsinti

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.NotificationManagerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.data.model.ThemeMode
import com.ilkimeren.sarsinti.notification.EarthquakeNotifier
import com.ilkimeren.sarsinti.ui.AppViewModel
import com.ilkimeren.sarsinti.ui.DeepLink
import com.ilkimeren.sarsinti.ui.SarsintiApp
import com.ilkimeren.sarsinti.ui.onboarding.OnboardingScreen
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

class MainActivity : ComponentActivity() {

    /** Bildirime dokunularak açılacak yer; açılınca `null` olur. */
    private val pendingDeepLink = mutableStateOf<DeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Ekran döndürülünce aynı bildirim ikinci kez açılmasın.
        if (savedInstanceState == null) pendingDeepLink.value = intent.deepLink()
        setContent {
            SarsintiRoot(
                pendingDeepLink = pendingDeepLink.value,
                onDeepLinkOpened = { pendingDeepLink.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.deepLink()?.let { pendingDeepLink.value = it }
    }

    private fun Intent?.deepLink(): DeepLink? {
        if (this == null) return null
        getStringExtra(EXTRA_EVENT_ID)?.let { eventId ->
            val openFelt = getBooleanExtra(EXTRA_OPEN_FELT, false)
            val requestHelp = getBooleanExtra(EXTRA_REQUEST_HELP, false)
            // Bildirim düğmeleri bildirimi kendiliğinden kapatmaz.
            if (openFelt || requestHelp) {
                NotificationManagerCompat.from(this@MainActivity).cancel(EarthquakeNotifier.notificationId(eventId))
            }
            return if (requestHelp) DeepLink.Help(eventId) else DeepLink.Earthquake(eventId, openFelt)
        }
        return if (getBooleanExtra(EXTRA_OPEN_KIT, false)) DeepLink.Kit else null
    }

    companion object {
        /** Bildirimden açılan depremin AFAD kimliği. */
        const val EXTRA_EVENT_ID = "com.ilkimeren.sarsinti.EVENT_ID"

        /** Bildirimdeki [Güvendeyim]: detayda puan paneli açılır (11, 12c). */
        const val EXTRA_OPEN_FELT = "com.ilkimeren.sarsinti.OPEN_FELT"

        /** Bildirimdeki [Yardım lazım] (12c). */
        const val EXTRA_REQUEST_HELP = "com.ilkimeren.sarsinti.REQUEST_HELP"

        /** Çanta hatırlatmasından açılış: Afet Çantam sekmesi (09). */
        const val EXTRA_OPEN_KIT = "com.ilkimeren.sarsinti.OPEN_KIT"
    }
}

/** Tema ayarını uygular; ilk açılış tamamlanmadıysa tanıtım akışını, sonra uygulamayı gösterir. */
@Composable
private fun SarsintiRoot(
    pendingDeepLink: DeepLink?,
    onDeepLinkOpened: () -> Unit,
    viewModel: AppViewModel = viewModel(factory = AppViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val darkTheme = when (uiState.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    SarsintiTheme(darkTheme = darkTheme) {
        when {
            // Ayarlar okunana kadar boş arka plan (tanıtım ekranı bir an görünüp kaybolmasın).
            !uiState.isLoaded -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            !uiState.onboardingCompleted -> OnboardingScreen()
            else -> SarsintiApp(pendingDeepLink = pendingDeepLink, onDeepLinkOpened = onDeepLinkOpened)
        }
    }
}
