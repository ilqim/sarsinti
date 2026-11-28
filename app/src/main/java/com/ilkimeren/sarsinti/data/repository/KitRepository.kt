package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.local.KitCustomItemEntity
import com.ilkimeren.sarsinti.data.local.KitDao
import com.ilkimeren.sarsinti.data.local.KitItemStateEntity
import com.ilkimeren.sarsinti.data.model.KitCustomItem
import com.ilkimeren.sarsinti.data.model.KitSection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Çanta işaretleri ve kullanıcının eklediği malzemeler (bağlam 3.9). Yalnızca cihazda (Room). */
interface KitRepository {
    val checkedIds: Flow<Set<String>>
    val customItems: Flow<List<KitCustomItem>>

    suspend fun setChecked(templateId: String, checked: Boolean)
    suspend fun addCustomItem(section: KitSection, name: String)
    suspend fun setCustomChecked(id: Long, checked: Boolean)
    suspend fun deleteCustomItem(id: Long)
}

class RoomKitRepository(
    private val dao: KitDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : KitRepository {

    override val checkedIds: Flow<Set<String>> = dao.observeCheckedIds().map { it.toSet() }

    override val customItems: Flow<List<KitCustomItem>> = dao.observeCustomItems().map { list ->
        list.mapNotNull { entity ->
            val section = KitSection.entries.firstOrNull { it.name == entity.section } ?: return@mapNotNull null
            KitCustomItem(entity.id, section, entity.name, entity.isChecked)
        }
    }

    override suspend fun setChecked(templateId: String, checked: Boolean) =
        dao.upsertState(KitItemStateEntity(templateId, checked))

    override suspend fun addCustomItem(section: KitSection, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        dao.insertCustomItem(
            KitCustomItemEntity(section = section.name, name = trimmed.take(MAX_NAME_LENGTH), isChecked = false, createdAt = clock()),
        )
    }

    override suspend fun setCustomChecked(id: Long, checked: Boolean) = dao.setCustomChecked(id, checked)

    override suspend fun deleteCustomItem(id: Long) = dao.deleteCustomItem(id)

    companion object {
        const val MAX_NAME_LENGTH = 60
    }
}
