package com.example.audiorepeator.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.IBinder
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.audiorepeator.R
import com.example.audiorepeator.adapter.LyricsAdapter
import com.example.audiorepeator.databinding.ActivityPlayerBinding
import com.example.audiorepeator.model.Note
import com.example.audiorepeator.model.Recording
import com.example.audiorepeator.model.Song
import com.example.audiorepeator.service.MusicService
import com.example.audiorepeator.util.AudioPlaybackManager
import com.example.audiorepeator.util.LyricLine
import com.example.audiorepeator.util.LyricsParser
import com.example.audiorepeator.util.PreferencesManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class PlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private lateinit var prefsManager: PreferencesManager
    private lateinit var lyricsAdapter: LyricsAdapter
    
    private var musicService: MusicService? = null
    private var serviceBound = false
    private var lyrics: List<LyricLine> = emptyList()
    private var isUserSeeking = false

    // 录音相关
    private var mediaRecorder: MediaRecorder? = null
    private var isRecording = false
    private var currentRecordingPath: String? = null
    private var recordingStartTime: Long = 0
    private var recordingStartPosition: Long = 0L  // 录音时音频文件的位置
    private var lastRecording: Recording? = null
    
    // 录音播放相关
    private var recordingPlayer: MediaPlayer? = null
    private var isPlayingRecording = false
    private var savedMusicPosition: Long = 0L  // 保存音乐播放位置，用于在停止录音后恢复播放

    companion object {
        private const val REQUEST_RECORD_AUDIO_PERMISSION = 200
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MusicService.MusicBinder
            musicService = binder.getService()
            serviceBound = true
            setupServiceCallbacks()
            updateUI()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            musicService = null
            serviceBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefsManager = PreferencesManager(this)
        setupUI()
        bindMusicService()
    }

    private fun setupUI() {
        // 返回按钮
        binding.btnBack.setOnClickListener { finish() }

        // 设置按钮（快进快退时长）
        binding.btnSettings.setOnClickListener {
            showSkipDurationDialog()
        }

        // 笔记按钮
        binding.btnNote.setOnClickListener {
            showNoteDialog()
        }

        lyricsAdapter = LyricsAdapter()
        binding.recyclerLyrics.apply {
            layoutManager = LinearLayoutManager(this@PlayerActivity)
            adapter = lyricsAdapter
        }

        // 播放控制
        binding.btnPlayPause.setOnClickListener {
            android.util.Log.e("PlayerActivity", "=== btnPlayPause clicked ===")
            android.util.Log.i("PlayerActivity", "btnPlayPause: isPlayingRecording=$isPlayingRecording")
            // 如果正在播放录音，先停止录音并保存音乐播放位置
            if (isPlayingRecording) {
                android.util.Log.i("PlayerActivity", "Stopping recording before playing music")
                // 保存当前音乐播放位置（如果有的话）
                savedMusicPosition = musicService?.getCurrentPosition() ?: 0L
                stopPlayingRecording()
            }
            android.util.Log.i("PlayerActivity", "Calling musicService?.togglePlayPause()")
            val wasPlaying = musicService?.isPlaying() == true
            
            // 如果有保存的位置，且之前是暂停状态，使用playSong直接播放到指定位置
            if (savedMusicPosition > 0 && !wasPlaying) {
                val position = savedMusicPosition
                savedMusicPosition = 0L  // 重置保存的位置
                // 如果有当前歌曲，直接播放到指定位置
                musicService?.getCurrentSong()?.let {
                    musicService?.playSong(it, position)
                } ?: run {
                    // 如果没有当前歌曲，先正常播放，然后跳转
                    musicService?.togglePlayPause()
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        musicService?.seekTo(position)
                    }, 100)
                }
            } else {
                musicService?.togglePlayPause()
                // 如果之前是暂停状态，现在应该开始播放，确保播放启动
                if (!wasPlaying && musicService?.isPlaying() == false) {
                    // 如果togglePlayPause没有启动播放，可能是没有当前歌曲，尝试播放当前歌曲
                    musicService?.getCurrentSong()?.let {
                        musicService?.playSong(it)
                    }
                }
            }
        }

        binding.btnPrevious.setOnClickListener {
            musicService?.playPrevious()
        }

        binding.btnNext.setOnClickListener {
            musicService?.playNext()
        }

        binding.btnRewind.setOnClickListener {
            musicService?.rewind()
        }

        binding.btnFastForward.setOnClickListener {
            musicService?.fastForward()
        }

        // 进度条 - 拖动释放后自动播放
        binding.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    binding.tvCurrentTime.text = formatTime(progress.toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = false
                musicService?.seekTo(seekBar?.progress?.toLong() ?: 0)
                // 拖动释放后自动播放
                if (musicService?.isPlaying() == false) {
                    // 如果正在播放录音，先停止录音
                    if (isPlayingRecording) {
                        stopPlayingRecording()
                    }
                    musicService?.togglePlayPause()
                }
            }
        })

        // 播放速度
        binding.btnSpeed.setOnClickListener {
            showSpeedDialog()
        }

        // 复读功能
        binding.btnRepeatStart.setOnClickListener {
            musicService?.setRepeatStart()
            updateRepeatUI()
            Toast.makeText(this, "已设置复读起点", Toast.LENGTH_SHORT).show()
        }

        binding.btnRepeatEnd.setOnClickListener {
            musicService?.setRepeatEnd()
            updateRepeatUI()
            Toast.makeText(this, "已设置复读终点", Toast.LENGTH_SHORT).show()
        }

        binding.btnRepeatClear.setOnClickListener {
            musicService?.clearRepeatSection()
            updateRepeatUI()
            Toast.makeText(this, "已清除复读区间", Toast.LENGTH_SHORT).show()
        }

        // 跟读录音按钮
        binding.btnRecord.setOnClickListener {
            if (isRecording) {
                stopRecording()
            } else {
                startRecording()
            }
        }

        // 播放录音按钮 - 只播放自己的录音
        binding.btnPlayRecording.setOnClickListener {
            if (isPlayingRecording) {
                stopPlayingRecording()
            } else {
                playRecording()
            }
        }

        updateSpeedText()
    }

    private fun showSkipDurationDialog() {
        val durations = arrayOf("3秒", "5秒", "10秒", "15秒", "30秒")
        val durationValues = longArrayOf(3000L, 5000L, 10000L, 15000L, 30000L)
        
        val currentDuration = prefsManager.getSkipDuration()
        val currentIndex = durationValues.indexOfFirst { it == currentDuration }.takeIf { it >= 0 } ?: 1

        AlertDialog.Builder(this)
            .setTitle("快进/快退时长")
            .setSingleChoiceItems(durations, currentIndex) { dialog, which ->
                val duration = durationValues[which]
                prefsManager.setSkipDuration(duration)
                musicService?.setSkipDuration(duration)
                Toast.makeText(this, "已设置为${durations[which]}", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showNoteDialog() {
        val currentPosition = musicService?.getCurrentPosition() ?: 0L
        val currentSong = musicService?.getCurrentSong()
        
        if (currentSong == null) {
            Toast.makeText(this, "请先播放音频", Toast.LENGTH_SHORT).show()
            return
        }

        val editText = EditText(this).apply {
            hint = "输入笔记内容..."
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            setPadding(48, 32, 48, 32)
        }

        AlertDialog.Builder(this)
            .setTitle("添加笔记 (${formatTime(currentPosition)})")
            .setView(editText)
            .setPositiveButton("保存") { _, _ ->
                val content = editText.text.toString().trim()
                if (content.isNotEmpty()) {
                    val note = Note(
                        id = System.currentTimeMillis(),
                        content = content,
                        audioPath = currentSong.path,
                        audioTitle = currentSong.title,
                        timePosition = currentPosition,
                        createdAt = System.currentTimeMillis()
                    )
                    prefsManager.addNote(note)
                    Toast.makeText(this, "笔记已保存", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun startRecording() {
        if (!checkRecordPermission()) {
            requestRecordPermission()
            return
        }

        val currentSong = musicService?.getCurrentSong()
        if (currentSong == null) {
            Toast.makeText(this, "请先播放音频", Toast.LENGTH_SHORT).show()
            return
        }

        // 记录当前播放位置
        val currentPosition = musicService?.getCurrentPosition() ?: 0L
        recordingStartPosition = currentPosition

        // 暂停当前播放
        if (musicService?.isPlaying() == true) {
            // 如果正在播放录音，先停止录音
            if (isPlayingRecording) {
                stopPlayingRecording()
            }
            musicService?.togglePlayPause()
        }

        try {
            val timeFormat = SimpleDateFormat("MMdd_HHmmss", Locale.getDefault())
            val timestamp = timeFormat.format(Date())
            val songName = currentSong.title.replace(Regex("[^a-zA-Z0-9\\u4e00-\\u9fa5]"), "_")
            val fileName = "${songName}_${timestamp}.m4a"
            
            val recordingsDir = File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), "recordings")
            if (!recordingsDir.exists()) {
                recordingsDir.mkdirs()
            }
            currentRecordingPath = File(recordingsDir, fileName).absolutePath

            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            
            mediaRecorder?.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(currentRecordingPath)
                prepare()
                start()
            }

            isRecording = true
            recordingStartTime = System.currentTimeMillis()
            updateRecordingUI()
            Toast.makeText(this, "开始录音...", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "录音启动失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopRecording() {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            isRecording = false

            val duration = System.currentTimeMillis() - recordingStartTime
            val currentSong = musicService?.getCurrentSong()
            
            if (currentRecordingPath != null && currentSong != null) {
                lastRecording = Recording(
                    id = System.currentTimeMillis(),
                    fileName = File(currentRecordingPath!!).name,
                    filePath = currentRecordingPath!!,
                    sourceSongTitle = currentSong.title,
                    sourceSongPath = currentSong.path,
                    duration = duration,
                    createdAt = System.currentTimeMillis(),
                    sourcePosition = recordingStartPosition
                )
                prefsManager.addRecording(lastRecording!!)
                Toast.makeText(this, "录音已保存", Toast.LENGTH_SHORT).show()
            }

            updateRecordingUI()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "停止录音失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateRecordingUI() {
        if (isRecording) {
            binding.btnRecord.text = "停止"
            binding.btnRecord.setIconResource(R.drawable.ic_stop)
            binding.btnRecord.setTextColor(ContextCompat.getColor(this, R.color.colorError))
            binding.btnRecord.setIconTintResource(R.color.colorError)
            binding.btnRecord.setStrokeColorResource(R.color.colorError)
        } else {
            binding.btnRecord.text = "跟读"
            binding.btnRecord.setIconResource(R.drawable.ic_mic)
            binding.btnRecord.setTextColor(ContextCompat.getColor(this, R.color.colorPrimary))
            binding.btnRecord.setIconTintResource(R.color.colorPrimary)
            binding.btnRecord.setStrokeColorResource(R.color.colorPrimary)
        }

        // 显示/隐藏播放录音按钮
        if (lastRecording != null && !isRecording) {
            binding.btnPlayRecording.visibility = View.VISIBLE
        }
    }


    private fun playRecording() {
        android.util.Log.e("PlayerActivity", "=== playRecording CALLED ===")
        lastRecording?.let { recording ->
            try {
                android.util.Log.i("PlayerActivity", "playRecording: recording exists, stopping current playback")
                // 先停止当前录音播放（如果正在播放）
                stopPlayingRecording()
                
                // 保存当前音乐播放位置（如果正在播放音乐）
                if (musicService?.isPlaying() == true) {
                    savedMusicPosition = musicService?.getCurrentPosition() ?: 0L
                    android.util.Log.i("PlayerActivity", "Saved music position: $savedMusicPosition")
                }
                
                android.util.Log.i("PlayerActivity", "Stopping MusicService")
                // 停止MusicService播放
                AudioPlaybackManager.stopMusicService()
                musicService?.stop()
                
                // 停止其他播放（录音等）
                AudioPlaybackManager.stopNonServicePlayback()
                android.util.Log.i("PlayerActivity", "Starting new recording playback")
                
                recordingPlayer?.release()
                recordingPlayer = MediaPlayer().apply {
                    setDataSource(recording.filePath)
                    prepare()
                    start()
                    setOnCompletionListener {
                        stopPlayingRecording()
                    }
                }
                AudioPlaybackManager.registerPlayer(recordingPlayer!!, AudioPlaybackManager.PlaybackType.RECORDING)
                isPlayingRecording = true
                binding.btnPlayRecording.text = "停止播放"
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this, "播放失败: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        } ?: run {
            Toast.makeText(this, "暂无录音", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopPlayingRecording() {
        recordingPlayer?.let {
            try {
                AudioPlaybackManager.unregisterPlayer(it)
                try {
                    val isPlaying = try { it.isPlaying } catch (e: Exception) { false }
                    if (isPlaying) {
                        it.stop()
                    }
                } catch (e: Exception) {
                    // MediaPlayer可能已被释放，忽略错误
                }
                try {
                    it.release()
                } catch (e: Exception) {
                    // 忽略释放错误
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        recordingPlayer = null
        isPlayingRecording = false
        binding.btnPlayRecording.text = "播放录音"
    }

    private fun checkRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestRecordPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.RECORD_AUDIO),
            REQUEST_RECORD_AUDIO_PERMISSION
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_RECORD_AUDIO_PERMISSION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startRecording()
            } else {
                Toast.makeText(this, "需要录音权限才能使用跟读功能", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupServiceCallbacks() {
        musicService?.setProgressCallback { current, duration ->
            runOnUiThread {
                if (!isUserSeeking) {
                    binding.seekBar.max = duration.toInt()
                    binding.seekBar.progress = current.toInt()
                    binding.tvCurrentTime.text = formatTime(current)
                    binding.tvTotalTime.text = formatTime(duration)
                    
                    updateLyricsHighlight(current)
                    updateRepeatProgress(current, duration)
                }
            }
        }

        musicService?.setStateCallback { isPlaying ->
            runOnUiThread {
                binding.btnPlayPause.setImageResource(
                    if (isPlaying) R.drawable.ic_pause_large else R.drawable.ic_play_large
                )
            }
        }

        musicService?.setSongChangeCallback { song ->
            runOnUiThread {
                updateSongInfo(song)
                loadLyrics(song)
                // 切歌时重置录音状态（但不清除lastRecording，因为用户可能还想播放之前的录音）
                // lastRecording = null  // 注释掉，保留录音以便用户可以继续播放
                // binding.btnPlayRecording.visibility = View.GONE  // 注释掉，保持按钮可见
                // 如果正在播放录音，停止录音
                if (isPlayingRecording) {
                    stopPlayingRecording()
                }
            }
        }
    }

    private fun updateUI() {
        musicService?.let { service ->
            val song = service.getCurrentSong()
            updateSongInfo(song)
            loadLyrics(song)
            
            binding.btnPlayPause.setImageResource(
                if (service.isPlaying()) R.drawable.ic_pause_large else R.drawable.ic_play_large
            )
            
            updateRepeatUI()
        }
    }

    private fun updateSongInfo(song: Song?) {
        song?.let {
            binding.tvTitle.text = it.title
            binding.tvArtist.text = it.artist
            binding.tvAlbum.text = it.album
        }
    }

    private fun loadLyrics(song: Song?) {
        song?.let {
            val lrcPath = LyricsParser.findLrcFile(it.path)
            if (lrcPath != null) {
                lyrics = LyricsParser.parseLrcFile(lrcPath)
                lyricsAdapter.submitList(lyrics)
                binding.recyclerLyrics.visibility = View.VISIBLE
                binding.tvNoLyrics.visibility = View.GONE
            } else {
                lyrics = emptyList()
                lyricsAdapter.submitList(emptyList())
                binding.recyclerLyrics.visibility = View.GONE
                binding.tvNoLyrics.visibility = View.VISIBLE
            }
        }
    }

    private fun updateLyricsHighlight(currentTime: Long) {
        if (lyrics.isNotEmpty()) {
            val index = LyricsParser.getCurrentLyricIndex(lyrics, currentTime)
            if (index >= 0) {
                lyricsAdapter.setCurrentIndex(index)
                binding.recyclerLyrics.smoothScrollToPosition(index)
            }
        }
    }

    private fun updateRepeatUI() {
        musicService?.getRepeatSection()?.let { section ->
            if (section.isEnabled) {
                binding.repeatIndicator.visibility = View.VISIBLE
                binding.tvRepeatRange.text = "${formatTime(section.startPosition)} - ${formatTime(section.endPosition)}"
            } else {
                binding.repeatIndicator.visibility = View.GONE
            }
        }
    }

    private fun updateRepeatProgress(current: Long, duration: Long) {
        // 可扩展：显示复读区间可视化
    }

    private fun showSpeedDialog() {
        val speeds = arrayOf("0.5x", "0.75x", "1.0x", "1.25x", "1.5x", "1.75x", "2.0x")
        val speedValues = floatArrayOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        
        val currentSpeed = musicService?.getPlaybackSpeed() ?: 1.0f
        val currentIndex = speedValues.indexOfFirst { it == currentSpeed }.takeIf { it >= 0 } ?: 2

        AlertDialog.Builder(this)
            .setTitle("播放速度")
            .setSingleChoiceItems(speeds, currentIndex) { dialog, which ->
                val speed = speedValues[which]
                musicService?.setPlaybackSpeed(speed)
                prefsManager.setPlaybackSpeed(speed)
                updateSpeedText()
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun updateSpeedText() {
        val speed = musicService?.getPlaybackSpeed() ?: prefsManager.getPlaybackSpeed()
        binding.btnSpeed.text = "${speed}x"
    }

    private fun formatTime(millis: Long): String {
        val minutes = millis / 1000 / 60
        val seconds = (millis / 1000) % 60
        return String.format("%d:%02d", minutes, seconds)
    }

    private fun bindMusicService() {
        val intent = Intent(this, MusicService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isRecording) {
            stopRecording()
        }
        stopPlayingRecording()
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
    }
}
