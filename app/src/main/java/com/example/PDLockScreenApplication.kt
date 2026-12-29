package com.example

import android.app.Application
import com.example.data.depth.DepthSegmentationEngine
import com.example.data.preferences.LockScreenPreferencesRepository
import com.example.data.security.AuthCredentialVault
import com.example.data.wallpaper.WallpaperRepository
import com.example.system.SystemStatusMonitor

class AppContainer(application: Application) {
    val preferencesRepository = LockScreenPreferencesRepository(application)
    val wallpaperRepository = WallpaperRepository(application, preferencesRepository)
    val depthSegmentationEngine = DepthSegmentationEngine(application, wallpaperRepository)
    val authCredentialVault = AuthCredentialVault(application)
    val systemStatusMonitor = SystemStatusMonitor(application)
}

class PDLockScreenApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
