package com.studycompanion.notifications

object ReminderIntents {
    const val ACTION_FIRE = "com.studycompanion.action.FIRE"
    const val ACTION_DONE = "com.studycompanion.action.DONE"
    const val ACTION_SNOOZE = "com.studycompanion.action.SNOOZE"
    const val ACTION_SKIP = "com.studycompanion.action.SKIP"
    const val EXTRA_REMINDER_ID = "reminder_id"
    const val SNOOZE_MINUTES = 10
    const val ACTION_FOCUS_DONE = "com.studycompanion.action.FOCUS_DONE"
    const val EXTRA_FOCUS_ID = "focus_id"

    /** Which screen a tapped notification should open in the app. */
    const val EXTRA_OPEN = "open_destination"
    const val EXTRA_ASSESSMENT_ID = "open_assessment_id"
    const val OPEN_REMINDERS = "reminders"
    const val OPEN_ASSESSMENT = "assessment"
    const val OPEN_FOCUS = "focus"
    const val OPEN_SESSIONS = "sessions"

    /** The status-bar id of the notification, so opening it can mark its inbox entry as read. */
    const val EXTRA_SYSTEM_ID = "open_system_id"
}