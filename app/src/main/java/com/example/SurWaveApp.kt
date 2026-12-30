package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.SurWaveDatabase
import com.example.data.local.UserPreferences
import com.example.data.repository.MusicRepository
import com.example.util.CrashReporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class SurWaveApp : Application(), ImageLoaderFactory {

    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: MusicRepository
        private set

    override fun onCreate() {
        com.example.util.StartupProfiler.markAppStart()
        super.onCreate()
        CrashReporter.install(this)
        val database = SurWaveDatabase.getInstance(this)
        val preferences = UserPreferences(this)
        repository = MusicRepository(this, database.musicDao(), preferences, appScope)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}
