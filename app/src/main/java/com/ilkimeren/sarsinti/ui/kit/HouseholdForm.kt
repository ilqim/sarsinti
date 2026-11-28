package com.ilkimeren.sarsinti.ui.kit

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/**
 * Hane bilgileri formu (08): kişi sayısı ve özel durumlar. Çantam'ın ilk açılışında, Çantam'daki
 * "Hane bilgileri" penceresinde ve Ayarlar → Hane bilgilerim ekranında aynısı kullanılır.
 */
@Composable
fun HouseholdForm(
    initial: HouseholdInfo,
    @StringRes saveLabelRes: Int,
    onSave: (HouseholdInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    var persons by rememberSaveable { mutableIntStateOf(initial.personCount) }
    var baby by rememberSaveable { mutableStateOf(initial.hasBaby) }
    var elderly by rememberSaveable { mutableStateOf(initial.hasElderly) }
    var disabled by rememberSaveable { mutableStateOf(initial.hasDisabled) }
    var medication by rememberSaveable { mutableStateOf(initial.hasMedication) }
    var pet by rememberSaveable { mutableStateOf(initial.hasPet) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.household_person_count),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(
                onClick = { persons-- },
                enabled = persons > HouseholdInfo.MIN_PERSONS,
            ) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Text(
                text = persons.toString(),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 40.dp),
            )
            FilledTonalIconButton(
                onClick = { persons++ },
                enabled = persons < HouseholdInfo.MAX_PERSONS,
            ) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
        Text(stringResource(R.string.household_conditions_title), style = MaterialTheme.typography.titleSmall)
        ConditionRow(R.string.household_baby, baby) { baby = it }
        ConditionRow(R.string.household_elderly, elderly) { elderly = it }
        ConditionRow(R.string.household_disabled, disabled) { disabled = it }
        ConditionRow(R.string.household_medication, medication) { medication = it }
        ConditionRow(R.string.household_pet, pet) { pet = it }
        Text(
            text = stringResource(R.string.household_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                onSave(
                    HouseholdInfo(
                        personCount = persons,
                        hasBaby = baby,
                        hasElderly = elderly,
                        hasDisabled = disabled,
                        hasMedication = medication,
                        hasPet = pet,
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(saveLabelRes)) }
    }
}

@Composable
private fun ConditionRow(@StringRes labelRes: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(labelRes), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        // Satırın tamamı dokunulabilir; anahtar yalnızca durumu gösterir.
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Çantam'daki "Hane bilgileri" penceresi. */
@Composable
fun HouseholdDialog(
    initial: HouseholdInfo,
    onSave: (HouseholdInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, tonalElevation = 6.dp) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Text(
                    text = stringResource(R.string.household_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                HouseholdForm(initial = initial, saveLabelRes = R.string.action_save, onSave = onSave)
                TextButton(onClick = onDismiss, modifier = Modifier.padding(top = 4.dp)) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}

/** "4 kişi · bebek, evcil hayvan" gibi kısa özet (Ayarlar). */
@Composable
fun householdSummary(household: HouseholdInfo): String {
    val conditions = buildList {
        if (household.hasBaby) add(stringResource(R.string.household_short_baby))
        if (household.hasElderly) add(stringResource(R.string.household_short_elderly))
        if (household.hasDisabled) add(stringResource(R.string.household_short_disabled))
        if (household.hasMedication) add(stringResource(R.string.household_short_medication))
        if (household.hasPet) add(stringResource(R.string.household_short_pet))
    }
    val persons = stringResource(R.string.household_summary_persons, household.personCount)
    return if (conditions.isEmpty()) persons else stringResource(R.string.household_summary, persons, conditions.joinToString(", "))
}

@Preview(showBackground = true)
@Composable
private fun HouseholdFormPreview() {
    SarsintiTheme {
        HouseholdForm(
            initial = HouseholdInfo(personCount = 3, hasBaby = true),
            saveLabelRes = R.string.household_create_list,
            onSave = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
