package com.ilkimeren.sarsinti.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/** Aydınlatma metni (bağlam 3.8, 10): hangi veri nerede tutulur, kime görünür. Durum tutmaz, ViewModel yok. */
@Composable
fun PrivacyScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.screen_privacy, onBack = onBack) },
    ) { innerPadding ->
        PrivacyContent(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        )
    }
}

private val sections = listOf(
    R.string.privacy_device_title to R.string.privacy_device_text,
    R.string.privacy_account_title to R.string.privacy_account_text,
    R.string.privacy_felt_title to R.string.privacy_felt_text,
    R.string.privacy_circle_title to R.string.privacy_circle_text,
    R.string.privacy_services_title to R.string.privacy_services_text,
    R.string.privacy_delete_title to R.string.privacy_delete_text,
)

@Composable
fun PrivacyContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.privacy_intro), style = MaterialTheme.typography.bodyMedium)
        sections.forEach { (title, text) -> PrivacySection(title, text) }
    }
}

@Composable
private fun PrivacySection(@StringRes titleRes: Int, @StringRes textRes: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(titleRes), style = MaterialTheme.typography.titleSmall)
        Text(
            stringResource(textRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun PrivacyPreview() {
    SarsintiTheme { PrivacyContent() }
}
