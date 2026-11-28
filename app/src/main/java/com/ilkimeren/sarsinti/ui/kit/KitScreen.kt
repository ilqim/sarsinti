package com.ilkimeren.sarsinti.ui.kit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.kit.KitTemplate
import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.data.model.KitChecklist
import com.ilkimeren.sarsinti.data.model.KitEntry
import com.ilkimeren.sarsinti.data.model.KitItem
import com.ilkimeren.sarsinti.data.model.KitPriority
import com.ilkimeren.sarsinti.data.model.KitSection
import com.ilkimeren.sarsinti.data.repository.RoomKitRepository
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.KitChecklistBuilder

/** Kullanıcı eylemleri. */
data class KitActions(
    val onToggle: (KitItem) -> Unit,
    val onSaveHousehold: (HouseholdInfo) -> Unit,
    val onAddCustomItem: (KitSection, String) -> Unit,
    val onDeleteCustomItem: (Long) -> Unit,
) {
    companion object {
        val None = KitActions({}, {}, { _, _ -> }, {})
    }
}

@Composable
fun KitScreen(
    modifier: Modifier = Modifier,
    viewModel: KitViewModel = viewModel(factory = KitViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    KitContent(
        uiState = uiState,
        actions = KitActions(
            onToggle = viewModel::toggle,
            onSaveHousehold = viewModel::saveHousehold,
            onAddCustomItem = viewModel::addCustomItem,
            onDeleteCustomItem = viewModel::deleteCustomItem,
        ),
        modifier = modifier,
    )
}

@Composable
fun KitContent(
    uiState: KitUiState,
    actions: KitActions,
    modifier: Modifier = Modifier,
) {
    var showHousehold by rememberSaveable { mutableStateOf(false) }
    val household = uiState.household

    Scaffold(
        modifier = modifier,
        topBar = {
            SarsintiTopBar(
                titleRes = R.string.nav_kit,
                actions = {
                    if (household != null) {
                        TextButton(onClick = { showHousehold = true }) {
                            Text(stringResource(R.string.household_title))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        when {
            !uiState.isLoaded -> Box(contentModifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            household == null || uiState.checklist == null -> FirstSetup(actions.onSaveHousehold, contentModifier)
            else -> Checklist(uiState.checklist, actions, contentModifier)
        }
    }

    if (showHousehold && household != null) {
        HouseholdDialog(
            initial = household,
            onSave = {
                actions.onSaveHousehold(it)
                showHousehold = false
            },
            onDismiss = { showHousehold = false },
        )
    }
}

/** Çantam ilk açıldığında: hane bilgileri formu. */
@Composable
private fun FirstSetup(onSave: (HouseholdInfo) -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.kit_setup_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.kit_setup_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HouseholdForm(initial = HouseholdInfo(), saveLabelRes = R.string.household_create_list, onSave = onSave)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Checklist(checklist: KitChecklist, actions: KitActions, modifier: Modifier) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var expandedGroups by rememberSaveable { mutableStateOf(listOf<String>()) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    val section = checklist.sections[selectedTab]

    LazyColumn(modifier = modifier, contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "progress") { ProgressCard(checklist, Modifier.padding(16.dp)) }
        item(key = "sections_note") {
            Text(
                text = stringResource(R.string.kit_sections_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
        }
        item(key = "tabs") {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                checklist.sections.forEachIndexed { index, state ->
                    Tab(
                        selected = index == selectedTab,
                        onClick = { selectedTab = index },
                        text = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    stringResource(state.section.titleRes()),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                )
                                Text(
                                    stringResource(R.string.kit_progress_count, state.progress.done, state.progress.total),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        },
                    )
                }
            }
        }
        section.entries.forEach { entry ->
            when (entry) {
                is KitEntry.Single -> item(key = entry.item.key) {
                    ItemRow(entry.item, actions, indent = 0.dp, groupId = entry.groupId)
                }
                is KitEntry.Group -> {
                    val expanded = entry.id in expandedGroups
                    item(key = "group-${entry.id}") {
                        GroupRow(entry, expanded) {
                            expandedGroups = if (expanded) expandedGroups - entry.id else expandedGroups + entry.id
                        }
                    }
                    if (expanded) {
                        items(entry.items, key = { it.key }) { item -> ItemRow(item, actions, indent = 32.dp) }
                    }
                }
            }
        }
        item(key = "add") {
            OutlinedButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) { Text(stringResource(R.string.kit_add_item)) }
        }
    }

    if (showAddDialog) {
        AddItemDialog(
            sectionTitle = stringResource(section.section.titleRes()),
            onAdd = { name ->
                actions.onAddCustomItem(section.section, name)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }
}

/**
 * Hazırlık durumu: Temel ve Önerilen için iki ayrı çubuk (08, kullanıcı kararı). Temel tamamlanınca
 * "Temel malzemeler tamam" gösterilir; Önerilenler eksik olsa da çanta kullanılabilir sayılır.
 */
@Composable
private fun ProgressCard(checklist: KitChecklist, modifier: Modifier = Modifier) {
    val essential = checklist.essential
    val recommended = checklist.recommended
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProgressRow(
                label = stringResource(R.string.kit_priority_essential),
                done = essential.done,
                total = essential.total,
                fraction = essential.fraction,
                height = 10.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            ProgressRow(
                label = stringResource(R.string.kit_priority_recommended),
                done = recommended.done,
                total = recommended.total,
                fraction = recommended.fraction,
                height = 6.dp,
                color = MaterialTheme.colorScheme.tertiary,
            )
            val status = when {
                essential.isComplete && recommended.isComplete -> stringResource(R.string.kit_status_all_complete)
                essential.isComplete -> stringResource(R.string.kit_status_essential_complete)
                else -> stringResource(R.string.kit_status_essential_missing, essential.total - essential.done)
            }
            Text(
                text = status,
                style = MaterialTheme.typography.titleSmall,
                color = if (essential.isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider()
            Text(
                text = stringResource(R.string.kit_source_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProgressRow(label: String, done: Int, total: Int, fraction: Float, height: Dp, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(72.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .weight(1f)
                .height(height),
            color = color,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Text(
            stringResource(R.string.kit_progress_count, done, total),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(44.dp),
        )
    }
}

@Composable
private fun ItemRow(item: KitItem, actions: KitActions, indent: Dp, groupId: String? = null) {
    val itemName = item.customName ?: stringResource(kitItemNameRes(item.templateId.orEmpty()))
    // Tek maddesi kalan grup: "Engelli birey için: Yedek protez veya cihaz"
    val name = groupId?.let { stringResource(R.string.kit_group_item, stringResource(kitGroupTitleRes(it)), itemName) }
        ?: itemName
    val note = item.templateId?.let { kitItemNoteRes(it) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { actions.onToggle(item) }
            .padding(start = 4.dp + indent, end = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Satırın tamamı dokunulabilir; onay kutusu yalnızca durumu gösterir.
        Checkbox(checked = item.isChecked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            item.quantity?.let {
                Text(
                    kitQuantityText(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            note?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PriorityTag(item.priority, isCustom = item.customId != null)
        if (item.customId != null) {
            IconButton(onClick = { actions.onDeleteCustomItem(item.customId) }) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.kit_delete_item, name),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GroupRow(group: KitEntry.Group, expanded: Boolean, onToggleExpanded: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpanded)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_expand_more),
            contentDescription = null,
            modifier = Modifier.rotate(if (expanded) 180f else 0f),
        )
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(kitGroupTitleRes(group.id)),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.kit_progress_count, group.checkedCount, group.items.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PriorityTag(priority: KitPriority, isCustom: Boolean) {
    val essential = priority == KitPriority.ESSENTIAL
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (essential) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (essential) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = stringResource(
                when {
                    isCustom -> R.string.kit_tag_custom
                    essential -> R.string.kit_priority_essential
                    else -> R.string.kit_priority_recommended
                },
            ),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun AddItemDialog(sectionTitle: String, onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kit_add_item_title, sectionTitle)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(RoomKitRepository.MAX_NAME_LENGTH) },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.kit_add_item_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun KitPreview() {
    val household = HouseholdInfo(personCount = 4, hasBaby = true, hasMedication = true)
    SarsintiTheme {
        KitContent(
            uiState = KitUiState(
                isLoaded = true,
                household = household,
                checklist = KitChecklistBuilder.build(
                    KitTemplate.entries,
                    household,
                    setOf("water", "whistle", "flashlight", "dust_mask", "diapers"),
                    emptyList(),
                ),
            ),
            actions = KitActions.None,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun KitSetupPreview() {
    SarsintiTheme {
        KitContent(uiState = KitUiState(isLoaded = true), actions = KitActions.None)
    }
}
