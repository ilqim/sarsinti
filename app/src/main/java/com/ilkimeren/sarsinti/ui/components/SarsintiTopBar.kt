package com.ilkimeren.sarsinti.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.ilkimeren.sarsinti.R

/**
 * Tüm ekranlarda ortak üst çubuk. [onBack] verilirse geri butonu gösterilir;
 * [actions] sağ üstteki düğmeler içindir (ör. Depremler ekranındaki "Filtreler").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SarsintiTopBar(
    @StringRes titleRes: Int,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(stringResource(titleRes)) },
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
