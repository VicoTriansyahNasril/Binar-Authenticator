package dev.binar.core.database.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.binar.core.database.backup.BackupRepository
import dev.binar.core.database.backup.EncryptedBackupRepository
import dev.binar.core.database.repository.AccountRepository
import dev.binar.core.database.repository.GroupRepository
import dev.binar.core.database.repository.RoomGroupRepository
import dev.binar.core.database.repository.VaultAccountRepository
import dev.binar.core.database.room.AccountDao
import dev.binar.core.database.room.GroupDao
import dev.binar.core.database.room.VaultDatabase
import dev.binar.core.database.settings.DataStoreSettingsRepository
import dev.binar.core.database.settings.SettingsRepository
import dev.binar.core.model.EpochClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseModule {

    @Binds
    internal abstract fun bindAccountRepository(impl: VaultAccountRepository): AccountRepository

    @Binds
    internal abstract fun bindGroupRepository(impl: RoomGroupRepository): GroupRepository

    @Binds
    internal abstract fun bindBackupRepository(impl: EncryptedBackupRepository): BackupRepository

    @Binds
    internal abstract fun bindSettingsRepository(impl: DataStoreSettingsRepository): SettingsRepository

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): VaultDatabase =
            Room.databaseBuilder(context, VaultDatabase::class.java, VaultDatabase.NAME).build()

        @Provides
        fun provideAccountDao(db: VaultDatabase): AccountDao = db.accountDao()

        @Provides
        fun provideGroupDao(db: VaultDatabase): GroupDao = db.groupDao()

        @Provides
        @Singleton
        fun provideSettingsDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher io: CoroutineDispatcher,
        ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = CoroutineScope(SupervisorJob() + io),
            produceFile = { context.preferencesDataStoreFile("settings") },
        )

        @Provides
        fun provideClock(): EpochClock = EpochClock.System

        @Provides
        @IoDispatcher
        fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

        @Provides
        @DefaultDispatcher
        fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

        @Provides
        @Singleton
        @ApplicationScope
        fun provideApplicationScope(@DefaultDispatcher dispatcher: CoroutineDispatcher): CoroutineScope =
            CoroutineScope(SupervisorJob() + dispatcher)
    }
}
