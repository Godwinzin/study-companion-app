package com.studycompanion.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.studycompanion.data.local.entities.ReminderEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Talks to AlarmManager. One alarm per reminder and one per running focus session; each has
 * its own PendingIntent, so scheduling again replaces the previous alarm.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    /** On Android 12+ the user must allow "Alarms & reminders" for exact timing. */
    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    /**
     * Each reminder gets two alarms for the same moment. The first is allowed to fire while the phone
     * is idle, but Android rations those, so alarms a minute apart can be held back. The second is a
     * plain exact alarm, which is not rationed while the phone is awake. Whichever fires first shows the
     * reminder; the other finds it already handled and does nothing.
     */
    fun schedule(reminder: ReminderEntity, atMillis: Long = reminder.nextAlarmTime) {
        val pendingIntent = reminderIntent(reminder.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val backup = reminderIntent(reminder.id, PendingIntent.FLAG_UPDATE_CURRENT, backup = true)
        setAlarm(atMillis, pendingIntent)
        if (backup != null && canScheduleExact()) {
            try {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, atMillis, backup)
            } catch (e: SecurityException) {
                // Exact alarms were switched off a moment ago; the first alarm still covers this reminder.
            }
        }
    }

    fun cancel(reminderId: Long) {
        for (backup in listOf(false, true)) {
            reminderIntent(reminderId, PendingIntent.FLAG_NO_CREATE, backup)?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }
    }

    fun scheduleFocus(sessionId: Long, atMillis: Long) {
        val pendingIntent = focusIntent(sessionId, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        setAlarm(atMillis, pendingIntent)
    }

    fun cancelFocus(sessionId: Long) {
        focusIntent(sessionId, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    private fun setAlarm(atMillis: Long, pendingIntent: PendingIntent) {
        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            // Permission was revoked between the check and the call: fall back to inexact.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pendingIntent)
        }
    }

    private fun reminderIntent(reminderId: Long, flag: Int, backup: Boolean = false): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderIntents.ACTION_FIRE)
            .putExtra(ReminderIntents.EXTRA_REMINDER_ID, reminderId)
        return PendingIntent.getBroadcast(
            context,
            reminderId.toInt() + if (backup) BACKUP_REQUEST_OFFSET else 0,
            intent,
            flag or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun focusIntent(sessionId: Long, flag: Int): PendingIntent? {
        val intent = Intent(context, FocusReceiver::class.java)
            .setAction(ReminderIntents.ACTION_FOCUS_DONE)
            .putExtra(ReminderIntents.EXTRA_FOCUS_ID, sessionId)
        return PendingIntent.getBroadcast(
            context, sessionId.toInt(), intent, flag or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private companion object {
        /** Keeps the backup alarm's PendingIntent separate from the main one. */
        const val BACKUP_REQUEST_OFFSET = 5_000_000
    }
}
