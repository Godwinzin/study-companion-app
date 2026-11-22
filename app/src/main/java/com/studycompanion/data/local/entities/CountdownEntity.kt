package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A standalone countdown to any date the user cares about. */
@Entity(tableName = "countdowns")
data class CountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** Optional extra detail shown under the title. */
    val note: String = "",
    val dueAt: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)
