package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.MessageCategory
import com.example.data.local.entity.ThreadEntity
import kotlinx.coroutines.flow.Flow

data class ThreadSearchHit(
  @Embedded val thread: ThreadEntity,
  val matchedBody: String?,
  val matchedTimestamp: Long?,
  val matchCount: Int,
)

@Dao
interface ThreadDao {
  @Query(
    """
    SELECT t.* FROM threads t
    WHERE t.isArchived = 0
      AND NOT EXISTS (SELECT 1 FROM blocked_numbers b WHERE b.normalizedAddress = t.normalizedAddress)
    ORDER BY t.isPinned DESC, t.lastTimestamp DESC
    """
  )
  fun observeActiveThreads(): Flow<List<ThreadEntity>>

  @Query(
    """
    SELECT t.*,
           (SELECT m.body FROM messages m
            WHERE m.threadId = t.threadId
              AND (:query = '' OR m.body LIKE '%' || :query || '%' OR t.displayName LIKE '%' || :query || '%' OR t.address LIKE '%' || :query || '%')
              AND (:startMillis IS NULL OR m.timestamp >= :startMillis)
              AND (:endMillis IS NULL OR m.timestamp <= :endMillis)
              AND (:messageCategory IS NULL OR m.category = :messageCategory)
            ORDER BY m.timestamp DESC LIMIT 1) AS matchedBody,
           (SELECT m.timestamp FROM messages m
            WHERE m.threadId = t.threadId
              AND (:query = '' OR m.body LIKE '%' || :query || '%' OR t.displayName LIKE '%' || :query || '%' OR t.address LIKE '%' || :query || '%')
              AND (:startMillis IS NULL OR m.timestamp >= :startMillis)
              AND (:endMillis IS NULL OR m.timestamp <= :endMillis)
              AND (:messageCategory IS NULL OR m.category = :messageCategory)
            ORDER BY m.timestamp DESC LIMIT 1) AS matchedTimestamp,
           (SELECT COUNT(*) FROM messages m
            WHERE m.threadId = t.threadId
              AND (:query = '' OR m.body LIKE '%' || :query || '%' OR t.displayName LIKE '%' || :query || '%' OR t.address LIKE '%' || :query || '%')
              AND (:startMillis IS NULL OR m.timestamp >= :startMillis)
              AND (:endMillis IS NULL OR m.timestamp <= :endMillis)
              AND (:messageCategory IS NULL OR m.category = :messageCategory)
           ) AS matchCount
    FROM threads t
    WHERE t.isArchived = 0
      AND NOT EXISTS (SELECT 1 FROM blocked_numbers b WHERE b.normalizedAddress = t.normalizedAddress)
      AND (:onlyUnread = 0 OR t.unreadCount > 0)
      AND (:onlyPinned = 0 OR t.isPinned = 1)
      AND (
        (:query = '' AND :startMillis IS NULL AND :endMillis IS NULL AND :messageCategory IS NULL)
        OR EXISTS (
          SELECT 1 FROM messages m
          WHERE m.threadId = t.threadId
            AND (:query = '' OR m.body LIKE '%' || :query || '%' OR t.displayName LIKE '%' || :query || '%' OR t.address LIKE '%' || :query || '%')
            AND (:startMillis IS NULL OR m.timestamp >= :startMillis)
            AND (:endMillis IS NULL OR m.timestamp <= :endMillis)
            AND (:messageCategory IS NULL OR m.category = :messageCategory)
        )
        OR (:startMillis IS NULL AND :endMillis IS NULL AND :messageCategory IS NULL AND :query != ''
            AND (t.displayName LIKE '%' || :query || '%' OR t.address LIKE '%' || :query || '%'))
      )
    ORDER BY t.isPinned DESC, COALESCE(matchedTimestamp, t.lastTimestamp) DESC
    """
  )
  fun searchActiveThreads(
    query: String,
    startMillis: Long?,
    endMillis: Long?,
    messageCategory: MessageCategory?,
    onlyUnread: Boolean,
    onlyPinned: Boolean,
  ): Flow<List<ThreadSearchHit>>

  @Query(
    """
    SELECT t.* FROM threads t
    WHERE t.isArchived = 1
      AND NOT EXISTS (SELECT 1 FROM blocked_numbers b WHERE b.normalizedAddress = t.normalizedAddress)
    ORDER BY t.lastTimestamp DESC
    """
  )
  fun observeArchivedThreads(): Flow<List<ThreadEntity>>

  @Query("SELECT * FROM threads WHERE threadId = :threadId")
  fun observeThread(threadId: Long): Flow<ThreadEntity?>

  @Query("SELECT * FROM threads WHERE threadId = :threadId")
  suspend fun getThread(threadId: Long): ThreadEntity?

  @Query("SELECT * FROM threads WHERE normalizedAddress = :normalizedAddress LIMIT 1")
  suspend fun getThreadByNormalizedAddress(normalizedAddress: String): ThreadEntity?

  @Query("SELECT * FROM threads")
  suspend fun getAllThreadsOnce(): List<ThreadEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertThreads(threads: List<ThreadEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertThread(thread: ThreadEntity)

  @Query("UPDATE threads SET isPinned = :pinned WHERE threadId = :threadId")
  suspend fun setPinned(threadId: Long, pinned: Boolean)

  @Query("UPDATE threads SET isArchived = :archived WHERE threadId = :threadId")
  suspend fun setArchived(threadId: Long, archived: Boolean)

  @Query("UPDATE threads SET isMuted = :muted WHERE threadId = :threadId")
  suspend fun setMuted(threadId: Long, muted: Boolean)

  @Query("UPDATE threads SET draftText = :draft WHERE threadId = :threadId")
  suspend fun updateDraft(threadId: Long, draft: String)

  @Query("UPDATE threads SET unreadCount = :unreadCount WHERE threadId = :threadId")
  suspend fun updateUnreadCount(threadId: Long, unreadCount: Int)

  @Query("DELETE FROM threads WHERE threadId = :threadId")
  suspend fun deleteThread(threadId: Long)
}
