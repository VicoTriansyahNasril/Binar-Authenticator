package dev.binar.core.database.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY position ASC, created_at ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY position ASC, created_at ASC")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: String): AccountEntity?

    @Query("SELECT COALESCE(MAX(position), 0) FROM accounts")
    suspend fun maxPosition(): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<AccountEntity>)

    /** Used by undo: puts back exactly the row that was deleted. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AccountEntity)

    @Query("UPDATE accounts SET is_pinned = :pinned WHERE id = :id")
    suspend fun updatePinned(id: String, pinned: Boolean): Int

    @Query("UPDATE accounts SET group_id = :groupId WHERE id = :id")
    suspend fun updateGroup(id: String, groupId: String?): Int

    @Query("UPDATE accounts SET iv = :iv, ciphertext = :ciphertext WHERE id = :id")
    suspend fun updateCiphertext(id: String, iv: ByteArray, ciphertext: ByteArray): Int

    @Query("UPDATE accounts SET copy_count = copy_count + 1 WHERE id = :id")
    suspend fun incrementCopyCount(id: String): Int

    @Query("UPDATE accounts SET position = :position WHERE id = :id")
    suspend fun updatePosition(id: String, position: Long): Int

    @Transaction
    suspend fun updatePositions(orderedIds: List<String>) {
        orderedIds.forEachIndexed { index, id -> updatePosition(id, index.toLong() + 1) }
    }

    @Query("UPDATE accounts SET group_id = NULL WHERE group_id = :groupId")
    suspend fun clearGroup(groupId: String): Int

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

@Dao
interface GroupDao {
    @Query("SELECT * FROM account_groups ORDER BY position ASC, name ASC")
    fun observeAll(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM account_groups ORDER BY position ASC, name ASC")
    suspend fun getAll(): List<GroupEntity>

    @Query("SELECT COALESCE(MAX(position), 0) FROM account_groups")
    suspend fun maxPosition(): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: GroupEntity)

    @Query("DELETE FROM account_groups WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("UPDATE account_groups SET position = :position WHERE id = :id")
    suspend fun updatePosition(id: String, position: Long): Int

    @Transaction
    suspend fun updatePositions(orderedIds: List<String>) {
        orderedIds.forEachIndexed { index, id -> updatePosition(id, index.toLong() + 1) }
    }
}
