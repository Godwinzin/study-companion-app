package com.studycompanion.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.studycompanion.data.local.dao.DocumentDao
import com.studycompanion.data.local.entities.DocumentEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What a picked file turned out to be, checked before the user is asked for a title. */
sealed interface PickResult {
    data class Ok(val name: String, val mimeType: String, val sizeBytes: Long) : PickResult
    data object Unsupported : PickResult
    data object TooLarge : PickResult
    data object Unreadable : PickResult
}

sealed interface AddResult {
    data class Added(val id: Long) : AddResult
    data object TooLarge : AddResult
    data object Failed : AddResult
}

@Singleton
class DocumentRepository @Inject constructor(
    private val dao: DocumentDao,
    @ApplicationContext private val context: Context
) {
    private val folder: File
        get() = File(context.filesDir, "documents").also { it.mkdirs() }

    fun observeAll(): Flow<List<DocumentEntity>> = dao.observeAll()

    suspend fun get(id: Long): DocumentEntity? = dao.getById(id)

    /** Reads the file's name and size and decides whether the app can take it. */
    suspend fun inspect(uri: Uri): PickResult = withContext(Dispatchers.IO) {
        var name: String? = null
        var size = -1L
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameColumn >= 0) name = cursor.getString(nameColumn)
                    if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) size = cursor.getLong(sizeColumn)
                }
            }
        } catch (e: Exception) {
            return@withContext PickResult.Unreadable
        }

        val fileName = name ?: return@withContext PickResult.Unreadable
        val reported = context.contentResolver.getType(uri)
        val lower = fileName.lowercase()
        val mime = when {
            reported == DocumentEntity.MIME_PDF || lower.endsWith(".pdf") -> DocumentEntity.MIME_PDF
            reported == DocumentEntity.MIME_DOCX || lower.endsWith(".docx") -> DocumentEntity.MIME_DOCX
            else -> return@withContext PickResult.Unsupported
        }
        if (size > MAX_BYTES) PickResult.TooLarge else PickResult.Ok(fileName, mime, size)
    }

    /** The original name with characters that cannot appear in a file name replaced, and the right ending. */
    private fun safeName(name: String, mimeType: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().take(120)
        val extension = if (mimeType == DocumentEntity.MIME_PDF) ".pdf" else ".docx"
        return if (cleaned.lowercase().endsWith(extension)) cleaned
        else cleaned.ifEmpty { "document" } + extension
    }

    /** Copies the file into the app's private folder and records it. */
    suspend fun add(uri: Uri, info: PickResult.Ok, title: String, subjectId: Long?): AddResult {
        val storedName = UUID.randomUUID().toString()
        // Each document gets its own folder, so the file can keep its real name.
        val home = File(folder, storedName).also { it.mkdirs() }
        val target = File(home, safeName(info.name, info.mimeType))

        when (copyIn(uri, target)) {
            Copy.TOO_LARGE -> { home.deleteRecursively(); return AddResult.TooLarge }
            Copy.FAILED -> { home.deleteRecursively(); return AddResult.Failed }
            Copy.OK -> Unit
        }

        val id = dao.insert(
            DocumentEntity(
                subjectId = subjectId,
                title = title.trim(),
                fileName = info.name,
                mimeType = info.mimeType,
                sizeBytes = target.length(),
                storedName = storedName
            )
        )
        return AddResult.Added(id)
    }

    suspend fun update(document: DocumentEntity, title: String, subjectId: Long?) =
        dao.update(
            document.copy(
                title = title.trim(),
                subjectId = subjectId,
                updatedAt = System.currentTimeMillis()
            )
        )

    /** Removes the record and frees the space the saved copy and its text used. */
    suspend fun delete(document: DocumentEntity) {
        dao.softDelete(document.id, System.currentTimeMillis())
        withContext(Dispatchers.IO) {
            File(folder, document.storedName).deleteRecursively()
            File(folder, document.storedFileName).delete()   // copies saved before this change
            textFileOf(document).delete()
        }
    }

    fun fileOf(document: DocumentEntity): File {
        val named = File(File(folder, document.storedName), safeName(document.fileName, document.mimeType))
        // Documents added before names were kept are stored directly under their random name.
        return if (named.exists()) named else File(folder, document.storedFileName)
    }

    /** Where the extracted text will be kept (written in the next step). */
    fun textFileOf(document: DocumentEntity): File = File(folder, "${document.storedName}.txt")

    /** A link another app can open, or null if the saved copy has gone missing. */
    fun uriFor(document: DocumentEntity): Uri? {
        val file = fileOf(document)
        if (!file.exists()) return null
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private enum class Copy { OK, TOO_LARGE, FAILED }

    private suspend fun copyIn(uri: Uri, target: File): Copy = withContext(Dispatchers.IO) {
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext Copy.FAILED
            var result = Copy.OK
            input.use { source ->
                target.outputStream().use { sink ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        total += read
                        // The reported size can be missing or wrong, so count the real bytes too.
                        if (total > MAX_BYTES) {
                            result = Copy.TOO_LARGE
                            break
                        }
                        sink.write(buffer, 0, read)
                    }
                }
            }
            result
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Copy.FAILED
        }
    }

    companion object {
        const val MAX_BYTES = 25L * 1024 * 1024
    }
}