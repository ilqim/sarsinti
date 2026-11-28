package com.ilkimeren.sarsinti.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Bildirimi gönderilmiş depremler (bağlam 3.6). Aynı deprem için ikinci bildirim gitmez; WorkManager
 * (07) ve FCM (13) yolları aynı tabloyu kullanır.
 */
@Entity(tableName = "notified_events")
data class NotifiedEventEntity(
    @PrimaryKey val eventId: String,
    /** Bildirim zamanı, epoch milisaniye. */
    val notifiedAt: Long,
)

@Dao
interface NotifiedEventDao {

    @Query("SELECT eventId FROM notified_events WHERE eventId IN (:eventIds)")
    suspend fun findNotified(eventIds: List<String>): List<String>

    /** Aynı kayıt varsa dokunulmaz (ilk bildirim zamanı korunur). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: NotifiedEventEntity)

    @Query("DELETE FROM notified_events WHERE notifiedAt < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)

    @Query("DELETE FROM notified_events WHERE eventId LIKE 'test-%'")
    suspend fun deleteTestEvents()
}
