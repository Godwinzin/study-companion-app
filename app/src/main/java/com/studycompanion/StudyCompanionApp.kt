package com.studycompanion

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.studycompanion.data.preferences.UserPreferences
import com.studycompanion.data.repository.ReminderRepository
import com.studycompanion.notifications.NotificationHelper
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import com.studycompanion.data.repository.FocusRepository

@HiltAndroidApp
class StudyCompanionApp : Application() {

    @Inject lateinit var userPreferences: UserPreferences
    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject lateinit var reminderRepository: ReminderRepository
    @Inject lateinit var focusRepository: FocusRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate() // Hilt injects the fields above here

        val mode = runBlocking { userPreferences.themeMode.first() }
        AppCompatDelegate.setDefaultNightMode(mode.nightMode)

        notificationHelper.createChannel()
        // Safety net: make sure every stored reminder has an alarm.
        appScope.launch {
            reminderRepository.rescheduleAll()
            focusRepository.restore()
        }
    }
}