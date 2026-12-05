package dev.binar.core.database.room

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * v2: groups, manual order, copy counts and the account's source. Every new account
 * column has a default, so the move from v1 is a pure additive auto-migration; existing
 * rows keep their order through the created_at tie-breaker until first reordered.
 */
@Database(
    entities = [AccountEntity::class, GroupEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun groupDao(): GroupDao

    companion object {
        const val NAME = "vault.db"
    }
}
