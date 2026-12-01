package dev.totp.feature.settings.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.totp.core.database.backup.BackupRepository
import dev.totp.core.database.di.IoDispatcher
import dev.totp.core.model.BackupError
import dev.totp.core.model.Outcome
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject

/** Storage Access Framework I/O for backup files; the user picks the location. */
class BackupDocuments @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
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
