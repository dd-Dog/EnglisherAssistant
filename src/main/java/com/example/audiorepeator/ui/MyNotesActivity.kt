package com.example.audiorepeator.ui

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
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
import com.example.audiorepeator.databinding.ActivityMyNotesBinding
import com.example.audiorepeator.model.Note
import com.example.audiorepeator.model.Song
import com.example.audiorepeator.service.MusicService
import com.example.audiorepeator.util.AudioPlaybackManager
import com.example.audiorepeator.util.PreferencesManager
import java.io.File

class MyNotesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMyNotesBinding
    private lateinit var prefsManager: PreferencesManager
    private lateinit var adapter: NoteAdapter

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
        binding = ActivityMyNotesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefsManager = PreferencesManager(this)
        setupUI()
        loadNotes()
        bindMusicService()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }

        adapter = NoteAdapter(
            onPlayClick = { note -> playNoteAudio(note) },
            onItemClick = { note -> openNoteDetail(note) },
            onDeleteClick = { note -> confirmDelete(note) }
        )
        binding.recyclerNotes.layoutManager = LinearLayoutManager(this)
        binding.recyclerNotes.adapter = adapter
    }

    private fun loadNotes() {
        val notes = prefsManager.getNotes()
        adapter.submitList(notes)

        if (notes.isEmpty()) {
            binding.tvEmpty.visibility = View.VISIBLE
            binding.recyclerNotes.visibility = View.GONE
        } else {
            binding.tvEmpty.visibility = View.GONE
            binding.recyclerNotes.visibility = View.VISIBLE
        }
    }

    private fun playNoteAudio(note: Note) {
        // 停止其他播放
        AudioPlaybackManager.stopNonServicePlayback()
        
        val file = File(note.audioPath)
        if (!file.exists()) {
            Toast.makeText(this, "音频文件不存在", Toast.LENGTH_SHORT).show()
            return
        }

        musicService?.let { service ->
            // 创建Song对象并播放
            val song = Song(
                id = 0,
                title = note.audioTitle,
                artist = "",
                album = "",
                path = note.audioPath,
                duration = 0
            )
            service.playSong(song)
            // 跳转到指定时间点
            service.seekTo(note.timePosition)
            
            // 跳转到播放界面
            startActivity(Intent(this, PlayerActivity::class.java))
            Toast.makeText(this, "正在播放: ${note.formatTimePosition()}", Toast.LENGTH_SHORT).show()
        } ?: run {
            Toast.makeText(this, "播放服务未就绪", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openNoteDetail(note: Note) {
        val intent = Intent(this, NoteDetailActivity::class.java).apply {
            putExtra("note_id", note.id)
        }
        startActivity(intent)
    }

    private fun confirmDelete(note: Note) {
        AlertDialog.Builder(this)
            .setTitle("删除笔记")
            .setMessage("确定要删除这条笔记吗？\n${note.content.take(50)}...")
            .setPositiveButton("删除") { _, _ ->
                prefsManager.removeNote(note)
                loadNotes()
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
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
    }

    inner class NoteAdapter(
        private val onPlayClick: (Note) -> Unit,
        private val onItemClick: (Note) -> Unit,
        private val onDeleteClick: (Note) -> Unit
    ) : RecyclerView.Adapter<NoteAdapter.ViewHolder>() {

        private var notes = listOf<Note>()
        private var openSwipePosition = -1

        fun submitList(list: List<Note>) {
            notes = list
            notifyDataSetChanged()
        }

        private fun closeSwipeAt(position: Int) {
            if (openSwipePosition == position) {
                openSwipePosition = -1
                notifyItemChanged(position)
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_note, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(notes[position], position)
        }

        override fun getItemCount() = notes.size

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val contentLayout: View = itemView.findViewById(R.id.contentLayout)
            private val tvIndex: TextView = itemView.findViewById(R.id.tvIndex)
            private val tvContent: TextView = itemView.findViewById(R.id.tvContent)
            private val tvAudioTitle: TextView = itemView.findViewById(R.id.tvAudioTitle)
            private val tvTimePosition: TextView = itemView.findViewById(R.id.tvTimePosition)
            private val tvCreatedAt: TextView = itemView.findViewById(R.id.tvCreatedAt)
            private val btnPlay: View = itemView.findViewById(R.id.btnPlay)
            private val tvDelete: View = itemView.findViewById(R.id.tvDelete)

            private var startX = 0f
            private var startY = 0f
            private var isSwipeOpen = false
            private var isSwipeHandled = false
            private val swipeWidth = 72f
            private val minSwipeDistance = 20f

            @SuppressLint("ClickableViewAccessibility")
            fun bind(note: Note, position: Int) {
                tvIndex.text = "${position + 1}"
                tvContent.text = note.content
                tvAudioTitle.text = note.audioTitle
                tvTimePosition.text = note.formatTimePosition()
                tvCreatedAt.text = note.formatCreatedAt()

                // 根据全局状态设置swipe状态
                isSwipeOpen = (openSwipePosition == position)
                val density = itemView.context.resources.displayMetrics.density
                val swipeWidthPx = swipeWidth * density
                contentLayout.translationX = if (isSwipeOpen) -swipeWidthPx else 0f
                isSwipeHandled = false

                btnPlay.setOnClickListener { onPlayClick(note) }

                contentLayout.setOnClickListener {
                    if (!isSwipeOpen) {
                        onItemClick(note)
                    } else {
                        closeSwipe(position)
                    }
                }

                tvDelete.setOnClickListener {
                    onDeleteClick(note)
                    closeSwipe(position)
                }

                contentLayout.setOnTouchListener { v, event ->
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
