package com.ilkimeren.sarsinti.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R

/**
 * Tüm ekranlarda ortak üst çubuk. [onBack] verilirse geri butonu gösterilir;
 * [actions] sağ üstteki düğmeler içindir (ör. Depremler ekranındaki "Filtreler").
 * [iconRes] (17c, kullanıcı isteği): başlığın solunda, alt çubuktakiyle aynı simge (koyu mavi).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SarsintiTopBar(
    @StringRes titleRes: Int,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        // 17: başlıklar kalın (tasarım "D").
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(26.dp),
                    )
                }
                Text(
                    stringResource(titleRes),
                    fontWeight = FontWeight.Bold,
                    style = LocalTextStyle.current.withMaxFontScale(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        modifier = modifier,
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            }
        },
        actions = actions,
    )
}
