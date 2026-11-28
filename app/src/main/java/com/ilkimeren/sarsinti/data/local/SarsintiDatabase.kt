package com.ilkimeren.sarsinti.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Uygulamanın Room veritabanı. Yeni tablolar ilgili oturumlarda eklenir (toplanma alanları
 * 15); her eklemede [version] artar ve geçiş eklenir.
 *
 * Sürümler: 1 = `earthquakes` (02) · 2 = + `notified_events` (07) · 3 = + `kit_item_states`,
 * `kit_custom_items` (08) · 4 = çanta tablolarına son kullanma tarihi ve hatırlatma aşaması (09).
 * Geçişler otomatik (yalnızca yeni tablo ya da varsayılan değerli sütun eklendi).
 */
@Database(
    entities = [
        EarthquakeEntity::class,
        NotifiedEventEntity::class,
        KitItemStateEntity::class,
        KitCustomItemEntity::class,
    ],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
    ],
)
abstract class SarsintiDatabase : RoomDatabase() {

    abstract fun earthquakeDao(): EarthquakeDao

    abstract fun notifiedEventDao(): NotifiedEventDao

    abstract fun kitDao(): KitDao

    companion object {
        private const val DATABASE_NAME = "sarsinti.db"

        fun create(context: Context): SarsintiDatabase =
            Room.databaseBuilder(context, SarsintiDatabase::class.java, DATABASE_NAME).build()
    }
}
