package com.ilkimeren.sarsinti.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.Province
import com.ilkimeren.sarsinti.util.ProvinceSearch

/**
 * Aramalı il seçimi; [withDistricts] ise ardından ilçe seçimi ("İl merkezi" seçeneğiyle).
 * Konumum (listeden) ve takip edilen iller için kullanılır.
 */
@Composable
fun ProvincePickerDialog(
    provinces: List<Province>,
    withDistricts: Boolean,
    onSelect: (province: Province, district: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedProvinceName by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val selectedProvince = provinces.firstOrNull { it.name == selectedProvinceName }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, tonalElevation = 6.dp) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = if (selectedProvince == null) {
                        stringResource(R.string.picker_province_title)
                    } else {
                        stringResource(R.string.picker_district_title, selectedProvince.name)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            stringResource(
                                if (selectedProvince == null) R.string.filter_province_search else R.string.picker_district_search,
                            ),
                        )
                    },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                )
                val rows: List<String> = remember(provinces, selectedProvince, query) {
                    if (selectedProvince == null) {
                        ProvinceSearch.filter(provinces.map { it.name }, query)
                    } else {
                        ProvinceSearch.filter(selectedProvince.districts, query)
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .padding(top = 8.dp),
                ) {
                    if (selectedProvince != null && query.isBlank()) {
                        item(key = "center") {
                            PickerRow(stringResource(R.string.picker_province_center)) {
                                onSelect(selectedProvince, null)
                            }
                        }
                    }
                    items(rows, key = { it }) { name ->
                        PickerRow(name) {
                            if (selectedProvince == null) {
                                val province = provinces.first { it.name == name }
                                if (withDistricts) {
                                    selectedProvinceName = name
                                    query = ""
                                } else {
                                    onSelect(province, null)
                                }
                            } else {
                                onSelect(selectedProvince, name)
                            }
                        }
                    }
                }
                TextButton(
                    onClick = {
                        if (selectedProvince != null) {
                            selectedProvinceName = null
                            query = ""
                        } else {
                            onDismiss()
                        }
                    },
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text(stringResource(if (selectedProvince != null) R.string.action_back else R.string.action_cancel))
                }
            }
        }
    }
}

@Composable
private fun PickerRow(text: String, onClick: () -> Unit) {
    Column {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp, horizontal = 4.dp),
        )
        HorizontalDivider()
    }
}
