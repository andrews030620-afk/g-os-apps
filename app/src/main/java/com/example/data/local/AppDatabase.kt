package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.BlockedNumberDao
import com.example.data.local.dao.MessageDao
import com.example.data.local.dao.QuickReplyDao
import com.example.data.local.dao.ScheduledMessageDao
import com.example.data.local.dao.ThreadDao
import com.example.data.local.entity.BlockedNumberEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.QuickReplyEntity
import com.example.data.local.entity.ScheduledMessageEntity
import com.example.data.local.entity.ThreadEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
  entities = [
    ThreadEntity::class,
    MessageEntity::class,
    ScheduledMessageEntity::class,
    QuickReplyEntity::class,
    BlockedNumberEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun threadDao(): ThreadDao

  abstract fun messageDao(): MessageDao

  abstract fun scheduledMessageDao(): ScheduledMessageDao

  abstract fun quickReplyDao(): QuickReplyDao

  abstract fun blockedNumberDao(): BlockedNumberDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "relay_sms.db",
              )
              .addCallback(
                object : Callback() {
                  override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    CoroutineScope(Dispatchers.IO).launch {
                      getInstance(context)
                        .quickReplyDao()
                        .insertAll(
                          listOf(
                            QuickReplyEntity(
                              title = "On my way",
                              body = "On my way! Be there shortly.",
                              sortOrder = 0,
                            ),
                            QuickReplyEntity(
                              title = "Call you back",
                              body = "Can't talk right now — I'll call you back soon.",
                              sortOrder = 1,
                            ),
                            QuickReplyEntity(
                              title = "Running late",
                              body = "Running about 10 minutes behind schedule.",
                              sortOrder = 2,
                            ),
                            QuickReplyEntity(
                              title = "Got it",
                              body = "Sounds good, thanks for letting me know!",
                              sortOrder = 3,
                            ),
                          )
                        )
                    }
                  }
                }
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
