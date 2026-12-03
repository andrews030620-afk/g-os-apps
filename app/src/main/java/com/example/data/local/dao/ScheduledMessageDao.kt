package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ScheduledMessageEntity
import com.example.data.local.entity.ScheduledStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduledMessageDao {
  @Query(
    """
    SELECT * FROM scheduled_messages
    WHERE status IN ('PENDING', 'SENDING')
    ORDER BY scheduledAtMillis ASC
    """
  )
  fun observePendingMessages(): Flow<List<ScheduledMessageEntity>>

  @Query(
    """
    SELECT * FROM scheduled_messages
    ORDER BY CASE WHEN status IN ('PENDING', 'SENDING') THEN 0 ELSE 1 END,
             scheduledAtMillis ASC
    """
  )
  fun observeAllScheduledMessages(): Flow<List<ScheduledMessageEntity>>

  @Query("SELECT COUNT(*) FROM scheduled_messages WHERE status = 'PENDING'")
  fun observePendingCount(): Flow<Int>

  @Query(
    """
    SELECT * FROM scheduled_messages
    WHERE threadId = :threadId AND status IN ('PENDING', 'SENDING')
    ORDER BY scheduledAtMillis ASC
    """
  )
  fun observePendingForThread(threadId: Long): Flow<List<ScheduledMessageEntity>>

  @Query("SELECT * FROM scheduled_messages WHERE status = 'PENDING' ORDER BY scheduledAtMillis ASC")
  suspend fun getPendingOnce(): List<ScheduledMessageEntity>

  @Query("SELECT * FROM scheduled_messages WHERE id = :id")
  suspend fun getById(id: Long): ScheduledMessageEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: ScheduledMessageEntity): Long

  @Update
  suspend fun update(entity: ScheduledMessageEntity)

  @Query("UPDATE scheduled_messages SET status = :status, errorMessage = :errorMessage WHERE id = :id")
  suspend fun updateStatus(id: Long, status: ScheduledStatus, errorMessage: String? = null)

  @Query("UPDATE scheduled_messages SET status = 'CANCELLED' WHERE status = 'PENDING'")
  suspend fun cancelAllPending()

  @Query("DELETE FROM scheduled_messages WHERE id = :id")
  suspend fun deleteById(id: Long)
}
