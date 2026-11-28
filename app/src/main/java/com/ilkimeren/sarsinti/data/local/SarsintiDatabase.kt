package com.ilkimeren.sarsinti.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Uygulamanın Room veritabanı. Yeni tablolar ilgili oturumlarda eklenir
 * (`notified_events` 07, çanta 08, toplanma alanları 15); her eklemede [version] artar.
 */
@Database(
    entities = [EarthquakeEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class SarsintiDatabase : RoomDatabase() {

    abstract fun earthquakeDao(): EarthquakeDao

    companion object {
        private const val DATABASE_NAME = "sarsinti.db"

        fun create(context: Context): SarsintiDatabase =
            Room.databaseBuilder(context, SarsintiDatabase::class.java, DATABASE_NAME).build()
    }
}
