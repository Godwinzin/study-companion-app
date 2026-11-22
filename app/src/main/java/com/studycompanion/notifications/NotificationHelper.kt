package com.studycompanion.notifications

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.studycompanion.MainActivity
import com.studycompanion.R
import com.studycompanion.data.local.dao.AppNotificationDao
import com.studycompanion.data.local.entities.AppNotificationEntity
import com.studycompanion.data.local.entities.ReminderEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import com.studycompanion.data.local.entities.FocusSessionEntity

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val inbox: AppNotificationDao
) {

    fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)

        // The old channels let Android decide when to play the sound, and it skipped some when
        // several alerts came close together. The new ones are silent: the app plays the sound itself.
        manager.deleteNotificationChannel(OLD_CHANNEL_ID)
        manager.deleteNotificationChannel(OLD_FOCUS_CHANNEL_ID)

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_reminders_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_reminders_description)
                setSound(null, null)
                enableVibration(true)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                FOCUS_CHANNEL_ID,
                context.getString(R.string.channel_focus_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_focus_description)
                setSound(null, null)
                enableVibration(true)
            }
        )
    }

    /** False when the permission (Android 13+) or the app's notifications are switched off. */
    fun notificationsEnabled(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    @SuppressLint("MissingPermission") // checked through notificationsEnabled()
    suspend fun show(reminder: ReminderEntity) {
        // A reminder that belongs to a planned study session gets its own wording and opens the Sessions tab.
        val isSession = reminder.assessmentId == null && inbox.sessionCountForReminder(reminder.id) > 0
        val text = context.getString(
            if (isSession) R.string.notification_session_text else R.string.notification_text
        )
        val inboxText = context.getString(
            if (isSession) R.string.notification_session_inbox_text else R.string.notification_inbox_text
        )

        // Every reminder goes into the in-app inbox, even if system notifications are switched off.
        logToInbox(reminder.title, inboxText, if (isSession) "session" else "reminder", reminder.id.toInt())
        if (!notificationsEnabled()) return

        val openApp = PendingIntent.getActivity(
            context,
            reminder.id.toInt() * 10,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply {
                    // Assessment reminders open that assessment, session reminders open the Sessions tab
                    // and everything else opens the Reminders tab.
                    val assessmentId = reminder.assessmentId
                    when {
                        assessmentId != null -> {
                            putExtra(ReminderIntents.EXTRA_OPEN, ReminderIntents.OPEN_ASSESSMENT)
                            putExtra(ReminderIntents.EXTRA_ASSESSMENT_ID, assessmentId)
                        }
                        isSession -> putExtra(ReminderIntents.EXTRA_OPEN, ReminderIntents.OPEN_SESSIONS)
                        else -> putExtra(ReminderIntents.EXTRA_OPEN, ReminderIntents.OPEN_REMINDERS)
                    }
                    putExtra(ReminderIntents.EXTRA_SYSTEM_ID, reminder.id.toInt())
                },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_planner)
            .setContentTitle(reminder.title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .addAction(0, context.getString(R.string.action_done),
                actionIntent(reminder.id, ReminderIntents.ACTION_DONE, 1))
            .addAction(0, context.getString(R.string.action_snooze),
                actionIntent(reminder.id, ReminderIntents.ACTION_SNOOZE, 2))
            .addAction(0, context.getString(R.string.action_skip),
                actionIntent(reminder.id, ReminderIntents.ACTION_SKIP, 3))
            .build()

        alert()
        NotificationManagerCompat.from(context).notify(reminder.id.toInt(), notification)
    }
    @SuppressLint("MissingPermission") // checked through notificationsEnabled()
    fun showFocusComplete(session: FocusSessionEntity) {
        logToInbox(
            context.getString(R.string.focus_done_title),
            context.getString(R.string.focus_done_text, session.plannedMinutes),
            "focus",
            FOCUS_NOTIFICATION_BASE + session.id.toInt()
        )
        if (!notificationsEnabled()) return

        val openApp = PendingIntent.getActivity(
            context,
            FOCUS_REQUEST_BASE + session.id.toInt(),
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(ReminderIntents.EXTRA_OPEN, ReminderIntents.OPEN_FOCUS)
                .putExtra(ReminderIntents.EXTRA_SYSTEM_ID, FOCUS_NOTIFICATION_BASE + session.id.toInt()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, FOCUS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_focus)
            .setContentTitle(context.getString(R.string.focus_done_title))
            .setContentText(context.getString(R.string.focus_done_text, session.plannedMinutes))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()

        alert()
        NotificationManagerCompat.from(context)
            .notify(FOCUS_NOTIFICATION_BASE + session.id.toInt(), notification)
    }

    private var lastTone: Ringtone? = null

    /**
     * Plays the notification sound for every alert, even when several arrive a minute apart.
     * It follows the phone's rules: silent in silent or vibrate mode and in Do Not Disturb.
     */
    private fun alert() {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val tone = RingtoneManager.getRingtone(context, uri) ?: return
            tone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            lastTone?.stop() // a newer alert replaces one that is still playing
            tone.play()
            lastTone = tone // keep a reference so the sound is not cut short
        } catch (e: Exception) {
            // A missing or unreadable ringtone must never stop the notification itself.
        }
    }

    private fun logToInbox(title: String, body: String, kind: String, systemId: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            inbox.insert(AppNotificationEntity(title = title, body = body, kind = kind, systemId = systemId))
            inbox.trim()
        }
    }

    /** Called when the user acts on a notification from the status bar, so the inbox shows it as read. */
    suspend fun markInboxRead(systemId: Int) = inbox.markReadBySystemId(systemId)

    /** Removes one notification from the status bar by its id. */
    fun dismiss(systemId: Int) {
        if (systemId != 0) NotificationManagerCompat.from(context).cancel(systemId)
    }

    fun dismissAll() {
        NotificationManagerCompat.from(context).cancelAll()
    }

    fun cancel(reminderId: Long) {
        NotificationManagerCompat.from(context).cancel(reminderId.toInt())
    }

    private fun actionIntent(reminderId: Long, action: String, slot: Int): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java)
            .setAction(action)
            .putExtra(ReminderIntents.EXTRA_REMINDER_ID, reminderId)
        return PendingIntent.getBroadcast(
            context,
            reminderId.toInt() * 10 + slot,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_ID = "reminders_v2"
        const val FOCUS_CHANNEL_ID = "focus_v2"
        private const val OLD_CHANNEL_ID = "study_reminders"
        private const val OLD_FOCUS_CHANNEL_ID = "focus_timer"
        private const val FOCUS_NOTIFICATION_BASE = 1_000_000
        private const val FOCUS_REQUEST_BASE = 2_000_000
    }
}