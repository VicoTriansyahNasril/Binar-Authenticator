package dev.binar.authenticator

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.binar.authenticator.lock.AppLockController
import javax.inject.Inject

@HiltAndroidApp
class BinarApplication : Application() {

    @Inject
    lateinit var appLock: AppLockController

    override fun onCreate() {
        super.onCreate()
        appLock.start()
    }
}
