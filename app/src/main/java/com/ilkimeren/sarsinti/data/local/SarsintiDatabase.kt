package com.ilkimeren.sarsinti.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Uygulamanın Room veritabanı. Her tablo eklemede [version] artar ve geçiş eklenir.
 *
 * Sürümler: 1 = `earthquakes` (02) · 2 = + `notified_events` (07) · 3 = + `kit_item_states`,
 * `kit_custom_items` (08) · 4 = çanta tablolarına son kullanma tarihi ve hatırlatma aşaması (09) ·
 * 5 = + `assembly_areas`, `assembly_queries` (15).
 * Geçişler otomatik (yalnızca yeni tablo ya da varsayılan değerli sütun eklendi).
 */
@Database(
    entities = [
        EarthquakeEntity::class,
        NotifiedEventEntity::class,
        KitItemStateEntity::class,
        KitCustomItemEntity::class,
        AssemblyAreaEntity::class,
        AssemblyQueryEntity::class,
    ],
    version = 5,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
    ],
)
abstract class SarsintiDatabase : RoomDatabase() {

    abstract fun earthquakeDao(): EarthquakeDao

    abstract fun notifiedEventDao(): NotifiedEventDao

    abstract fun kitDao(): KitDao

    abstract fun assemblyAreaDao(): AssemblyAreaDao

    companion object {
        private const val DATABASE_NAME = "sarsinti.db"

        fun create(context: Context): SarsintiDatabase =
            Room.databaseBuilder(context, SarsintiDatabase::class.java, DATABASE_NAME).build()
    }
}
