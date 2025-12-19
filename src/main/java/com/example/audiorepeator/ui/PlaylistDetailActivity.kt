package com.example.audiorepeator.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.provider.MediaStore
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.audiorepeator.R
import com.example.audiorepeator.adapter.SongAdapter
import com.example.audiorepeator.databinding.ActivityPlaylistDetailBinding
import com.example.audiorepeator.model.Playlist
import com.example.audiorepeator.model.Song
import com.example.audiorepeator.service.MusicService
import com.example.audiorepeator.util.PreferencesManager

class PlaylistDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlaylistDetailBinding
    private lateinit var prefsManager: PreferencesManager
    private lateinit var songAdapter: SongAdapter
    
    private var playlist: Playlist? = null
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

    // 从系统文件选择器选择音频文件
    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val newSongs = mutableListOf<Song>()
            uris.forEach { uri ->
                getSongFromUri(uri)?.let { newSongs.add(it) }
            }
            if (newSongs.isNotEmpty()) {
                addSongsToPlaylist(newSongs)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlaylistDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefsManager = PreferencesManager(this)
        
        val playlistId = intent.getLongExtra("playlist_id", -1)
        if (playlistId == -1L) {
            finish()
            return
        }

        playlist = prefsManager.getPlaylists().find { it.id == playlistId }
        if (playlist == null) {
            Toast.makeText(this, "歌单不存在", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        bindMusicService()
    }

    private fun setupUI() {
        binding.toolbar.title = playlist?.name ?: "歌单"
        binding.toolbar.setNavigationOnClickListener { finish() }
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        songAdapter = SongAdapter(
            onItemClick = { song, position ->
                playlist?.let {
                    if (it.songs.isNotEmpty()) {
                        musicService?.setPlaylist(it.songs, position)
                        startActivity(Intent(this, PlayerActivity::class.java))
                    }
                }
            },
            onRemoveClick = { song, position ->
                removeSongFromPlaylist(position)
            }
        )

        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(this@PlaylistDetailActivity)
            adapter = songAdapter
        }

        updateSongList()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_playlist_detail, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            R.id.action_add_songs -> {
                openFilePicker()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun openFilePicker() {
        filePickerLauncher.launch(arrayOf("audio/*"))
    }

    private fun getSongFromUri(uri: android.net.Uri): Song? {
        return try {
            // 获取持久化权限
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )

            var title = "未知歌曲"
            var artist = "未知艺术家"
            var album = "未知专辑"
            var duration = 0L

            // 尝试从MediaStore获取信息
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val titleIndex = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                    val artistIndex = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                    val albumIndex = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                    val durationIndex = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                    val displayNameIndex = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)

                    if (titleIndex >= 0) title = cursor.getString(titleIndex) ?: title
                    if (artistIndex >= 0) artist = cursor.getString(artistIndex) ?: artist
                    if (albumIndex >= 0) album = cursor.getString(albumIndex) ?: album
                    if (durationIndex >= 0) duration = cursor.getLong(durationIndex)
                    
                    // 如果title为空，使用文件名
                    if (title == "未知歌曲" && displayNameIndex >= 0) {
                        val displayName = cursor.getString(displayNameIndex)
                        if (displayName != null) {
                            title = displayName.substringBeforeLast(".")
                        }
                    }
                }
            }

            Song(
                id = uri.hashCode().toLong(),
                title = title,
                artist = artist,
                album = album,
                duration = duration,
                path = uri.toString()
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun addSongsToPlaylist(songs: List<Song>) {
        playlist?.let { pl ->
            pl.songs.addAll(songs)
            savePlaylist()
            updateSongList()
            Toast.makeText(this, "已添加 ${songs.size} 首歌曲", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateSongList() {
        songAdapter.submitList(playlist?.songs?.toList() ?: emptyList())
        binding.tvSongCount.text = "${playlist?.songs?.size ?: 0} 首歌曲"
    }

    private fun removeSongFromPlaylist(position: Int) {
        playlist?.let { pl ->
            pl.songs.removeAt(position)
            savePlaylist()
            updateSongList()
            Toast.makeText(this, "已从歌单移除", Toast.LENGTH_SHORT).show()
        }
    }

    private fun savePlaylist() {
        playlist?.let { pl ->
            val allPlaylists = prefsManager.getPlaylists().toMutableList()
            val index = allPlaylists.indexOfFirst { it.id == pl.id }
            if (index >= 0) {
                allPlaylists[index] = pl
                prefsManager.savePlaylists(allPlaylists)
            }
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
