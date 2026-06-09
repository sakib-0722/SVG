package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SvgDraft::class], version = 1, exportSchema = false)
abstract class SvgDatabase : RoomDatabase() {
    abstract fun svgDraftDao(): SvgDraftDao

    companion object {
        @Volatile
        private var INSTANCE: SvgDatabase? = null

        fun getDatabase(context: Context): SvgDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SvgDatabase::class.java,
                    "svg_studio_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
