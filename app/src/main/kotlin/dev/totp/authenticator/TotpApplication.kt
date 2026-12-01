package dev.totp.authenticator

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.totp.authenticator.lock.AppLockController
import javax.inject.Inject

@HiltAndroidApp
class TotpApplication : Application() {

    @Inject
    lateinit var appLock: AppLockController

    override fun onCreate() {
        super.onCreate()
        appLock.start()
    }
}
