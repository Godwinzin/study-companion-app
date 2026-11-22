package com.studycompanion.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(ReminderIntents.EXTRA_REMINDER_ID, -1L)
        if (id < 0) return

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext, ReminderEntryPoint::class.java
        )
        val pending = goAsync() // keeps the receiver alive while we use the database
        CoroutineScope(Dispatchers.IO).launch {
            try {
                entryPoint.reminderRepository().onAlarmFired(id)?.let {
                    entryPoint.notificationHelper().show(it)
                }
            } finally {
                pending.finish()
            }
        }
    }
}