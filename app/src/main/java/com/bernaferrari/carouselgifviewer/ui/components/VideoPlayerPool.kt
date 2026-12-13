package com.bernaferrari.carouselgifviewer.ui.components

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.bernaferrari.carouselgifviewer.CarouselGifViewerApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

class VideoPlayerPool private constructor(private val context: Context) {
    
    companion object {
        @Volatile
        private var INSTANCE: VideoPlayerPool? = null
        
        fun getInstance(context: Context): VideoPlayerPool {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: VideoPlayerPool(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
    
    private val playerPool = mutableListOf<ExoPlayer>()
    private val playerStates = ConcurrentHashMap<String, PlayerState>()
    private val maxPoolSize = 6 // Optimized pool size
    
    private val _currentPlayingId = MutableStateFlow<String?>(null)
    val currentPlayingId: StateFlow<String?> = _currentPlayingId
    
    private val _loadingStates = MutableStateFlow<Set<String>>(emptySet())
    val loadingStates: StateFlow<Set<String>> = _loadingStates
    
    private val _errorStates = MutableStateFlow<Set<String>>(emptySet())
    val errorStates: StateFlow<Set<String>> = _errorStates
    
    data class PlayerState(
        val player: ExoPlayer,
        val gifId: String,
        var isReady: Boolean = false,
        var isPreparing: Boolean = false,
        var hasError: Boolean = false,
        var lastAccessed: Long = System.currentTimeMillis()
    )
    
    init {
        repeat(maxPoolSize) {
            playerPool.add(createOptimizedPlayer())
        }
    }
    
    private fun createOptimizedPlayer(): ExoPlayer {
        val cache = CarouselGifViewerApplication.getCache(context.applicationContext as CarouselGifViewerApplication)
        val okHttpClient = OkHttpClient.Builder()
            .addNetworkInterceptor { chain ->
                val request = chain.request()
                val response = chain.proceed(request)
                response.newBuilder()
                    .header("Cache-Control", "max-age=86400, stale-while-revalidate=604800")
                    .build()
            }
            .build()
        
        val httpDataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(httpDataSourceFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        
        val mediaSourceFactory = ProgressiveMediaSource.Factory(cacheDataSourceFactory)
        
        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                playWhenReady = false
                setWakeMode(androidx.media3.common.C.WAKE_MODE_NONE)
            }
    }
    
    fun preparePlayer(gifId: String): ExoPlayer? {
        playerStates[gifId]?.let { state ->
            state.lastAccessed = System.currentTimeMillis()
            if ((state.isReady || state.isPreparing) && !state.hasError) {
                return state.player
            }
        }
        
        val player = getAvailablePlayer() ?: recycleLeastRecentPlayer()
        
        if (player != null) {
            val videoUrl = "https://giant.gfycat.com/$gifId.mp4"
            val mediaItem = MediaItem.fromUri(videoUrl)
            
            val state = PlayerState(player, gifId, isPreparing = true)
            playerStates[gifId] = state
            
            _loadingStates.value = _loadingStates.value + gifId
            _errorStates.value = _errorStates.value - gifId
            
            player.setMediaItem(mediaItem)
            player.prepare()
            
            player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_READY -> {
                            state.isReady = true
                            state.isPreparing = false
                            state.hasError = false
                            _loadingStates.value = _loadingStates.value - gifId
                            _errorStates.value = _errorStates.value - gifId
                            player.removeListener(this)
                        }
                        Player.STATE_IDLE, Player.STATE_ENDED -> {
                            state.isPreparing = false
                            _loadingStates.value = _loadingStates.value - gifId
                        }
                    }
                }
                
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    state.isPreparing = false
                    state.hasError = true
                    _loadingStates.value = _loadingStates.value - gifId
                    _errorStates.value = _errorStates.value + gifId
                    player.removeListener(this)
                }
            })
        }
        
        return player
    }
    
    fun playVideo(gifId: String) {
        playerStates.values.forEach { state ->
            if (state.gifId != gifId && !state.hasError) {
                state.player.pause()
            }
        }
        
        playerStates[gifId]?.let { state ->
            if (state.isReady && !state.hasError) {
                state.player.seekTo(0)
                state.player.play()
                state.lastAccessed = System.currentTimeMillis()
                _currentPlayingId.value = gifId
            }
        }
    }
    
    fun pauseAll() {
        playerStates.values.forEach { 
            if (!it.hasError) {
                it.player.pause() 
            }
        }
        _currentPlayingId.value = null
    }
    
    fun getPlayer(gifId: String): ExoPlayer? = playerStates[gifId]?.takeIf { !it.hasError }?.player
    
    fun isReady(gifId: String): Boolean = playerStates[gifId]?.let { !it.hasError && it.isReady } == true
    
    fun isLoading(gifId: String): Boolean = _loadingStates.value.contains(gifId)
    
    fun hasError(gifId: String): Boolean = _errorStates.value.contains(gifId)
    
    fun retryVideo(gifId: String) {
        playerStates.remove(gifId)
        _errorStates.value = _errorStates.value - gifId
        _loadingStates.value = _loadingStates.value - gifId
        preparePlayer(gifId)
    }
    
    private fun getAvailablePlayer(): ExoPlayer? {
        return playerPool.find { player ->
            playerStates.values.none { it.player == player }
        }
    }
    
    private fun recycleLeastRecentPlayer(): ExoPlayer? {
        if (playerStates.isEmpty()) return playerPool.firstOrNull()
        
        val currentlyPlaying = _currentPlayingId.value
        val playerToRecycle = playerStates.entries
            .filter { it.key != currentlyPlaying }
            .minByOrNull { it.value.lastAccessed }
        
        return playerToRecycle?.let { entry ->
            playerStates.remove(entry.key)
            _loadingStates.value = _loadingStates.value - entry.key
            _errorStates.value = _errorStates.value - entry.key
            entry.value.player.stop()
            entry.value.player.clearMediaItems()
            entry.value.player
        }
    }
    
    fun preloadAround(currentIndex: Int, items: List<String>) {
        val indicesToPreload = listOf(
            currentIndex - 2,
            currentIndex - 1,
            currentIndex,
            currentIndex + 1,
            currentIndex + 2
        ).filter { it in items.indices }
        
        indicesToPreload.forEach { index ->
            val gifId = items[index]
            if (!playerStates.containsKey(gifId)) {
                preparePlayer(gifId)
            }
        }
    }
    
    fun release() {
        playerPool.forEach { 
            it.stop()
            it.release() 
        }
        playerPool.clear()
        playerStates.clear()
        _loadingStates.value = emptySet()
        _errorStates.value = emptySet()
    }
}
