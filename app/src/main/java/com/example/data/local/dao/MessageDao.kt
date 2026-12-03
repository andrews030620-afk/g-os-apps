package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.MessageStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
  @Query("SELECT * FROM messages WHERE threadId = :threadId ORDER BY timestamp ASC, id ASC")
  fun observeMessagesForThread(threadId: Long): Flow<List<MessageEntity>>

  @Query("SELECT * FROM messages WHERE isStarred = 1 ORDER BY timestamp DESC")
  fun observeStarredMessages(): Flow<List<MessageEntity>>

  @Query("SELECT * FROM messages WHERE id = :id")
  suspend fun getMessageById(id: Long): MessageEntity?

  @Query("SELECT * FROM messages WHERE systemSmsId = :systemSmsId LIMIT 1")
  suspend fun getBySystemId(systemSmsId: Long): MessageEntity?

  @Query("SELECT systemSmsId FROM messages WHERE systemSmsId IS NOT NULL")
  suspend fun getAllSystemIds(): List<Long>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMessage(message: MessageEntity): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertSyncedMessages(messages: List<MessageEntity>)

  @Query("UPDATE messages SET status = :status, systemSmsId = COALESCE(:systemSmsId, systemSmsId) WHERE id = :id")
  suspend fun updateStatus(id: Long, status: MessageStatus, systemSmsId: Long? = null)

  @Query("UPDATE messages SET isStarred = :starred WHERE id = :id")
  suspend fun setStarred(id: Long, starred: Boolean)

  @Query("UPDATE messages SET isRead = 1 WHERE threadId = :threadId AND isRead = 0")
  suspend fun markThreadRead(threadId: Long)

  @Query("UPDATE messages SET isRead = 0 WHERE id = (SELECT id FROM messages WHERE threadId = :threadId ORDER BY timestamp DESC LIMIT 1)")
  suspend fun markLatestUnread(threadId: Long)

  @Query("DELETE FROM messages WHERE id = :id")
  suspend fun deleteMessage(id: Long)

  @Query("DELETE FROM messages WHERE threadId = :threadId")
  suspend fun deleteMessagesForThread(threadId: Long)
}
