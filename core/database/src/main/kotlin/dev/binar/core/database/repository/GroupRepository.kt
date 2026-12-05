package dev.binar.core.database.repository

import android.database.SQLException
import dev.binar.core.database.di.IoDispatcher
import dev.binar.core.database.room.AccountDao
import dev.binar.core.database.room.GroupDao
import dev.binar.core.database.room.GroupEntity
import dev.binar.core.model.AccountGroup
import dev.binar.core.model.GroupLimits
import dev.binar.core.model.Outcome
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

sealed interface GroupError {
    data object BlankName : GroupError
    data object NameTooLong : GroupError
    data object DuplicateName : GroupError
    data object Storage : GroupError
}

interface GroupRepository {
    /** Groups in display order. */
    val groups: Flow<List<AccountGroup>>

    suspend fun create(name: String): Outcome<AccountGroup, GroupError>

    /** Returns the id of the group called [name] (case-insensitive), creating it if needed. */
    suspend fun findOrCreate(name: String): Outcome<AccountGroup, GroupError>

    /** Deletes the group; its accounts move to "no group", they are never deleted. */
    suspend fun delete(id: String): Outcome<Unit, GroupError>

    suspend fun reorder(orderedIds: List<String>): Outcome<Unit, GroupError>
}

internal class RoomGroupRepository @Inject constructor(
    private val groupDao: GroupDao,
    private val accountDao: AccountDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) : GroupRepository {

    override val groups: Flow<List<AccountGroup>> = groupDao.observeAll()
        .map { rows -> rows.map { AccountGroup(it.id, it.name, it.position) } }
        .catch { emit(emptyList()) }
        .flowOn(io)

    override suspend fun create(name: String): Outcome<AccountGroup, GroupError> = guarded {
        val clean = name.trim()
        when {
            clean.isEmpty() -> Outcome.Failure(GroupError.BlankName)
            clean.length > GroupLimits.MAX_NAME_LENGTH -> Outcome.Failure(GroupError.NameTooLong)
            groupDao.getAll().any { it.name.equals(clean, ignoreCase = true) } -> Outcome.Failure(GroupError.DuplicateName)
            else -> Outcome.Success(insert(clean))
        }
    }

    override suspend fun findOrCreate(name: String): Outcome<AccountGroup, GroupError> = guarded {
        val clean = name.trim().take(GroupLimits.MAX_NAME_LENGTH)
        if (clean.isEmpty()) return@guarded Outcome.Failure(GroupError.BlankName)
        val existing = groupDao.getAll().firstOrNull { it.name.equals(clean, ignoreCase = true) }
        Outcome.Success(existing?.let { AccountGroup(it.id, it.name, it.position) } ?: insert(clean))
    }

    override suspend fun delete(id: String): Outcome<Unit, GroupError> = guarded {
        accountDao.clearGroup(id)
        groupDao.deleteById(id)
        Outcome.Success(Unit)
    }

    override suspend fun reorder(orderedIds: List<String>): Outcome<Unit, GroupError> = guarded {
        groupDao.updatePositions(orderedIds)
        Outcome.Success(Unit)
    }

    private suspend fun insert(name: String): AccountGroup {
        val entity = GroupEntity(UUID.randomUUID().toString(), name, groupDao.maxPosition() + 1)
        groupDao.insert(entity)
        return AccountGroup(entity.id, entity.name, entity.position)
    }

    private suspend inline fun <T> guarded(crossinline block: suspend () -> Outcome<T, GroupError>): Outcome<T, GroupError> =
        withContext(io) {
            try {
                block()
            } catch (_: SQLException) {
                Outcome.Failure(GroupError.Storage)
            } catch (_: IllegalStateException) {
                Outcome.Failure(GroupError.Storage)
            }
        }
}
