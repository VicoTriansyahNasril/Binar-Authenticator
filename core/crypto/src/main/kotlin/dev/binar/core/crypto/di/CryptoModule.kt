package dev.binar.core.crypto.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.binar.core.crypto.AndroidKeystoreCipher
import dev.binar.core.crypto.PasswordBackupCipher
import dev.binar.core.crypto.SecretCipher
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CryptoModule {
    @Binds
    abstract fun bindSecretCipher(impl: AndroidKeystoreCipher): SecretCipher

    companion object {
        @Provides
        @Singleton
        fun providePasswordBackupCipher(): PasswordBackupCipher = PasswordBackupCipher()
    }
}
