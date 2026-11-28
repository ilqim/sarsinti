package com.ilkimeren.sarsinti

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.ilkimeren.sarsinti.ui.AppViewModel
import com.ilkimeren.sarsinti.ui.SarsintiApp
import com.ilkimeren.sarsinti.ui.onboarding.OnboardingScreen
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

class MainActivity : ComponentActivity() {

    /** Bildirime dokunularak açılacak deprem; açılınca `null` olur. */
    private val pendingEventId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Ekran döndürülünce aynı bildirim ikinci kez açılmasın.
        if (savedInstanceState == null) pendingEventId.value = intent.eventId()
        setContent {
            SarsintiRoot(
                pendingEventId = pendingEventId.value,
                onEventOpened = { pendingEventId.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.eventId()?.let { pendingEventId.value = it }
    }

    private fun Intent?.eventId(): String? = this?.getStringExtra(EXTRA_EVENT_ID)

    companion object {
        /** Bildirimden açılan depremin AFAD kimliği. */
        const val EXTRA_EVENT_ID = "com.ilkimeren.sarsinti.EVENT_ID"
    }
}

/** Tema ayarını uygular; ilk açılış tamamlanmadıysa tanıtım akışını, sonra uygulamayı gösterir. */
@Composable
private fun SarsintiRoot(
    pendingEventId: String?,
    onEventOpened: () -> Unit,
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
            else -> SarsintiApp(pendingEventId = pendingEventId, onEventOpened = onEventOpened)
        }
    }
}
