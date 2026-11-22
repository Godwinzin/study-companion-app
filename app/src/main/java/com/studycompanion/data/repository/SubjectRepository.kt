package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.SubjectDao
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.local.entities.SubjectWithCounts
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class SubjectRepository @Inject constructor(private val dao: SubjectDao) {

    fun observeSubjects(): Flow<List<SubjectWithCounts>> = dao.observeAllWithCounts()

    fun observeSubject(id: Long): Flow<SubjectEntity?> = dao.observeById(id)

    suspend fun addSubject(
        name: String,
        description: String,
        code: String = "",
        creditHours: Int = 0
    ): Long = dao.insert(
        SubjectEntity(
            name = name.trim(),
            description = description.trim(),
            code = code.trim(),
            creditHours = creditHours
        )
    )

    suspend fun updateSubject(subject: SubjectEntity) =
        dao.update(subject.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteSubject(id: Long) =
        dao.softDeleteWithTopics(id, System.currentTimeMillis())
}