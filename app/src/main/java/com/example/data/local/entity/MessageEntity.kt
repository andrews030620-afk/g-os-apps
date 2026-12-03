package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "messages",
  indices = [
    Index(value = ["threadId", "timestamp"]),
    Index(value = ["systemSmsId"], unique = true),
    Index(value = ["timestamp"]),
    Index(value = ["category"]),
  ],
)
data class MessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val systemSmsId: Long? = null,
  val threadId: Long,
  val address: String,
  val body: String,
  val timestamp: Long,
  val isIncoming: Boolean,
  val status: MessageStatus,
  val isRead: Boolean = true,
  val isStarred: Boolean = false,
  val category: MessageCategory = MessageCategory.OTHER,
  val extractedOtp: String? = null,
)
