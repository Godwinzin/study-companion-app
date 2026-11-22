package com.studycompanion.domain.usecases

import com.studycompanion.data.local.entities.FlashcardEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

/** How well the card was remembered, from the four review buttons. */
enum class Grade { AGAIN, HARD, GOOD, EASY }

/** Cards that can be studied right now, and how many are on the way. */
data class DeckSummary(val due: Int, val newCards: Int, val total: Int) {
    val available: Int get() = due + newCards
}

/**
 * The SM-2 spaced-repetition rules, with four buttons instead of the 0 to 5 scale:
 * Again = 1, Hard = 3, Good = 4, Easy = 5 on the original scale.
 */
object Sm2 {

    const val NEW_CARDS_PER_DAY = 20
    const val LEARNING_MINUTES = 10
    private const val MIN_EASE = 1.3

    /** Days until the next review if [grade] is chosen. 0 means "again in a few minutes". */
    fun nextIntervalDays(card: FlashcardEntity, grade: Grade): Int {
        if (grade == Grade.AGAIN) return 0
        return when (card.repetitions) {
            0 -> if (grade == Grade.EASY) 3 else 1
            1 -> when (grade) {
                Grade.HARD -> 3
                Grade.GOOD -> 6
                else -> 8
            }
            else -> {
                val base = max(card.intervalDays, 1)
                val raw = when (grade) {
                    Grade.HARD -> base * 1.2
                    Grade.GOOD -> base * card.easeFactor
                    else -> base * card.easeFactor * 1.3
                }
                max(base + 1, raw.roundToInt())
            }
        }
    }

    /** Returns the card as it should be saved after being answered with [grade]. */
    fun schedule(
        card: FlashcardEntity,
        grade: Grade,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): FlashcardEntity {
        val first = if (card.firstReviewedAt == 0L) now else card.firstReviewedAt

        if (grade == Grade.AGAIN) {
            return card.copy(
                repetitions = 0,
                intervalDays = 0,
                easeFactor = max(MIN_EASE, card.easeFactor - 0.2),
                dueAt = now + LEARNING_MINUTES * 60_000L,
                lastReviewedAt = now,
                firstReviewedAt = first,
                lapses = card.lapses + 1,
                updatedAt = now
            )
        }

        val quality = when (grade) {
            Grade.HARD -> 3
            Grade.GOOD -> 4
            else -> 5
        }
        val miss = 5 - quality
        val ease = max(MIN_EASE, card.easeFactor + (0.1 - miss * (0.08 + miss * 0.02)))
        val days = nextIntervalDays(card, grade)
        // Whole days land at the start of that day, so a card is due all of that day.
        val today = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
        val dueAt = today.plusDays(days.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()

        return card.copy(
            repetitions = card.repetitions + 1,
            intervalDays = days,
            easeFactor = ease,
            dueAt = dueAt,
            lastReviewedAt = now,
            firstReviewedAt = first,
            updatedAt = now
        )
    }
}

/** Decides which cards are studied today. */
object StudyQueue {

    private fun endOfToday(now: Long, zone: ZoneId): Long =
        LocalDate.ofInstant(Instant.ofEpochMilli(now), zone).plusDays(1)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    private fun startOfToday(now: Long, zone: ZoneId): Long =
        LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    /** Due cards first (oldest due first), then new cards up to today's allowance. */
    fun build(
        all: List<FlashcardEntity>,
        subjectId: Long?,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<FlashcardEntity> {
        val end = endOfToday(now, zone)
        val introducedToday = all.count { it.firstReviewedAt >= startOfToday(now, zone) && it.firstReviewedAt > 0 }
        val allowance = max(0, Sm2.NEW_CARDS_PER_DAY - introducedToday)

        val pool = if (subjectId == null) all else all.filter { it.subjectId == subjectId }
        val due = pool.filter { !it.isNew && it.dueAt < end }.sortedBy { it.dueAt }
        val fresh = pool.filter { it.isNew }.sortedBy { it.createdAt }.take(allowance)
        return due + fresh
    }

    fun summarize(
        all: List<FlashcardEntity>,
        subjectId: Long?,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): DeckSummary {
        val queue = build(all, subjectId, now, zone)
        val pool = if (subjectId == null) all else all.filter { it.subjectId == subjectId }
        return DeckSummary(
            due = queue.count { !it.isNew },
            newCards = queue.count { it.isNew },
            total = pool.size
        )
    }
}
