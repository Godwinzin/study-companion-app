package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One flashcard plus its spaced-repetition state (SM-2).
 *
 * A card is "new" until it is first reviewed ([lastReviewedAt] is 0). After that [dueAt] says when
 * it should come back, [intervalDays] is the current gap, and [easeFactor] says how easy it is.
 */
@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long? = null,
    val front: String,
    val back: String,
    /** Successful reviews in a row. Back to 0 when the card is forgotten. */
    val repetitions: Int = 0,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val dueAt: Long = 0,
    val lastReviewedAt: Long = 0,
    /** When the card was first studied; used to limit how many new cards appear per day. */
    val firstReviewedAt: Long = 0,
    val lapses: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
) {
    val isNew: Boolean get() = lastReviewedAt == 0L
}
