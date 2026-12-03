package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.local.entity.MessageCategory
import com.example.data.local.entity.MessageStatus
import com.example.data.local.entity.ScheduledStatus

class Converters {
  @TypeConverter fun fromCategory(value: MessageCategory): String = value.name

  @TypeConverter
  fun toCategory(value: String): MessageCategory =
    runCatching { MessageCategory.valueOf(value) }.getOrDefault(MessageCategory.OTHER)

  @TypeConverter fun fromStatus(value: MessageStatus): String = value.name

  @TypeConverter
  fun toStatus(value: String): MessageStatus =
    runCatching { MessageStatus.valueOf(value) }.getOrDefault(MessageStatus.RECEIVED)

  @TypeConverter fun fromScheduledStatus(value: ScheduledStatus): String = value.name

  @TypeConverter
  fun toScheduledStatus(value: String): ScheduledStatus =
    runCatching { ScheduledStatus.valueOf(value) }.getOrDefault(ScheduledStatus.PENDING)
}
