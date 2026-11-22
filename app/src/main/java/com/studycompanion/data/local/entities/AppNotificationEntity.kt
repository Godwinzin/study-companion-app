package com.studycompanion.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** One entry in the in-app notification inbox (the bell on Home). */
@Entity(tableName = "app_notifications")
data class AppNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    /** "reminder" or "focus"; decides the icon. */
    val kind: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    /** The id of the notification in the status bar, so marking this read can remove it from there. */
    @ColumnInfo(defaultValue = "0")
    val systemId: Int = 0
)
