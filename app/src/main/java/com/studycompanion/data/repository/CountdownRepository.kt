package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.CountdownDao
import com.studycompanion.data.local.entities.CountdownEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class CountdownRepository @Inject constructor(private val dao: CountdownDao) {

    fun observeAll(): Flow<List<CountdownEntity>> = dao.observeAll()

    suspend fun add(title: String, note: String, dueAt: Long): Long =
        dao.insert(CountdownEntity(title = title.trim(), note = note.trim(), dueAt = dueAt))

    suspend fun update(countdown: CountdownEntity, title: String, note: String, dueAt: Long) =
        dao.update(
            countdown.copy(
                title = title.trim(),
                note = note.trim(),
                dueAt = dueAt,
                updatedAt = System.currentTimeMillis()
            )
        )

    suspend fun delete(id: Long) = dao.softDelete(id, System.currentTimeMillis())
}
