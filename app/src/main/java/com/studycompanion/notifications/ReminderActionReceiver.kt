package com.studycompanion.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(ReminderIntents.EXTRA_REMINDER_ID, -1L)
        if (id < 0) return

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext, ReminderEntryPoint::class.java
        )
        val repository = entryPoint.reminderRepository()
        val action = intent.action
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ReminderIntents.ACTION_DONE -> repository.complete(id)
                    ReminderIntents.ACTION_SNOOZE -> repository.snooze(id, ReminderIntents.SNOOZE_MINUTES)
                    ReminderIntents.ACTION_SKIP -> repository.skip(id)
                }
                entryPoint.notificationHelper().markInboxRead(id.toInt())
                entryPoint.notificationHelper().cancel(id)
            } finally {
                pending.finish()
            }
        }
    }
}