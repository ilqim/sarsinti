package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.local.KitCustomItemEntity
import com.ilkimeren.sarsinti.data.local.KitDao
import com.ilkimeren.sarsinti.data.model.KitCustomItem
import com.ilkimeren.sarsinti.data.model.KitItemState
import com.ilkimeren.sarsinti.data.model.KitSection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Son kullanma hatırlatması için bir maddenin tarihi ve bildirilen son aşaması. */
data class KitExpiryRecord(
    val templateId: String?,
    val customId: Long?,
    val customName: String?,
    val expiryEpochDay: Long,
    val notifiedStage: Int,
)

/** Çanta işaretleri, son kullanma tarihleri ve kullanıcının eklediği malzemeler (bağlam 3.9). Yalnızca cihazda. */
interface KitRepository {
    val itemStates: Flow<Map<String, KitItemState>>
    val customItems: Flow<List<KitCustomItem>>

    suspend fun setChecked(templateId: String, checked: Boolean)
    suspend fun setExpiry(templateId: String, expiryEpochDay: Long?)
    suspend fun addCustomItem(section: KitSection, name: String)
    suspend fun setCustomChecked(id: Long, checked: Boolean)
    suspend fun setCustomExpiry(id: Long, expiryEpochDay: Long?)
    suspend fun deleteCustomItem(id: Long)

    /** Tarihi girilmiş tüm maddeler (hatırlatma kontrolü, 09). */
    suspend fun expiryRecords(): List<KitExpiryRecord>
    suspend fun setNotifiedStage(record: KitExpiryRecord, stage: Int)
}

class RoomKitRepository(
    private val dao: KitDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : KitRepository {

    override val itemStates: Flow<Map<String, KitItemState>> = dao.observeStates().map { list ->
        list.associate { it.itemId to KitItemState(it.isChecked, it.expiryEpochDay) }
    }

    override val customItems: Flow<List<KitCustomItem>> = dao.observeCustomItems().map { list ->
        list.mapNotNull { entity ->
            val section = KitSection.entries.firstOrNull { it.name == entity.section } ?: return@mapNotNull null
            KitCustomItem(entity.id, section, entity.name, entity.isChecked, entity.expiryEpochDay)
        }
    }

    override suspend fun setChecked(templateId: String, checked: Boolean) = dao.setChecked(templateId, checked)

    override suspend fun setExpiry(templateId: String, expiryEpochDay: Long?) = dao.setExpiry(templateId, expiryEpochDay)

    override suspend fun addCustomItem(section: KitSection, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        dao.insertCustomItem(
            KitCustomItemEntity(section = section.name, name = trimmed.take(MAX_NAME_LENGTH), isChecked = false, createdAt = clock()),
        )
    }

    override suspend fun setCustomChecked(id: Long, checked: Boolean) = dao.setCustomChecked(id, checked)

    override suspend fun setCustomExpiry(id: Long, expiryEpochDay: Long?) = dao.setCustomExpiry(id, expiryEpochDay)

    override suspend fun deleteCustomItem(id: Long) = dao.deleteCustomItem(id)

    override suspend fun expiryRecords(): List<KitExpiryRecord> =
        dao.statesWithExpiry().map {
            KitExpiryRecord(it.itemId, null, null, it.expiryEpochDay!!, it.expiryNotifiedStage)
        } + dao.customItemsWithExpiry().map {
            KitExpiryRecord(null, it.id, it.name, it.expiryEpochDay!!, it.expiryNotifiedStage)
        }

    override suspend fun setNotifiedStage(record: KitExpiryRecord, stage: Int) {
        when {
            record.templateId != null -> dao.setNotifiedStage(record.templateId, stage)
            record.customId != null -> dao.setCustomNotifiedStage(record.customId, stage)
        }
    }

    companion object {
        const val MAX_NAME_LENGTH = 60
    }
}
