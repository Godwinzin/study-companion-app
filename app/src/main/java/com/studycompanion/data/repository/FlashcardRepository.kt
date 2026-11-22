package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.FlashcardDao
import com.studycompanion.data.local.entities.FlashcardEntity
import com.studycompanion.domain.usecases.Grade
import com.studycompanion.domain.usecases.Sm2
import com.studycompanion.domain.usecases.StudyQueue
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class FlashcardRepository @Inject constructor(private val dao: FlashcardDao) {

    fun observeAll(): Flow<List<FlashcardEntity>> = dao.observeAll()

    suspend fun add(front: String, back: String, subjectId: Long?): Long =
        dao.insert(FlashcardEntity(subjectId = subjectId, front = front.trim(), back = back.trim()))

    suspend fun update(card: FlashcardEntity, front: String, back: String, subjectId: Long?) =
        dao.update(
            card.copy(
                front = front.trim(),
                back = back.trim(),
                subjectId = subjectId,
                updatedAt = System.currentTimeMillis()
            )
        )

    suspend fun delete(id: Long) = dao.softDelete(id, System.currentTimeMillis())

    /** The cards to study now, for one subject or (null) for all of them. */
    suspend fun buildQueue(subjectId: Long?): List<FlashcardEntity> =
        StudyQueue.build(dao.getAll(), subjectId)

    /** Saves the result of answering [card] and returns the updated card. */
    suspend fun review(card: FlashcardEntity, grade: Grade): FlashcardEntity {
        val updated = Sm2.schedule(card, grade)
        dao.update(updated)
        return updated
    }
}
