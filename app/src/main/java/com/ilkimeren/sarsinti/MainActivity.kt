package com.ilkimeren.sarsinti

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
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

    private val appViewModel: AppViewModel by viewModels { AppViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        // 17g: açılış ekranı ayarlar (tema, ilk açılış) okunana kadar kalır; böylece boş ekran ya da
        // tanıtımın bir an görünüp kaybolması olmaz.
        // 17h: soğuk açılışta sismograf çizgisi en az bir kez tamamen çizilsin diye ekran en az
        // MIN_SPLASH_MILLIS kalır. Bildirimden ya da widget'tan açılışta (ör. "Yardım lazım") beklenmez.
        val splashScreen = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Ekran döndürülünce aynı bildirim ikinci kez açılmasın.
        if (savedInstanceState == null) pendingDeepLink.value = intent.deepLink()
        val holdUntil = if (savedInstanceState == null && pendingDeepLink.value == null) {
            System.currentTimeMillis() + MIN_SPLASH_MILLIS
        } else {
            0L
        }
        splashScreen.setKeepOnScreenCondition {
            !appViewModel.uiState.value.isLoaded || System.currentTimeMillis() < holdUntil
        }
        // Açılış ekranı birden kaybolmasın, solarak çekilsin.
        splashScreen.setOnExitAnimationListener { provider ->
            provider.view.animate()
                .alpha(0f)
                .setDuration(SPLASH_EXIT_MILLIS)
                .withEndAction { provider.remove() }
                .start()
        }
        setContent {
            SarsintiRoot(
                pendingDeepLink = pendingDeepLink.value,
                onDeepLinkOpened = { pendingDeepLink.value = null },
                viewModel = appViewModel,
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
        return when {
            getBooleanExtra(EXTRA_OPEN_KIT, false) -> DeepLink.Kit
            getBooleanExtra(EXTRA_OPEN_CIRCLE, false) -> DeepLink.Circle
            else -> null
        }
    }

    companion object {
        /**
         * Soğuk açılışta açılış ekranının en kısa süresi (17h). Çizgi bir turun (1,6 sn) ilk %55'inde
         * (~880 ms) çizilir; süre işlem başlangıcından değil onCreate'ten sayıldığı için çizgi bu
         * sürede kesinlikle tamamlanır. `[DEĞİŞTİRİLEBİLİR]`
         */
        private const val MIN_SPLASH_MILLIS = 900L

        /** Açılış ekranının solarak kaybolma süresi (17h). */
        private const val SPLASH_EXIT_MILLIS = 250L

        /** Bildirimden açılan depremin AFAD kimliği. */
        const val EXTRA_EVENT_ID = "com.ilkimeren.sarsinti.EVENT_ID"

        /** Bildirimdeki [Güvendeyim]: detayda puan paneli açılır (11, 12c). */
        const val EXTRA_OPEN_FELT = "com.ilkimeren.sarsinti.OPEN_FELT"

        /** Bildirimdeki [Yardım lazım] (12c). */
        const val EXTRA_REQUEST_HELP = "com.ilkimeren.sarsinti.REQUEST_HELP"

        /** Çanta hatırlatmasından açılış: Afet Çantam sekmesi (09). */
        const val EXTRA_OPEN_KIT = "com.ilkimeren.sarsinti.OPEN_KIT"

        /** Acil durum widget'ından açılış: Aile Çemberi sekmesi (17g). */
        const val EXTRA_OPEN_CIRCLE = "com.ilkimeren.sarsinti.OPEN_CIRCLE"
    }
}

/** Tema ayarını uygular; ilk açılış tamamlanmadıysa tanıtım akışını, sonra uygulamayı gösterir. */
@Composable
private fun SarsintiRoot(
    pendingDeepLink: DeepLink?,
    onDeepLinkOpened: () -> Unit,
    viewModel: AppViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val darkTheme = when (uiState.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    SarsintiTheme(darkTheme = darkTheme) {
        when {
            // Ayarlar okunana kadar açılış ekranı üstte kalır (17g); bu yalnızca güvenlik için.
            !uiState.isLoaded -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            !uiState.onboardingCompleted -> OnboardingScreen()
            else -> SarsintiApp(pendingDeepLink = pendingDeepLink, onDeepLinkOpened = onDeepLinkOpened)
        }
    }
}
