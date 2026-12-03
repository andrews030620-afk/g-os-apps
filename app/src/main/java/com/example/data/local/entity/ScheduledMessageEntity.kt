package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "scheduled_messages",
  indices = [Index(value = ["status", "scheduledAtMillis"]), Index(value = ["threadId"])],
)
data class ScheduledMessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val threadId: Long,
  val address: String,
  val displayName: String,
  val body: String,
  val scheduledAtMillis: Long,
  val status: ScheduledStatus = ScheduledStatus.PENDING,
  val errorMessage: String? = null,
  val createdAtMillis: Long = System.currentTimeMillis(),
)
