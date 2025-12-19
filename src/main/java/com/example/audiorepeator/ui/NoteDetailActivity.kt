package com.example.audiorepeator.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.audiorepeator.databinding.ActivityNoteDetailBinding
import com.example.audiorepeator.model.Note
import com.example.audiorepeator.model.Song
import com.example.audiorepeator.service.MusicService
import com.example.audiorepeator.util.PreferencesManager
import java.io.File

class NoteDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNoteDetailBinding
    private lateinit var prefsManager: PreferencesManager
    private var note: Note? = null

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
        binding = ActivityNoteDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefsManager = PreferencesManager(this)
        val noteId = intent.getLongExtra("note_id", -1L)
        
        if (noteId == -1L) {
            Toast.makeText(this, "笔记不存在", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        note = prefsManager.getNotes().find { it.id == noteId }
        if (note == null) {
            Toast.makeText(this, "笔记不存在", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        bindMusicService()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }

        note?.let { n ->
            binding.tvContent.text = n.content
            binding.tvAudioTitle.text = n.audioTitle
            binding.tvTimePosition.text = n.formatTimePosition()
            binding.tvCreatedAt.text = n.formatCreatedAt()

            binding.btnPlay.setOnClickListener {
                playNoteAudio(n)
            }
        }
    }

    private fun playNoteAudio(note: Note) {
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
}

