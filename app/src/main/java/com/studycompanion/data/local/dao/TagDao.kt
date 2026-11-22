package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.studycompanion.data.local.entities.NoteTagCrossRef
import com.studycompanion.data.local.entities.NoteTagName
import com.studycompanion.data.local.entities.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class TagDao {

    @Query("SELECT * FROM tags ORDER BY name")
    abstract suspend fun allTags(): List<TagEntity>

    /** Only tags that are on at least one note that has not been deleted. */
    @Query(
        """
        SELECT DISTINCT t.* FROM tags t
        JOIN note_tags nt ON nt.tagId = t.id
        JOIN notes n ON n.id = nt.noteId
        WHERE n.isDeleted = 0
        ORDER BY t.name
        """
    )
    abstract fun observeUsedTags(): Flow<List<TagEntity>>

    @Query(
        """
        SELECT nt.noteId AS noteId, t.name AS name FROM note_tags nt
        JOIN tags t ON t.id = nt.tagId
        JOIN notes n ON n.id = nt.noteId
        WHERE n.isDeleted = 0
        """
    )
    abstract fun observeNoteTags(): Flow<List<NoteTagName>>

    @Query(
        """
        SELECT t.* FROM tags t
        JOIN note_tags nt ON nt.tagId = t.id
        WHERE nt.noteId = :noteId
        ORDER BY t.name
        """
    )
    abstract suspend fun tagsForNote(noteId: Long): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertTag(tag: TagEntity): Long

    @Query("SELECT id FROM tags WHERE name = :name")
    abstract suspend fun idByName(name: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun addCrossRef(ref: NoteTagCrossRef)

    @Query("DELETE FROM note_tags WHERE noteId = :noteId")
    abstract suspend fun clearNoteTags(noteId: Long)

    /** Replaces a note's tags in one go, creating any tag that does not exist yet. */
    @Transaction
    open suspend fun setTagsForNote(noteId: Long, names: List<String>) {
        clearNoteTags(noteId)
        for (name in names) {
            insertTag(TagEntity(name = name))
            val tagId = idByName(name) ?: continue
            addCrossRef(NoteTagCrossRef(noteId, tagId))
        }
    }
}