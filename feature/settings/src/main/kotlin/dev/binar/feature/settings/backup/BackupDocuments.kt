package dev.binar.feature.settings.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.binar.core.database.backup.BackupRepository
import dev.binar.core.database.di.IoDispatcher
import dev.binar.core.model.BackupError
import dev.binar.core.model.Outcome
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject

/** What the import screen shows about the picked file. */
data class BackupFileInfo(val name: String?, val sizeBytes: Long?)

/** Storage Access Framework I/O for backup files; the user picks the location. */
class BackupDocuments @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    /** Display name and size from the provider; either may be missing. Never throws. */
    suspend fun describe(uri: Uri): BackupFileInfo = withContext(io) {
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                BackupFileInfo(
                    name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) cursor.getString(nameIndex) else null,
                    sizeBytes = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null,
                )
            } ?: BackupFileInfo(uri.lastPathSegment, null)
        } catch (_: RuntimeException) {
            // SecurityException / IllegalArgumentException from a provider that went away.
            BackupFileInfo(uri.lastPathSegment, null)
        }
    }

    suspend fun read(uri: Uri): Outcome<ByteArray, BackupError> = withContext(io) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Outcome.Failure(BackupError.Io(null))
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    // Bounded read: never pull an arbitrarily large file into memory.
                    if (out.size() > BackupRepository.MAX_FILE_BYTES) {
                        return@withContext Outcome.Failure(BackupError.FileTooLarge)
                    }
                }
                Outcome.Success(out.toByteArray())
            }
        } catch (e: IOException) {
            Outcome.Failure(BackupError.Io(e))
        } catch (e: SecurityException) {
            Outcome.Failure(BackupError.Io(e))
        }
    }

    suspend fun write(uri: Uri, bytes: ByteArray): Outcome<Unit, BackupError> = withContext(io) {
        try {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: return@withContext Outcome.Failure(BackupError.Io(null))
            stream.use { it.write(bytes) }
            Outcome.Success(Unit)
        } catch (e: IOException) {
            Outcome.Failure(BackupError.Io(e))
        } catch (e: SecurityException) {
            Outcome.Failure(BackupError.Io(e))
        }
    }

    /** Removes the empty file SAF created when an export is cancelled or fails. */
    suspend fun discard(uri: Uri) {
        withContext(io) {
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
        }
    }
}
