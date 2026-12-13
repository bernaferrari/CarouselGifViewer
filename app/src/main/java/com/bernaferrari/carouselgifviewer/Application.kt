package com.bernaferrari.carouselgifviewer

import android.app.Application
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.bernaferrari.carouselgifviewer.ui.components.VideoPlayerPool
import com.orhanobut.logger.AndroidLogAdapter
import com.orhanobut.logger.Logger
import dagger.hilt.android.HiltAndroidApp
import java.io.File

/**
 * Application class with Hilt dependency injection and Media3 cache configuration
 */
@UnstableApi
@HiltAndroidApp
class CarouselGifViewerApplication : Application() {
    
    companion object {
        @Volatile
        private var cacheInstance: Cache? = null
        
        fun getCache(context: Application): Cache {
            return cacheInstance ?: synchronized(this) {
                cacheInstance ?: SimpleCache(
                    File(context.cacheDir, "Media3Cache"),
                    LeastRecentlyUsedCacheEvictor(50 * 1024 * 1024L), // 50MB cache
                    StandaloneDatabaseProvider(context)
                ).also { cacheInstance = it }
            }
        }
    }
    
    override fun onCreate() {
        super.onCreate()

        Logger.addLogAdapter(object : AndroidLogAdapter() {
            override fun isLoggable(priority: Int, tag: String?): Boolean {
                return BuildConfig.DEBUG
            }
        })

        // Initialize cache early
        getCache(this)
    }

    override fun onTerminate() {
        super.onTerminate()
        cacheInstance?.release()
        // Clean up player pool
        try {
            VideoPlayerPool.getInstance(this).release()
        } catch (e: Exception) {
            // Pool might not be initialized
        }
    }
}
