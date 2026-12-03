package com.example

import android.app.Application
import com.example.data.SmsRepository
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.platform.ScheduledSmsManager
import com.example.platform.SmsPlatformBridge

class AppContainer(application: Application) {
  val database: AppDatabase = AppDatabase.getInstance(application)
  val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(application)
  val platformBridge: SmsPlatformBridge = SmsPlatformBridge(application)
  val scheduledSmsManager: ScheduledSmsManager = ScheduledSmsManager(application)
  val smsRepository: SmsRepository =
    SmsRepository(
      database = database,
      platformBridge = platformBridge,
      scheduledSmsManager = scheduledSmsManager,
      preferencesRepository = preferencesRepository,
    )
}

class RelayApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    container.platformBridge.createNotificationChannels()
  }
}
