package com.example.audiorepeator.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.MediaPlayer
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.audiorepeator.R
import com.example.audiorepeator.model.RepeatSection
import com.example.audiorepeator.model.Song
import com.example.audiorepeator.ui.MainActivity
import com.example.audiorepeator.util.AudioPlaybackManager

class MusicService : Service() {

    private val binder = MusicBinder()
    private var mediaPlayer: MediaPlayer? = null
    private var currentSong: Song? = null
    private var playlist: MutableList<Song> = mutableListOf()
    private var currentIndex = 0
    private var playbackSpeed = 1.0f
    private val repeatSection = RepeatSection()
    private var skipDuration = 5000L // 默认5秒
    
    private val handler = Handler(Looper.getMainLooper())
    private var progressCallback: ((Long, Long) -> Unit)? = null
    private var stateCallback: ((Boolean) -> Unit)? = null
    private var songChangeCallback: ((Song?) -> Unit)? = null

    inner class MusicBinder : Binder() {
        fun getService(): MusicService = this@MusicService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_NEXT -> playNext()
            ACTION_PREV -> playPrevious()
        }
        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Music Playback",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(currentSong?.title ?: "音乐播放器")
            .setContentText(currentSong?.artist ?: "")
            .setSmallIcon(R.drawable.ic_music_note)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    fun setPlaylist(songs: List<Song>, startIndex: Int = 0) {
        playlist.clear()
        playlist.addAll(songs)
        currentIndex = startIndex
        if (playlist.isNotEmpty()) {
            playSong(playlist[currentIndex])
        }
    }

    fun playSong(song: Song, startPosition: Long = 0L) {
        android.util.Log.d("MusicService", "playSong called: ${song.title}, startPosition=$startPosition")
        // 停止其他播放（录音等）
        AudioPlaybackManager.stopNonServicePlayback()
        
        mediaPlayer?.let { oldPlayer ->
            android.util.Log.d("MusicService", "Releasing old MediaPlayer")
            AudioPlaybackManager.unregisterPlayer(oldPlayer)
            oldPlayer.release()
        }
        currentSong = song
        
        mediaPlayer = MediaPlayer().apply {
            setDataSource(song.path)
            prepare()
            setOnCompletionListener {
                if (repeatSection.isValid()) {
                    seekTo(repeatSection.startPosition.toInt())
                    start()
                } else {
                    playNext()
                }
            }
            // 如果有指定位置，先跳转到该位置
            if (startPosition > 0) {
                seekTo(startPosition.toInt())
            }
            start()
            android.util.Log.d("MusicService", "MediaPlayer started: isPlaying=$isPlaying")
        }
        
        // 注册到AudioPlaybackManager
        mediaPlayer?.let {
            AudioPlaybackManager.setMusicServicePlayer(it)
            AudioPlaybackManager.registerPlayer(it, AudioPlaybackManager.PlaybackType.MUSIC_SERVICE)
            android.util.Log.i("MusicService", "MediaPlayer registered to AudioPlaybackManager, isPlaying=${it.isPlaying}")
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            mediaPlayer?.playbackParams = mediaPlayer?.playbackParams?.setSpeed(playbackSpeed)!!
        }
        
        startForeground(NOTIFICATION_ID, createNotification())
        startProgressUpdate()
        stateCallback?.invoke(true)
        songChangeCallback?.invoke(song)
    }

    fun togglePlayPause() {
        android.util.Log.e("MusicService", "=== togglePlayPause CALLED ===")
        // 如果从暂停状态恢复播放，先停止其他播放（录音等）
        mediaPlayer?.let {
            val wasPlaying = try { it.isPlaying } catch (e: Exception) { false }
            android.util.Log.i("MusicService", "togglePlayPause: wasPlaying=$wasPlaying")
            if (!wasPlaying) {
                // 从暂停状态恢复播放，先停止其他播放
                android.util.Log.i("MusicService", "Resuming playback - stopping other playback")
                AudioPlaybackManager.stopNonServicePlayback()
            }
            if (wasPlaying) {
                android.util.Log.i("MusicService", "Pausing playback")
                it.pause()
                stateCallback?.invoke(false)
            } else {
                android.util.Log.i("MusicService", "Starting playback")
                it.start()
                stateCallback?.invoke(true)
            }
        } ?: run {
            android.util.Log.w("MusicService", "togglePlayPause: mediaPlayer is null")
        }
    }
    
    fun stop() {
        android.util.Log.i("MusicService", "stop() called")
        mediaPlayer?.let { player ->
            try {
                // 先移除completion listener，防止触发playNext
                try {
                    player.setOnCompletionListener(null)
                } catch (e: Exception) {
                    android.util.Log.e("MusicService", "Error removing completion listener", e)
                }
                // 强制停止，无论当前状态
                try {
                    val isPlaying = try { player.isPlaying } catch (e: Exception) { false }
                    android.util.Log.i("MusicService", "MediaPlayer isPlaying=$isPlaying")
                    if (isPlaying) {
                        player.pause()
                    }
                } catch (e: Exception) {
                    android.util.Log.e("MusicService", "Error pausing MediaPlayer", e)
                }
                try {
                    player.stop()
                    android.util.Log.i("MusicService", "MediaPlayer stopped")
                } catch (e: Exception) {
                    android.util.Log.e("MusicService", "Error stopping MediaPlayer", e)
                }
                // 取消注册
                AudioPlaybackManager.unregisterPlayer(player)
                AudioPlaybackManager.setMusicServicePlayer(null)
                // 停止进度更新
                handler.removeCallbacksAndMessages(null)
                android.util.Log.i("MusicService", "MediaPlayer unregistered and callbacks removed")
            } catch (e: Exception) {
                android.util.Log.e("MusicService", "Error in stop()", e)
            }
            stateCallback?.invoke(false)
        } ?: run {
            android.util.Log.i("MusicService", "stop() called but mediaPlayer is null")
        }
    }

    fun isPlaying(): Boolean = mediaPlayer?.isPlaying == true

    fun playNext() {
        if (playlist.isNotEmpty()) {
            currentIndex = (currentIndex + 1) % playlist.size
            playSong(playlist[currentIndex])
        }
    }

    fun playPrevious() {
        if (playlist.isNotEmpty()) {
            currentIndex = if (currentIndex > 0) currentIndex - 1 else playlist.size - 1
            playSong(playlist[currentIndex])
        }
    }

    fun seekTo(position: Long) {
        mediaPlayer?.seekTo(position.toInt())
    }

    fun fastForward() {
        mediaPlayer?.let {
            val newPosition = (it.currentPosition + skipDuration).coerceAtMost(it.duration.toLong())
            it.seekTo(newPosition.toInt())
        }
    }

    fun rewind() {
        mediaPlayer?.let {
            val newPosition = (it.currentPosition - skipDuration).coerceAtLeast(0)
            it.seekTo(newPosition.toInt())
        }
    }

    fun setSkipDuration(duration: Long) {
        skipDuration = duration
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackSpeed = speed.coerceIn(0.5f, 2.0f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            mediaPlayer?.let {
                val wasPlaying = it.isPlaying
                it.playbackParams = it.playbackParams.setSpeed(playbackSpeed)
                if (!wasPlaying) it.pause()
            }
        }
    }

    fun getPlaybackSpeed(): Float = playbackSpeed

    // 复读功能
    fun setRepeatStart() {
        mediaPlayer?.let {
            repeatSection.startPosition = it.currentPosition.toLong()
        }
    }

    fun setRepeatEnd() {
        mediaPlayer?.let {
            repeatSection.endPosition = it.currentPosition.toLong()
            repeatSection.isEnabled = true
        }
    }

    fun clearRepeatSection() {
        repeatSection.reset()
    }

    fun getRepeatSection(): RepeatSection = repeatSection

    fun getCurrentPosition(): Long = mediaPlayer?.currentPosition?.toLong() ?: 0L

    fun getDuration(): Long = mediaPlayer?.duration?.toLong() ?: 0L

    fun getCurrentSong(): Song? = currentSong

    fun setProgressCallback(callback: (Long, Long) -> Unit) {
        progressCallback = callback
    }

    fun setStateCallback(callback: (Boolean) -> Unit) {
        stateCallback = callback
    }

    fun setSongChangeCallback(callback: (Song?) -> Unit) {
        songChangeCallback = callback
    }

    private fun startProgressUpdate() {
        handler.post(object : Runnable {
            override fun run() {
                mediaPlayer?.let {
                    val currentPos = it.currentPosition.toLong()
                    progressCallback?.invoke(currentPos, it.duration.toLong())
                    
                    // 复读区间检查
                    if (repeatSection.isValid() && currentPos >= repeatSection.endPosition) {
                        it.seekTo(repeatSection.startPosition.toInt())
                    }
                }
                handler.postDelayed(this, 100)
            }
        })
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        mediaPlayer?.let {
            AudioPlaybackManager.unregisterPlayer(it)
            it.release()
        }
        mediaPlayer = null
    }

    companion object {
        const val CHANNEL_ID = "music_playback_channel"
        const val NOTIFICATION_ID = 1
        const val ACTION_PLAY_PAUSE = "action_play_pause"
        const val ACTION_NEXT = "action_next"
        const val ACTION_PREV = "action_prev"
    }
}

