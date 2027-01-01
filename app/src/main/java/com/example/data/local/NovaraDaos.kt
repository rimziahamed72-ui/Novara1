package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conversation: ConversationEntity): Long

    @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE conversations SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touch(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET content = :content WHERE id = :id")
    suspend fun updateMessageContent(id: Long, content: String)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteMessage(id: Long)
}

@Dao
interface ActionLogDao {
    @Query("SELECT * FROM action_logs ORDER BY timestamp DESC LIMIT 250")
    fun observeRecent(): Flow<List<ActionLogEntity>>

    @Query("SELECT * FROM action_logs WHERE isSimulated = :simulated ORDER BY timestamp DESC LIMIT 150")
    fun observeByMode(simulated: Boolean): Flow<List<ActionLogEntity>>

    @Query("SELECT * FROM action_logs WHERE status = 'FAILED' ORDER BY timestamp DESC LIMIT 100")
    fun observeErrors(): Flow<List<ActionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActionLogEntity): Long

    @Query("DELETE FROM action_logs")
    suspend fun clearAll()

    @Query("DELETE FROM action_logs WHERE isSimulated = :simulated")
    suspend fun clearByMode(simulated: Boolean)
}

@Dao
interface AiProviderDao {
    @Query("SELECT * FROM ai_providers ORDER BY isPrimary DESC, isBackup DESC, id ASC")
    fun observeAll(): Flow<List<AiProviderConfigEntity>>

    @Query("SELECT * FROM ai_providers ORDER BY isPrimary DESC, isBackup DESC, id ASC")
    suspend fun getAllOnce(): List<AiProviderConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(provider: AiProviderConfigEntity): Long

    @Update
    suspend fun update(provider: AiProviderConfigEntity)

    @Delete
    suspend fun delete(provider: AiProviderConfigEntity)

    @Query("UPDATE ai_providers SET isPrimary = 0")
    suspend fun clearPrimary()

    @Query("UPDATE ai_providers SET isPrimary = 1 WHERE id = :id")
    suspend fun setPrimary(id: Long)

    @Query("UPDATE ai_providers SET isBackup = 0")
    suspend fun clearBackup()

    @Query("UPDATE ai_providers SET isBackup = 1 WHERE id = :id")
    suspend fun setBackup(id: Long)

    @Query("UPDATE ai_providers SET lastTestStatus = :status, lastLatencyMs = :latency WHERE id = :id")
    suspend fun updateTestStatus(id: Long, status: String, latency: Long?)
}

@Dao
interface CustomToolDao {
    @Query("SELECT * FROM custom_tools ORDER BY id DESC")
    fun observeAll(): Flow<List<CustomToolEntity>>

    @Query("SELECT * FROM custom_tools WHERE isEnabled = 1 ORDER BY id DESC")
    suspend fun getEnabledOnce(): List<CustomToolEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tool: CustomToolEntity): Long

    @Update
    suspend fun update(tool: CustomToolEntity)

    @Delete
    suspend fun delete(tool: CustomToolEntity)

    @Query("UPDATE custom_tools SET lastTestStatus = :status WHERE id = :id")
    suspend fun updateTestStatus(id: Long, status: String)
}

@Dao
interface SavedReplayDao {
    @Query("SELECT * FROM saved_replays ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedReplayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(replay: SavedReplayEntity): Long

    @Query("DELETE FROM saved_replays WHERE id = :id")
    suspend fun deleteById(id: Long)
}
