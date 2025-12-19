package com.example.audiorepeator.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.audiorepeator.R
import com.example.audiorepeator.databinding.ActivityMainBinding
import com.example.audiorepeator.model.Song
import com.example.audiorepeator.service.MusicService
import com.example.audiorepeator.ui.fragment.MineFragment
import com.example.audiorepeator.ui.fragment.PlayingFragment
import com.example.audiorepeator.ui.fragment.PlaylistFragment
import com.example.audiorepeator.util.AudioPlaybackManager

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    
    var musicService: MusicService? = null
        private set
    var serviceBound = false
        private set

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MusicService.MusicBinder
            musicService = binder.getService()
            serviceBound = true
            setupServiceCallbacks()
            // 通知当前Fragment
            (supportFragmentManager.findFragmentById(R.id.fragmentContainer) as? PlayingFragment)?.onServiceConnected()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            musicService = null
            serviceBound = false
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.all { it.value }
        if (allGranted) {
            (supportFragmentManager.findFragmentById(R.id.fragmentContainer) as? PlayingFragment)?.loadMusic()
        } else {
            Toast.makeText(this, "需要存储权限才能访问音乐文件", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        checkPermissions()
        bindMusicService()
    }

    override fun onResume() {
        super.onResume()
        // 从其他页面返回时更新播放状态
        updatePlayState()
    }

    private fun setupUI() {
        // 底部导航
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_playing -> {
                    loadFragment(PlayingFragment())
                    true
                }
                R.id.nav_playlist -> {
                    loadFragment(PlaylistFragment())
                    true
                }
                R.id.nav_mine -> {
                    loadFragment(MineFragment())
                    true
                }
                else -> false
            }
        }

        // 默认显示正在播放
        loadFragment(PlayingFragment())

        // Mini Player
        binding.miniPlayer.setOnClickListener {
            startActivity(Intent(this, PlayerActivity::class.java))
        }

        binding.btnMiniPrevious.setOnClickListener {
            musicService?.playPrevious()
            // 立即更新Mini Player显示
            musicService?.getCurrentSong()?.let { updateMiniPlayer(it) }
        }

        binding.btnMiniPlayPause.setOnClickListener {
            musicService?.togglePlayPause()
            // 立即更新UI状态
            updatePlayState()
        }

        binding.btnMiniNext.setOnClickListener {
            musicService?.playNext()
            // 立即更新Mini Player显示
            musicService?.getCurrentSong()?.let { updateMiniPlayer(it) }
        }
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    private fun setupServiceCallbacks() {
        // 设置MusicService实例到AudioPlaybackManager
        musicService?.let {
            AudioPlaybackManager.setMusicServiceInstance(it)
        }
        
        musicService?.setSongChangeCallback { song ->
            runOnUiThread {
                updateMiniPlayer(song)
            }
        }

        musicService?.setStateCallback { isPlaying ->
            runOnUiThread {
                binding.btnMiniPlayPause.setImageResource(
                    if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                )
            }
        }

        // 初始化播放状态
        musicService?.getCurrentSong()?.let { updateMiniPlayer(it) }
        musicService?.let {
            binding.btnMiniPlayPause.setImageResource(
                if (it.isPlaying()) R.drawable.ic_pause else R.drawable.ic_play
            )
        }
    }

    fun updateMiniPlayer(song: Song?) {
        if (song != null) {
            binding.miniPlayerContainer.visibility = View.VISIBLE
            binding.tvMiniTitle.text = song.title
            binding.tvMiniArtist.text = song.artist
            // 同时更新播放状态
            updatePlayState()
        }
    }

    private fun updatePlayState() {
        musicService?.let {
            binding.btnMiniPlayPause.setImageResource(
                if (it.isPlaying()) R.drawable.ic_pause else R.drawable.ic_play
            )
        }
    }

    fun checkPermissions() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        val notGranted = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (notGranted.isNotEmpty()) {
            permissionLauncher.launch(notGranted.toTypedArray())
        } else {
            (supportFragmentManager.findFragmentById(R.id.fragmentContainer) as? PlayingFragment)?.loadMusic()
        }
    }

    private fun bindMusicService() {
        val intent = Intent(this, MusicService::class.java)
        startService(intent)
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
