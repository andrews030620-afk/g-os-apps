package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "threads",
  indices = [Index(value = ["normalizedAddress"]), Index(value = ["lastTimestamp"])],
)
data class ThreadEntity(
  @PrimaryKey val threadId: Long,
  val address: String,
  val normalizedAddress: String,
  val displayName: String,
  val snippet: String,
  val lastTimestamp: Long,
  val unreadCount: Int = 0,
  val isPinned: Boolean = false,
  val isArchived: Boolean = false,
  val isMuted: Boolean = false,
  val isContact: Boolean = false,
  val primaryCategory: MessageCategory = MessageCategory.OTHER,
  val draftText: String = "",
)
