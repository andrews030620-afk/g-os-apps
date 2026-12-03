package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "quick_replies")
data class QuickReplyEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val body: String,
  val sortOrder: Int = 0,
)

@Entity(tableName = "blocked_numbers")
data class BlockedNumberEntity(
  @PrimaryKey val normalizedAddress: String,
  val rawAddress: String,
  val blockedAtMillis: Long = System.currentTimeMillis(),
)
