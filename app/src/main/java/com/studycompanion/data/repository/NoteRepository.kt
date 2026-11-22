package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.NoteDao
import com.studycompanion.data.local.dao.TagDao
import com.studycompanion.data.local.entities.NoteEntity
import com.studycompanion.data.local.entities.NoteTagName
import com.studycompanion.data.local.entities.NoteWithSubject
import com.studycompanion.data.local.entities.TagEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class NoteRepository @Inject constructor(
    private val dao: NoteDao,
    private val tagDao: TagDao
) {

    fun observeNotes(): Flow<List<NoteWithSubject>> = dao.observeAll()

    fun observeNoteTags(): Flow<List<NoteTagName>> = tagDao.observeNoteTags()

    fun observeUsedTags(): Flow<List<TagEntity>> = tagDao.observeUsedTags()

    suspend fun getNote(id: Long): NoteEntity? = dao.getById(id)

    suspend fun tagsFor(noteId: Long): List<String> = tagDao.tagsForNote(noteId).map { it.name }

    suspend fun allTagNames(): List<String> = tagDao.allTags().map { it.name }

    suspend fun setTags(noteId: Long, names: List<String>) = tagDao.setTagsForNote(noteId, names)

    suspend fun create(title: String, body: String, spans: String, subjectId: Long?): Long =
        dao.insert(NoteEntity(title = title, body = body, spans = spans, subjectId = subjectId))

    suspend fun update(id: Long, title: String, body: String, spans: String, subjectId: Long?) =
        dao.updateContent(id, title, body, spans, subjectId, System.currentTimeMillis())

    suspend fun setPinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun softDelete(id: Long) = dao.softDelete(id)

    suspend fun restore(id: Long) = dao.restore(id)
}