package com.ilkimeren.sarsinti.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.util.DisplayName

/** Görünen adı değiştirme penceresi (10). Denetim ViewModel'de; [error] son denemenin sonucu. */
@Composable
fun DisplayNameDialog(
    initialName: String,
    error: DisplayName.Error?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.display_name_dialog_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.display_name_label)) },
                    singleLine = true,
                    isError = error != null,
                    supportingText = {
                        Text(
                            when (error) {
                                DisplayName.Error.TOO_SHORT ->
                                    stringResource(R.string.display_name_error_short, DisplayName.MIN_LENGTH)
                                DisplayName.Error.TOO_LONG ->
                                    stringResource(R.string.display_name_error_long, DisplayName.MAX_LENGTH)
                                null -> stringResource(R.string.display_name_hint, DisplayName.MAX_LENGTH)
                            },
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.display_name_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
