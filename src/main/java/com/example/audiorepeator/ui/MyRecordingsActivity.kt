package com.example.audiorepeator.ui

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.media.MediaPlayer
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.audiorepeator.R
import com.example.audiorepeator.databinding.ActivityMyRecordingsBinding
import com.example.audiorepeator.model.Recording
import com.example.audiorepeator.model.Song
import com.example.audiorepeator.service.MusicService
import com.example.audiorepeator.util.AudioPlaybackManager
import com.example.audiorepeator.util.PreferencesManager
import java.io.File

class MyRecordingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMyRecordingsBinding
    private lateinit var prefsManager: PreferencesManager
    private lateinit var adapter: RecordingAdapter
    
    private var mediaPlayer: MediaPlayer? = null
    private var currentPlayingPosition = -1

    private var musicService: MusicService? = null
    private var serviceBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MusicService.MusicBinder
            musicService = binder.getService()
            serviceBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            musicService = null
            serviceBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        android.util.Log.i("MyRecordingsActivity", "onCreate called")
        Log.d("bianjb", "onCreate")

        Toast.makeText(this, "MyRecordingsActivity created", Toast.LENGTH_SHORT).show()
        binding = ActivityMyRecordingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefsManager = PreferencesManager(this)
        setupUI()
        loadRecordings()
        bindMusicService()
        android.util.Log.i("MyRecordingsActivity", "onCreate completed")
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }

        adapter = RecordingAdapter(
            onItemClick = { recording -> playSourceAudio(recording) },
            onPlayRecordingClick = { recording, position -> playRecording(recording, position) },
            onPlaySourceClick = { recording -> playSourceAudio(recording) },
            onDeleteClick = { recording -> confirmDelete(recording) }
        )
        binding.recyclerRecordings.layoutManager = LinearLayoutManager(this)
        binding.recyclerRecordings.adapter = adapter
    }

    private fun loadRecordings() {
        val recordings = prefsManager.getRecordings()
        adapter.submitList(recordings)
        
        if (recordings.isEmpty()) {
            binding.tvEmpty.visibility = View.VISIBLE
            binding.recyclerRecordings.visibility = View.GONE
        } else {
            binding.tvEmpty.visibility = View.GONE
            binding.recyclerRecordings.visibility = View.VISIBLE
        }
    }

    private fun playRecording(recording: Recording, position: Int) {
        android.util.Log.e("MyRecordingsActivity", "=== playRecording CALLED: position=$position ===")
        android.util.Log.i("MyRecordingsActivity", "playRecording: position=$position, currentPlayingPosition=$currentPlayingPosition")
        
        // 如果点击的是当前正在播放的录音，则停止播放
        if (currentPlayingPosition == position) {
            try {
                mediaPlayer?.let {
                    try {
                        val isPlaying = try { it.isPlaying } catch (e: Exception) { false }
                        if (isPlaying) {
                            it.stop()
                        }
                    } catch (e: Exception) {
                        // MediaPlayer可能已被释放，忽略错误
                    }
                    try {
                        AudioPlaybackManager.unregisterPlayer(it)
                        it.release()
                    } catch (e: Exception) {
                        // 忽略释放错误
                    }
                }
                mediaPlayer = null
                currentPlayingPosition = -1
                adapter.setPlayingPosition(-1)
                return
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        // 先停止当前播放（其他录音）
        try {
            mediaPlayer?.let {
                try {
                    val isPlaying = try { it.isPlaying } catch (e: Exception) { false }
                    if (isPlaying) {
                        it.stop()
                    }
                } catch (e: Exception) {
                    // MediaPlayer可能已被释放，忽略错误
                }
                try {
                    AudioPlaybackManager.unregisterPlayer(it)
                    it.release()
                } catch (e: Exception) {
                    // 忽略释放错误
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        mediaPlayer = null
        
        android.util.Log.e("MyRecordingsActivity", "=== About to stop MusicService ===")
        android.util.Log.i("MyRecordingsActivity", "Before stop: musicService=${musicService != null}, serviceBound=$serviceBound")
        
        // 参考PlayerActivity的实现方式：直接调用AudioPlaybackManager停止MusicService
        AudioPlaybackManager.stopMusicService()
        android.util.Log.i("MyRecordingsActivity", "After AudioPlaybackManager.stopMusicService()")
        
        // 直接停止MusicService（如果已绑定）
        musicService?.stop()
        android.util.Log.i("MyRecordingsActivity", "After musicService?.stop()")
        
        // 停止其他播放（录音等）
        AudioPlaybackManager.stopNonServicePlayback()
        android.util.Log.i("MyRecordingsActivity", "After AudioPlaybackManager.stopNonServicePlayback()")

        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(recording.filePath)
                prepare()
                // 注册到AudioPlaybackManager（这会自动停止MusicService）
                AudioPlaybackManager.registerPlayer(this, AudioPlaybackManager.PlaybackType.RECORDING)
                start()
                setOnCompletionListener {
                    currentPlayingPosition = -1
                    adapter.setPlayingPosition(-1)
                    AudioPlaybackManager.unregisterPlayer(this)
                }
            }
            currentPlayingPosition = position
            adapter.setPlayingPosition(position)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "播放失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun playSourceAudio(recording: Recording) {
        // 停止录音播放
        mediaPlayer?.let {
            try {
                val isPlaying = try { it.isPlaying } catch (e: Exception) { false }
                if (isPlaying) {
                    it.stop()
                }
            } catch (e: Exception) {
                // MediaPlayer可能已被释放，忽略错误
            }
            try {
                AudioPlaybackManager.unregisterPlayer(it)
                it.release()
            } catch (e: Exception) {
                // 忽略释放错误
            }
        }
        mediaPlayer = null
        currentPlayingPosition = -1
        adapter.setPlayingPosition(-1)
        
        val file = File(recording.sourceSongPath)
        if (!file.exists()) {
            Toast.makeText(this, "音频文件不存在", Toast.LENGTH_SHORT).show()
            return
        }

        musicService?.let { service ->
            // 创建Song对象并播放（MusicService.playSong会自动停止其他播放）
            val song = Song(
                id = 0,
                title = recording.sourceSongTitle,
                artist = "",
                album = "",
                path = recording.sourceSongPath,
                duration = 0
            )
            service.playSong(song)
            
            // 如果有记录的位置，跳转到指定位置
            if (recording.sourcePosition > 0) {
                // 延迟一小段时间后跳转到指定位置（等待MediaPlayer准备完成）
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    service.seekTo(recording.sourcePosition)
                }, 300)
            }
            
            // 跳转到播放界面
            startActivity(Intent(this, PlayerActivity::class.java))
            Toast.makeText(this, "正在播放原音频", Toast.LENGTH_SHORT).show()
        } ?: run {
            Toast.makeText(this, "播放服务未就绪", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDelete(recording: Recording) {
        AlertDialog.Builder(this)
            .setTitle("删除录音")
            .setMessage("确定要删除这条录音吗？\n${recording.fileName}")
            .setPositiveButton("删除") { _, _ ->
                // 删除文件
                try {
                    File(recording.filePath).delete()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                // 从列表移除
                prefsManager.removeRecording(recording)
                loadRecordings()
                Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun bindMusicService() {
        val intent = Intent(this, MusicService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.let {
            AudioPlaybackManager.unregisterPlayer(it)
            it.release()
        }
        mediaPlayer = null
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
    }

    inner class RecordingAdapter(
        private val onItemClick: (Recording) -> Unit,
        private val onPlayRecordingClick: (Recording, Int) -> Unit,
        private val onPlaySourceClick: (Recording) -> Unit,
        private val onDeleteClick: (Recording) -> Unit
    ) : RecyclerView.Adapter<RecordingAdapter.ViewHolder>() {

        private var recordings = listOf<Recording>()
        private var playingPosition = -1
        private var openSwipePosition = -1

        fun submitList(list: List<Recording>) {
            recordings = list
            notifyDataSetChanged()
        }

        fun setPlayingPosition(position: Int) {
            val oldPosition = playingPosition
            playingPosition = position
            if (oldPosition >= 0) notifyItemChanged(oldPosition)
            if (position >= 0) notifyItemChanged(position)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_recording, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val recording = recordings[position]
            holder.bind(recording, position)
        }

        override fun getItemCount() = recordings.size

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val contentLayout: View = itemView.findViewById(R.id.contentLayout)
            private val tvIndex: TextView = itemView.findViewById(R.id.tvIndex)
            private val tvFileName: TextView = itemView.findViewById(R.id.tvFileName)
            private val tvSourceSong: TextView = itemView.findViewById(R.id.tvSourceSong)
            private val tvDuration: TextView = itemView.findViewById(R.id.tvDuration)
            private val tvCreatedAt: TextView = itemView.findViewById(R.id.tvCreatedAt)
            private val btnPlayRecording: View = itemView.findViewById(R.id.btnPlayRecording)
            private val btnPlaySource: View = itemView.findViewById(R.id.btnPlaySource)
            private val tvDelete: View = itemView.findViewById(R.id.tvDelete)

            private var startX = 0f
            private var startY = 0f
            private var isSwipeOpen = false
            private var isSwipeHandled = false
            private val swipeWidth = 72f
            private val minSwipeDistance = 20f

            @SuppressLint("ClickableViewAccessibility")
            fun bind(recording: Recording, position: Int) {
                tvIndex.text = "${position + 1}"
                tvFileName.text = recording.fileName
                tvSourceSong.text = "来源: ${recording.sourceSongTitle}"
                tvDuration.text = recording.formatDuration()
                tvCreatedAt.text = recording.formatCreatedAt()

                // 根据全局状态设置swipe状态
                isSwipeOpen = (openSwipePosition == position)
                val density = itemView.context.resources.displayMetrics.density
                val swipeWidthPx = swipeWidth * density
                contentLayout.translationX = if (isSwipeOpen) -swipeWidthPx else 0f
                isSwipeHandled = false

                // 根据播放状态更新播放按钮图标
                val isPlaying = (position == playingPosition)
                if (btnPlayRecording is android.widget.ImageButton) {
                    btnPlayRecording.setImageResource(
                        if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                    )
                }
                
                // 播放录音按钮 - 直接设置点击事件，不拦截触摸
                btnPlayRecording.setOnClickListener { 
                    onPlayRecordingClick(recording, position) 
                }
                // 确保按钮可以接收点击事件
                btnPlayRecording.isClickable = true
                btnPlayRecording.isFocusable = false

                // 播放原音频按钮 - 直接设置点击事件，不拦截触摸
                btnPlaySource.setOnClickListener { 
                    onPlaySourceClick(recording) 
                }
                // 确保按钮可以接收点击事件
                btnPlaySource.isClickable = true
                btnPlaySource.isFocusable = false

                // 点击条目播放原音频
                contentLayout.setOnClickListener {
                    if (!isSwipeOpen) {
                        onItemClick(recording)
                    } else {
                        closeSwipe(position)
                    }
                }

                tvDelete.setOnClickListener {
                    onDeleteClick(recording)
                    closeSwipe(position)
                }

                // 高亮当前播放项
                itemView.setBackgroundColor(
                    if (position == playingPosition) 
                        itemView.context.getColor(R.color.colorPrimaryVeryLight)
                    else 
                        itemView.context.getColor(android.R.color.transparent)
                )

                contentLayout.setOnTouchListener { v, event ->
                    // 检查是否点击在按钮上
                    val x = event.x
                    val y = event.y
                    val btnPlayRecordingBounds = android.graphics.Rect()
                    val btnPlaySourceBounds = android.graphics.Rect()
                    btnPlayRecording.getHitRect(btnPlayRecordingBounds)
                    btnPlaySource.getHitRect(btnPlaySourceBounds)
                    
                    // 如果点击在按钮上，不拦截事件，让按钮处理
                    if (btnPlayRecordingBounds.contains(x.toInt(), y.toInt()) || 
                        btnPlaySourceBounds.contains(x.toInt(), y.toInt())) {
                        return@setOnTouchListener false // 不拦截，让按钮处理
                    }
                    
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.rawX
                            startY = event.rawY
                            isSwipeHandled = false
                            // 关闭其他打开的swipe
                            if (openSwipePosition >= 0 && openSwipePosition != position) {
                                val oldPosition = openSwipePosition
                                openSwipePosition = -1
                                notifyItemChanged(oldPosition)
                                // 更新当前条目的状态
                                isSwipeOpen = false
                                contentLayout.translationX = 0f
                            }
                            // 如果点击的是已打开的swipe，先关闭它
                            if (isSwipeOpen && openSwipePosition == position) {
                                closeSwipe(position)
                                true
                            } else {
                                // 返回true以拦截后续事件，判断是否为滑动
                                true
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val deltaX = event.rawX - startX
                            val deltaY = event.rawY - startY
                            
                            // 判断是否为水平滑动
                            if (kotlin.math.abs(deltaX) > kotlin.math.abs(deltaY) && 
                                kotlin.math.abs(deltaX) > minSwipeDistance) {
                                isSwipeHandled = true
                                
                                if (deltaX < 0) {
                                    // 左滑
                                    val translationX = deltaX.coerceAtLeast(-swipeWidthPx)
                                    contentLayout.translationX = translationX
                                } else {
                                    // 右滑（无论是否打开都可以右滑关闭）
                                    if (isSwipeOpen) {
                                        val translationX = (-swipeWidthPx + deltaX).coerceAtMost(0f)
                                        contentLayout.translationX = translationX
                                    } else {
                                        // 未打开时右滑，保持关闭状态
                                        contentLayout.translationX = 0f
                                    }
                                }
                                true
                            } else if (kotlin.math.abs(deltaY) > minSwipeDistance) {
                                // 垂直滑动，不处理，让RecyclerView处理
                                isSwipeHandled = false
                                false
                            } else {
                                // 滑动距离太小，继续等待
                                true
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            val deltaX = event.rawX - startX
                            
                            if (isSwipeHandled && kotlin.math.abs(deltaX) > minSwipeDistance) {
                                if (deltaX < -swipeWidthPx / 2) {
                                    // 左滑超过一半，打开swipe
                                    if (!isSwipeOpen) {
                                        openSwipe(swipeWidthPx, position)
                                    } else {
                                        // 已经打开，保持打开
                                        openSwipe(swipeWidthPx, position)
                                    }
                                } else if (deltaX > swipeWidthPx / 2 && isSwipeOpen) {
                                    // 右滑超过一半且已打开，关闭swipe
                                    closeSwipe(position)
                                } else if (isSwipeOpen) {
                                    // 已打开但滑动距离不够，保持打开
                                    openSwipe(swipeWidthPx, position)
                                } else {
                                    // 未打开且滑动距离不够，关闭
                                    closeSwipe(position)
                                }
                            } else {
                                // 滑动距离太小，恢复原状
                                if (isSwipeOpen) {
                                    openSwipe(swipeWidthPx, position)
                                } else {
                                    closeSwipe(position)
                                }
                            }
                            isSwipeHandled = false
                            true
                        }
                        else -> false
                    }
                }
            }

            private fun openSwipe(swipeWidthPx: Float, position: Int) {
                // 关闭其他打开的swipe
                if (openSwipePosition >= 0 && openSwipePosition != position) {
                    val oldPosition = openSwipePosition
                    openSwipePosition = -1
                    notifyItemChanged(oldPosition)
                }
                
                // 立即更新状态，避免延迟
                openSwipePosition = position
                isSwipeOpen = true
                
                contentLayout.animate()
                    .translationX(-swipeWidthPx)
                    .setDuration(150)
                    .start()
            }

            private fun closeSwipe(position: Int) {
                contentLayout.animate()
                    .translationX(0f)
                    .setDuration(150)
                    .start()
                isSwipeOpen = false
                if (openSwipePosition == position) {
                    openSwipePosition = -1
                }
            }
        }
    }
}
