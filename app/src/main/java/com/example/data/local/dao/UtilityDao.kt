package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.BlockedNumberEntity
import com.example.data.local.entity.QuickReplyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuickReplyDao {
  @Query("SELECT * FROM quick_replies ORDER BY sortOrder ASC, id ASC")
  fun observeQuickReplies(): Flow<List<QuickReplyEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(replies: List<QuickReplyEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(reply: QuickReplyEntity): Long

  @Update
  suspend fun update(reply: QuickReplyEntity)

  @Query("DELETE FROM quick_replies WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface BlockedNumberDao {
  @Query("SELECT * FROM blocked_numbers ORDER BY blockedAtMillis DESC")
  fun observeBlockedNumbers(): Flow<List<BlockedNumberEntity>>

  @Query("SELECT EXISTS(SELECT 1 FROM blocked_numbers WHERE normalizedAddress = :normalizedAddress)")
  suspend fun isBlocked(normalizedAddress: String): Boolean

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun block(entity: BlockedNumberEntity)

  @Query("DELETE FROM blocked_numbers WHERE normalizedAddress = :normalizedAddress")
  suspend fun unblock(normalizedAddress: String)
}
