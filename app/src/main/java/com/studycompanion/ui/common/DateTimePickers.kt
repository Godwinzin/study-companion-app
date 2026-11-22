package com.studycompanion.ui.common

import android.content.Context
import android.text.format.DateFormat
import androidx.fragment.app.FragmentManager
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.studycompanion.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

object DateTimePickers {

    fun pickDate(fm: FragmentManager, initial: LocalDate, onPicked: (LocalDate) -> Unit) {
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.select_date)
            .setSelection(initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            .build()
        picker.addOnPositiveButtonClickListener { selection ->
            onPicked(Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate())
        }
        picker.show(fm, "date_picker")
    }

    fun pickTime(context: Context, fm: FragmentManager, initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        val picker = MaterialTimePicker.Builder()
            .setInputMode(MaterialTimePicker.INPUT_MODE_KEYBOARD)
            .setTimeFormat(
                if (DateFormat.is24HourFormat(context)) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H
            )
            .setHour(initial.hour)
            .setMinute(initial.minute)
            .build()
        picker.addOnPositiveButtonClickListener { onPicked(LocalTime.of(picker.hour, picker.minute)) }
        picker.show(fm, "time_picker")
    }

    /** Date first, then time. */
    fun pickDateTime(
        context: Context,
        fm: FragmentManager,
        initial: LocalDateTime,
        onPicked: (LocalDateTime) -> Unit
    ) {
        pickDate(fm, initial.toLocalDate()) { date ->
            pickTime(context, fm, initial.toLocalTime()) { time ->
                onPicked(LocalDateTime.of(date, time))
            }
        }
    }
}