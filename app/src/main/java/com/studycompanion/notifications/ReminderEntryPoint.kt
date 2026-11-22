package com.studycompanion.notifications

import com.studycompanion.data.repository.FocusRepository
import com.studycompanion.data.repository.ReminderRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun reminderRepository(): ReminderRepository
    fun focusRepository(): FocusRepository
    fun notificationHelper(): NotificationHelper
}