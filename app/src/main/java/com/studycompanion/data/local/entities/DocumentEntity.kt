package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A PDF or Word file the user added, optionally filed under a subject. */
@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long? = null,
    val title: String,
    /** The file's original name, for reference. */
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    /** Name of the private copy in the app's documents folder, without its extension. */
    val storedName: String,
    /** One of the TEXT_ constants below. */
    val textStatus: Int = TEXT_PENDING,
    val charCount: Int = 0,
    val pageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
) {
    val isPdf: Boolean get() = mimeType == MIME_PDF
    val storedFileName: String get() = "$storedName.${if (isPdf) "pdf" else "docx"}"

    companion object {
        const val MIME_PDF = "application/pdf"
        const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

        const val TEXT_PENDING = 0   // not read yet
        const val TEXT_READY = 1     // text extracted and saved
        const val TEXT_NONE = 2      // no readable text (for example a scanned PDF)
        const val TEXT_FAILED = 3    // reading failed
    }
}