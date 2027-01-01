package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        ChatMessageEntity::class,
        ActionLogEntity::class,
        AiProviderConfigEntity::class,
        CustomToolEntity::class,
        SavedReplayEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NovaraDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun actionLogDao(): ActionLogDao
    abstract fun aiProviderDao(): AiProviderDao
    abstract fun customToolDao(): CustomToolDao
    abstract fun savedReplayDao(): SavedReplayDao

    companion object {
        @Volatile
        private var INSTANCE: NovaraDatabase? = null

        fun getInstance(context: Context): NovaraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaraDatabase::class.java,
                    "novara_operator.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
