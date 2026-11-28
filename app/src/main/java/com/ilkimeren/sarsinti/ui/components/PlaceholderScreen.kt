package com.ilkimeren.sarsinti.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/**
 * Henüz hazırlanmamış ekranlar için geçici iskelet.
 * Her ekran kendi oturumunda gerçek içeriğiyle değiştirildiğinde bu çağrı kalkar.
 *
 * @param plannedSession Ekranın hazırlanacağı oturum numarası (ör. "02").
 */
@Composable
fun PlaceholderScreen(
    @StringRes titleRes: Int,
    plannedSession: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = titleRes, onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.placeholder_coming_in_session, plannedSession),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            content()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PlaceholderScreenPreview() {
    SarsintiTheme {
        PlaceholderScreen(titleRes = R.string.screen_statistics, plannedSession = "05", onBack = {})
    }
}
