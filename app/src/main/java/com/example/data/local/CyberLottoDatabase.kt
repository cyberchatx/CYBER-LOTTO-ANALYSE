package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DrawEntity::class,
        SuggestionBatchEntity::class,
        ModelRunEntity::class,
        LearningLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CyberLottoDatabase : RoomDatabase() {
    abstract fun lottoDao(): LottoDao

    companion object {
        @Volatile
        private var INSTANCE: CyberLottoDatabase? = null

        fun getInstance(context: Context): CyberLottoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CyberLottoDatabase::class.java,
                    "cyber_lotto_ai.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
