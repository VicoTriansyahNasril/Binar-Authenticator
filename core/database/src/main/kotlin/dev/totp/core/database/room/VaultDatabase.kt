package dev.totp.core.database.room

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [AccountEntity::class], version = 1, exportSchema = true)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao

    companion object {
        const val NAME = "vault.db"
    }
}
