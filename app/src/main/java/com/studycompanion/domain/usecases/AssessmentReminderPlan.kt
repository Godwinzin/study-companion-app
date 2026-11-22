package com.studycompanion.domain.usecases

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Builds the escalating reminder schedule for a CAT, exam or assignment. */
object AssessmentReminderPlan {

    data class Step(val triggerAt: Long, val title: String)

    private const val MORNING_HOUR = 8

    fun build(
        label: String,
        dueAt: Long,
        morningMinutes: Int = 8 * 60,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Step> {
        val due = Instant.ofEpochMilli(dueAt).atZone(zone)
        val steps = mutableListOf<Step>()

        fun morning(daysBefore: Long): ZonedDateTime =
            due.toLocalDate().minusDays(daysBefore)
                .atTime(morningMinutes / 60, morningMinutes % 60).atZone(zone)

        // Only steps that are still in the future and before the due time are kept.
        fun add(at: ZonedDateTime, text: String) {
            val millis = at.toInstant().toEpochMilli()
            if (millis > now && millis < dueAt) steps.add(Step(millis, text))
        }

        // One reminder every morning for the last two weeks.
        for (d in 14L downTo 2L) {
            val text = when (d) {
                14L -> "$label in 2 weeks"
                7L -> "$label in 1 week"
                else -> "$label in $d days"
            }
            add(morning(d), text)
        }
        add(morning(1), "$label is tomorrow")
        add(morning(0), "$label is today")
        add(due.minusHours(2), "$label in 2 hours")
        return steps
    }
}