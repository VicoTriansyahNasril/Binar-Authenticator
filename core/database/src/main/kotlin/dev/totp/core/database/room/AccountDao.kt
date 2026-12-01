package dev.totp.core.database.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY created_at ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY created_at ASC")
    suspend fun getAll(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<AccountEntity>)

    /** Used by undo: puts back exactly the row that was deleted. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AccountEntity)

    @Query("UPDATE accounts SET is_pinned = :pinned WHERE id = :id")
    suspend fun updatePinned(id: String, pinned: Boolean): Int

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM accounts WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>): Int

    @Transaction
    suspend fun deleteInChunks(ids: List<String>): Int =
        ids.chunked(SQLITE_MAX_VARIABLES).sumOf { deleteByIds(it) }

    private companion object {
        const val SQLITE_MAX_VARIABLES = 900
    }
}
