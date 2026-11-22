package com.studycompanion.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext, ReminderEntryPoint::class.java
        )
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                entryPoint.reminderRepository().rescheduleAll()
                entryPoint.focusRepository().restore()
            } finally {
                pending.finish()
            }
        }
    }
}