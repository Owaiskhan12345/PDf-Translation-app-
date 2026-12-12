package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedTranslationEntity::class,
        LocalBookEntity::class,
        PendingVocabEntity::class,
        DailyWordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun translationCacheDao(): TranslationCacheDao
    abstract fun localBookDao(): LocalBookDao
    abstract fun pendingVocabDao(): PendingVocabDao
    abstract fun dailyWordDao(): DailyWordDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "smart_english_reader.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
