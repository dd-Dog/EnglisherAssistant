package com.example.audiorepeator.util

import android.media.MediaPlayer
import android.util.Log

object AudioPlaybackManager {
    private const val TAG = "AudioPlaybackManager"
    
    private var currentPlayer: MediaPlayer? = null
    private var currentType: PlaybackType? = null
    private var musicServiceMediaPlayer: MediaPlayer? = null // 直接保存MusicService的MediaPlayer引用
    private var musicServiceInstance: Any? = null // 保存MusicService实例引用
    
    enum class PlaybackType {
        MUSIC_SERVICE,  // MusicService播放的音乐
        RECORDING,      // 录音播放
        OTHER           // 其他播放
    }
    
    /**
     * 设置MusicService的MediaPlayer引用
     */
    fun setMusicServicePlayer(player: MediaPlayer?) {
        synchronized(this) {
            Log.i(TAG, "setMusicServicePlayer: ${player != null}")
            musicServiceMediaPlayer = player
        }
    }
    
    /**
     * 设置MusicService实例引用
     */
    fun setMusicServiceInstance(service: Any?) {
        synchronized(this) {
            Log.i(TAG, "setMusicServiceInstance: ${service != null}")
            musicServiceInstance = service
        }
    }
    
    /**
     * 注册一个播放器
     * 如果已有其他播放器在播放，会先停止它
     */
    fun registerPlayer(player: MediaPlayer, type: PlaybackType) {
        synchronized(this) {
            // 使用ERROR级别确保日志可见
            Log.e(TAG, "=== registerPlayer CALLED: type=$type, currentType=$currentType ===")
            Log.i(TAG, "registerPlayer: type=$type, currentType=$currentType")
            
            // 如果注册的是录音，必须先停止MusicService
            if (type == PlaybackType.RECORDING) {
                Log.e(TAG, "=== Registering RECORDING - stopping MusicService ===")
                Log.i(TAG, "Registering RECORDING - stopping MusicService")
                stopMusicServicePlayer()
            }
            
            // 如果注册的是MusicService，必须先停止录音等其他播放
            if (type == PlaybackType.MUSIC_SERVICE) {
                Log.e(TAG, "=== Registering MUSIC_SERVICE - stopping RECORDING/OTHER ===")
                Log.i(TAG, "Registering MUSIC_SERVICE - stopping RECORDING/OTHER")
                stopNonServicePlayback()
            }
            
            // 停止之前的播放器
            if (currentPlayer != null && currentPlayer != player) {
                try {
                    when (currentType) {
                        PlaybackType.MUSIC_SERVICE -> {
                            Log.i(TAG, "Stopping previous MUSIC_SERVICE player")
                            try {
                                val isPlaying = try { currentPlayer?.isPlaying ?: false } catch (e: Exception) { false }
                                if (isPlaying) {
                                    currentPlayer?.pause()
                                }
                                currentPlayer?.stop()
                                Log.i(TAG, "Previous MusicService MediaPlayer stopped")
                            } catch (e: Exception) {
                                Log.e(TAG, "Error stopping MUSIC_SERVICE player", e)
                            }
                        }
                        PlaybackType.RECORDING, PlaybackType.OTHER -> {
                            Log.i(TAG, "Stopping previous RECORDING/OTHER player")
                            try {
                                val isPlaying = try { currentPlayer?.isPlaying ?: false } catch (e: Exception) { false }
                                if (isPlaying) {
                                    currentPlayer?.stop()
                                }
                                currentPlayer?.release()
                            } catch (e: Exception) {
                                Log.e(TAG, "Error stopping RECORDING/OTHER player", e)
                            }
                        }
                        null -> {}
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error stopping previous player", e)
                }
            }
            
            currentPlayer = player
            currentType = type
            
            if (type == PlaybackType.MUSIC_SERVICE) {
                musicServiceMediaPlayer = player
            }
            
            try {
                val isPlaying = try { player.isPlaying } catch (e: Exception) { false }
                Log.i(TAG, "Player registered: type=$type, isPlaying=$isPlaying")
            } catch (e: Exception) {
                Log.i(TAG, "Player registered: type=$type, isPlaying=unknown")
            }
        }
    }
    
    /**
     * 直接停止MusicService的MediaPlayer
     */
    private fun stopMusicServicePlayer() {
        try {
            Log.e(TAG, "=== stopMusicServicePlayer CALLED ===")
            Log.i(TAG, "stopMusicServicePlayer: musicServiceMediaPlayer=${musicServiceMediaPlayer != null}, musicServiceInstance=${musicServiceInstance != null}, currentType=$currentType, currentPlayer=${currentPlayer != null}")
            
            // 首先通过MusicService实例调用stop方法
            musicServiceInstance?.let { service ->
                try {
                    val stopMethod = service.javaClass.getMethod("stop")
                    stopMethod.invoke(service)
                    Log.i(TAG, "MusicService.stop() called via reflection")
                } catch (e: Exception) {
                    Log.e(TAG, "Error calling MusicService.stop() via reflection", e)
                }
            }
            
            // 先停止当前注册的MusicService播放器
            if (currentType == PlaybackType.MUSIC_SERVICE && currentPlayer != null) {
                try {
                    val player = currentPlayer!!
                    // 先移除completion listener，防止触发playNext
                    try {
                        player.setOnCompletionListener(null)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error removing completion listener", e)
                    }
                    // 强制停止，无论当前状态
                    try {
                        val isPlaying = try { player.isPlaying } catch (e: Exception) { false }
                        if (isPlaying) {
                            player.pause()
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error pausing player", e)
                    }
                    try {
                        player.stop()
                        Log.i(TAG, "Current MusicService player stopped")
                    } catch (e: Exception) {
                        Log.e(TAG, "Error stopping player", e)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error stopping current MusicService player", e)
                }
            }
            
            // 再停止保存的MusicService MediaPlayer引用
            musicServiceMediaPlayer?.let { player ->
                try {
                    // 先移除completion listener，防止触发playNext
                    try {
                        player.setOnCompletionListener(null)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error removing completion listener from saved player", e)
                    }
                    // 强制停止，无论当前状态
                    try {
                        val isPlaying = try { player.isPlaying } catch (e: Exception) { false }
                        if (isPlaying) {
                            player.pause()
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error pausing saved player", e)
                    }
                    try {
                        player.stop()
                        Log.i(TAG, "Saved MusicService MediaPlayer stopped")
                    } catch (e: Exception) {
                        Log.e(TAG, "Error stopping saved player", e)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error stopping saved MusicService MediaPlayer", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in stopMusicServicePlayer", e)
        }
    }
    
    /**
     * 取消注册播放器
     */
    fun unregisterPlayer(player: MediaPlayer) {
        synchronized(this) {
            Log.i(TAG, "unregisterPlayer: currentPlayer=${currentPlayer == player}, type=$currentType")
            if (currentPlayer == player) {
                currentPlayer = null
                currentType = null
                if (musicServiceMediaPlayer == player) {
                    musicServiceMediaPlayer = null
                }
            }
        }
    }
    
    /**
     * 停止所有非MusicService的播放
     */
    fun stopNonServicePlayback() {
        synchronized(this) {
            Log.i(TAG, "stopNonServicePlayback: currentType=$currentType")
            if (currentType != null && currentType != PlaybackType.MUSIC_SERVICE) {
                try {
                    currentPlayer?.let {
                        try {
                            val isPlaying = try { it.isPlaying } catch (e: Exception) { false }
                            Log.i(TAG, "Stopping non-service playback: isPlaying=$isPlaying")
                            if (isPlaying) {
                                it.stop()
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error checking/stopping playback", e)
                        }
                        try {
                            it.release()
                        } catch (e: Exception) {
                            Log.e(TAG, "Error releasing player", e)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error stopping non-service playback", e)
                }
                currentPlayer = null
                currentType = null
            }
        }
    }
    
    /**
     * 停止MusicService播放
     */
    fun stopMusicService() {
        synchronized(this) {
            Log.i(TAG, "stopMusicService called")
            stopMusicServicePlayer()
            if (currentType == PlaybackType.MUSIC_SERVICE) {
                currentPlayer = null
                currentType = null
            }
        }
    }
    
    /**
     * 检查是否有其他播放器在播放（除了MusicService）
     */
    fun hasOtherPlayback(): Boolean {
        synchronized(this) {
            return currentType != null && 
                   currentType != PlaybackType.MUSIC_SERVICE && 
                   try { currentPlayer?.isPlaying ?: false } catch (e: Exception) { false }
        }
    }
}
