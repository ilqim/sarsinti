package com.ilkimeren.sarsinti.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Uygulamanın Room veritabanı. Yeni tablolar ilgili oturumlarda eklenir (çanta 08, toplanma
 * alanları 15); her eklemede [version] artar ve geçiş eklenir.
 *
 * Sürümler: 1 = `earthquakes` (02) · 2 = + `notified_events` (07, otomatik geçiş: yalnızca yeni tablo).
 */
@Database(
    entities = [EarthquakeEntity::class, NotifiedEventEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class SarsintiDatabase : RoomDatabase() {

    abstract fun earthquakeDao(): EarthquakeDao

    abstract fun notifiedEventDao(): NotifiedEventDao

    companion object {
        private const val DATABASE_NAME = "sarsinti.db"

        fun create(context: Context): SarsintiDatabase =
            Room.databaseBuilder(context, SarsintiDatabase::class.java, DATABASE_NAME).build()
    }
}
