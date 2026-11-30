package com.ilkimeren.sarsinti.ui.kit

import com.ilkimeren.sarsinti.ui.components.fontScaleFactor
import com.ilkimeren.sarsinti.ui.components.SarsintiProgressBar
import com.ilkimeren.sarsinti.ui.components.rememberEntranceValue
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.ExpandChevron
import com.ilkimeren.sarsinti.data.kit.KitTemplate
import com.ilkimeren.sarsinti.data.model.ExpiryStatus
import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.data.model.KitChecklist
import com.ilkimeren.sarsinti.data.model.KitEntry
import com.ilkimeren.sarsinti.data.model.KitItem
import com.ilkimeren.sarsinti.data.model.KitItemState
import com.ilkimeren.sarsinti.data.model.KitPriority
import com.ilkimeren.sarsinti.data.model.KitSection
import com.ilkimeren.sarsinti.data.repository.RoomKitRepository
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.KitChecklistBuilder
import com.ilkimeren.sarsinti.util.TurkeyTime

/** Kullanıcı eylemleri. */
data class KitActions(
    val onToggle: (KitItem) -> Unit,
    val onSaveHousehold: (HouseholdInfo) -> Unit,
    val onAddCustomItem: (KitSection, String) -> Unit,
    val onDeleteCustomItem: (Long) -> Unit,
    val onSetExpiry: (KitItem, Long?) -> Unit,
    val onMarkChecked: () -> Unit,
) {
    companion object {
        val None = KitActions({}, {}, { _, _ -> }, {}, { _, _ -> }, {})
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
            onSetExpiry = viewModel::setExpiry,
            onMarkChecked = viewModel::markChecked,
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
                iconRes = R.drawable.ic_kit,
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
            else -> Checklist(uiState.checklist, uiState.checkedAtMillis, actions, contentModifier)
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
private fun Checklist(checklist: KitChecklist, checkedAtMillis: Long?, actions: KitActions, modifier: Modifier) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var expandedGroups by rememberSaveable { mutableStateOf(listOf<String>()) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    // Tarihi düzenlenen maddenin anahtarı (KitItem.key).
    var datePickerKey by rememberSaveable { mutableStateOf<String?>(null) }
    // "Göster" ile kaydırılacak maddenin anahtarı.
    var scrollToKey by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val section = checklist.sections[selectedTab]
    val warning = remember(checklist) { firstExpiryWarning(checklist) }

    // Sekme ve grup değiştikten sonra (liste yeniden çizilince) maddeye kaydır.
    LaunchedEffect(scrollToKey) {
        val key = scrollToKey ?: return@LaunchedEffect
        val index = rowIndexOf(checklist.sections[selectedTab].entries, expandedGroups, key, headerCount = HEADER_ROWS + 1)
        if (index != null) listState.animateScrollToItem(index)
        scrollToKey = null
    }

    LazyColumn(state = listState, modifier = modifier, contentPadding = PaddingValues(bottom = 24.dp)) {
        if (warning != null) {
            item(key = "expiry_banner") {
                ExpiryBanner(
                    expiredCount = checklist.expiredCount,
                    soonCount = checklist.expiringSoonCount,
                    onShow = {
                        selectedTab = warning.sectionIndex
                        warning.groupId?.let { id -> if (id !in expandedGroups) expandedGroups = expandedGroups + id }
                        scrollToKey = warning.itemKey
                    },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                )
            }
        }
        item(key = "progress") {
            ProgressCard(checklist, checkedAtMillis, actions.onMarkChecked, Modifier.padding(16.dp))
        }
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
                                    stringResource(state.section.tabTitleRes()),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                                val issues = state.entries.sumOf { e ->
                                    e.allItems().count { it.expiryStatus != ExpiryStatus.OK }
                                }
                                val worst = worstStatus(state.entries.flatMap { it.allItems() })
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        stringResource(R.string.kit_progress_count, state.progress.done, state.progress.total),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    if (issues > 0) {
                                        expiryColors(worst)?.let { colors ->
                                            Surface(
                                                shape = MaterialTheme.shapes.small,
                                                color = colors.container,
                                                contentColor = colors.content,
                                                modifier = Modifier.padding(start = 6.dp),
                                            ) {
                                                Text(
                                                    stringResource(R.string.kit_tab_warning, issues),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
        item(key = "section_title") {
            Text(
                text = stringResource(section.section.titleRes()),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            )
        }
        val onPickDate: (KitItem) -> Unit = { datePickerKey = it.key }
        // Bölüm yapısı değişirse HEADER_ROWS da güncellenmeli (kaydırma hesabı).
        section.entries.forEach { entry ->
            when (entry) {
                is KitEntry.Single -> item(key = entry.item.key) {
                    ItemRow(entry.item, actions, onPickDate, indent = 0.dp, groupId = entry.groupId)
                }
                is KitEntry.Group -> {
                    val expanded = entry.id in expandedGroups
                    item(key = "group-${entry.id}") {
                        GroupRow(entry, expanded) {
                            expandedGroups = if (expanded) expandedGroups - entry.id else expandedGroups + entry.id
                        }
                    }
                    if (expanded) {
                        // 17f: grubun malzemeleri açılırken/kapanırken yumuşakça belirir.
                        items(entry.items, key = { it.key }) { item ->
                            Box(Modifier.animateItem()) { ItemRow(item, actions, onPickDate, indent = 32.dp) }
                        }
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

    val pickerItem = datePickerKey?.let { key ->
        checklist.sections.flatMap { s -> s.entries.flatMap { e -> if (e is KitEntry.Group) e.items else listOf((e as KitEntry.Single).item) } }
            .firstOrNull { it.key == key }
    }
    if (pickerItem != null) {
        ExpiryDatePickerDialog(
            initialEpochDay = pickerItem.expiryEpochDay,
            onSelect = { epochDay ->
                actions.onSetExpiry(pickerItem, epochDay)
                datePickerKey = null
            },
            onDismiss = { datePickerKey = null },
        )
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
private fun ProgressCard(
    checklist: KitChecklist,
    checkedAtMillis: Long?,
    onMarkChecked: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = checkedAtMillis?.let { stringResource(R.string.kit_last_checked, TurkeyTime.formatDate(it)) }
                        ?: stringResource(R.string.kit_never_checked),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onMarkChecked) { Text(stringResource(R.string.kit_mark_checked)) }
            }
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
    // 17g: etiket ve sayı sütunları yazı boyutuyla genişler (büyük yazıda "Temel", "5/22" bölünmesin).
    val scale = fontScaleFactor()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false, modifier = Modifier.width(72.dp * scale))
        SarsintiProgressBar(
            fraction = rememberEntranceValue(fraction),
            color = color,
            height = height,
            modifier = Modifier.weight(1f),
        )
        Text(
            stringResource(R.string.kit_progress_count, done, total),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(48.dp * scale),
        )
    }
}

@Composable
private fun ItemRow(
    item: KitItem,
    actions: KitActions,
    onPickDate: (KitItem) -> Unit,
    indent: Dp,
    groupId: String? = null,
) {
    val itemName = item.customName ?: stringResource(kitItemNameRes(item.templateId.orEmpty()))
    // Tek maddesi kalan grup: "Engelli birey için: Yedek protez veya cihaz"
    val name = groupId?.let { stringResource(R.string.kit_group_item, stringResource(kitGroupTitleRes(it)), itemName) }
        ?: itemName
    val note = item.templateId?.let { kitItemNoteRes(it) }
    val tint = expiryColors(item.expiryStatus)?.container?.copy(alpha = ROW_TINT_ALPHA) ?: Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tint)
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
            if (item.tracksExpiry) ExpiryLine(item, onClick = { onPickDate(item) })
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

/** Liste başındaki satır sayısı (uyarı şeridi hariç): hazırlık kartı, not, sekmeler, bölüm başlığı. */
private const val HEADER_ROWS = 4

/** Tarihi geçen / yaklaşan maddelerin satır zemini (09b). */
private const val ROW_TINT_ALPHA = 0.22f

/** "Göster" düğmesinin gideceği ilk madde: önce tarihi geçen, yoksa yaklaşan. */
private data class ExpiryWarningTarget(val sectionIndex: Int, val groupId: String?, val itemKey: String)

private fun firstExpiryWarning(checklist: KitChecklist): ExpiryWarningTarget? {
    for (status in listOf(ExpiryStatus.EXPIRED, ExpiryStatus.SOON)) {
        checklist.sections.forEachIndexed { index, section ->
            section.entries.forEach { entry ->
                val item = entry.allItems().firstOrNull { it.expiryStatus == status }
                if (item != null) {
                    return ExpiryWarningTarget(index, (entry as? KitEntry.Group)?.id, item.key)
                }
            }
        }
    }
    return null
}

/** LazyColumn'da maddenin satır sırası; grup kapalıysa grup satırının sırası. */
private fun rowIndexOf(entries: List<KitEntry>, expandedGroups: List<String>, key: String, headerCount: Int): Int? {
    var index = headerCount
    for (entry in entries) {
        when (entry) {
            is KitEntry.Single -> {
                if (entry.item.key == key) return index
                index++
            }
            is KitEntry.Group -> {
                val groupIndex = index
                index++
                if (entry.id in expandedGroups) {
                    for (child in entry.items) {
                        if (child.key == key) return index
                        index++
                    }
                } else if (entry.items.any { it.key == key }) {
                    return groupIndex
                }
            }
        }
    }
    return null
}

/** Afet Çantam'ın en üstünde, tarihi geçen ya da yaklaşan malzeme varsa görünen şerit (09b). */
@Composable
private fun ExpiryBanner(expiredCount: Int, soonCount: Int, onShow: () -> Unit, modifier: Modifier = Modifier) {
    val colors = expiryColors(if (expiredCount > 0) ExpiryStatus.EXPIRED else ExpiryStatus.SOON) ?: return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.container,
        contentColor = colors.content,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (expiredCount > 0) {
                    Text(
                        stringResource(R.string.kit_banner_expired, expiredCount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (soonCount > 0) {
                    Text(
                        stringResource(R.string.kit_banner_soon, soonCount),
                        style = if (expiredCount > 0) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
                        fontWeight = if (expiredCount > 0) FontWeight.Normal else FontWeight.Bold,
                    )
                }
            }
            TextButton(
                onClick = onShow,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.content),
            ) { Text(stringResource(R.string.kit_banner_show), fontWeight = FontWeight.Bold) }
        }
    }
}

/** Son kullanma tarihi satırı: tarih ve durum, ya da "Son kullanma tarihi ekle" (09). */
@Composable
private fun ExpiryLine(item: KitItem, onClick: () -> Unit) {
    val expiry = item.expiryEpochDay
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (expiry == null) {
            Text(
                stringResource(R.string.kit_expiry_add),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            Text(
                stringResource(R.string.kit_expiry_value, TurkeyTime.formatEpochDay(expiry)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (item.expiryStatus) {
                ExpiryStatus.EXPIRED, ExpiryStatus.SOON -> {
                    val colors = expiryColors(item.expiryStatus)!!
                    StatusChip(
                        stringResource(
                            if (item.expiryStatus == ExpiryStatus.EXPIRED) R.string.kit_expiry_expired else R.string.kit_expiry_soon,
                        ),
                        colors.container,
                        colors.content,
                    )
                }
                ExpiryStatus.OK -> Unit
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, container: Color, content: Color) {
    Surface(shape = MaterialTheme.shapes.small, color = container, contentColor = content) {
        Text(text, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

/**
 * Son kullanma tarihi seçimi. DatePicker seçilen günü UTC gece yarısının milisaniyesi olarak verir;
 * gün sayısına bölmek doğrudan `LocalDate.toEpochDay` değerini verir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpiryDatePickerDialog(initialEpochDay: Long?, onSelect: (Long?) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialEpochDay?.let { it * DAY_MILLIS })
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onSelect(state.selectedDateMillis?.let { it / DAY_MILLIS }) },
                enabled = state.selectedDateMillis != null,
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                if (initialEpochDay != null) {
                    TextButton(onClick = { onSelect(null) }) { Text(stringResource(R.string.kit_expiry_remove)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    ) {
        DatePicker(state = state, title = {
            Text(
                stringResource(R.string.kit_expiry_title),
                modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
            )
        })
    }
}

private const val DAY_MILLIS = 24L * 60 * 60 * 1000

@Composable
private fun GroupRow(group: KitEntry.Group, expanded: Boolean, onToggleExpanded: () -> Unit) {
    val tint = expiryColors(worstStatus(group.items))?.container?.copy(alpha = ROW_TINT_ALPHA) ?: Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tint)
            .clickable(onClick = onToggleExpanded)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExpandChevron(expanded)
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(kitGroupTitleRes(group.id)),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.kit_progress_count, group.readyCount, group.items.size),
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
        // 17: Temel açık mavi, Önerilen gri (tasarım "D").
        color = if (essential) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (essential) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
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
                    mapOf(
                        "water" to KitItemState(isChecked = true, expiryEpochDay = 20_000L),
                        "food" to KitItemState(isChecked = true, expiryEpochDay = 20_400L),
                        "whistle" to KitItemState(isChecked = true),
                        "diapers" to KitItemState(isChecked = true),
                    ),
                    emptyList(),
                    todayEpochDay = 20_010L,
                ),
                checkedAtMillis = 1_795_864_980_000L,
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
