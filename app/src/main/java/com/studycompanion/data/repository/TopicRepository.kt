package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.TopicDao
import com.studycompanion.data.local.entities.TopicEntity
import com.studycompanion.domain.models.TopicStatus
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class TopicRepository @Inject constructor(private val dao: TopicDao) {

    fun observeTopics(subjectId: Long): Flow<List<TopicEntity>> = dao.observeBySubject(subjectId)

    suspend fun addTopic(subjectId: Long, title: String): Long =
        dao.insert(TopicEntity(subjectId = subjectId, title = title.trim()))

    suspend fun renameTopic(topic: TopicEntity, newTitle: String) =
        dao.update(topic.copy(title = newTitle.trim(), updatedAt = System.currentTimeMillis()))

    suspend fun setStatus(id: Long, status: TopicStatus) =
        dao.updateStatus(id, status, System.currentTimeMillis())

    suspend fun deleteTopic(id: Long) = dao.softDelete(id, System.currentTimeMillis())
}