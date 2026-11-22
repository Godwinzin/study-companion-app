package com.studycompanion.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Fires when a focus timer reaches zero, even if the app is closed. */
class FocusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(ReminderIntents.EXTRA_FOCUS_ID, -1L)
        if (id < 0) return

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext, ReminderEntryPoint::class.java
        )
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                entryPoint.focusRepository().onTimerFinished(id)?.let {
                    entryPoint.notificationHelper().showFocusComplete(it)
                }
            } finally {
                pending.finish()
            }
        }
    }
}