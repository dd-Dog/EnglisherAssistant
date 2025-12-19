package com.example.audiorepeator.ui.fragment

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.audiorepeator.adapter.SongAdapter
import com.example.audiorepeator.databinding.FragmentPlayingBinding
import com.example.audiorepeator.model.Playlist
import com.example.audiorepeator.model.Song
import com.example.audiorepeator.ui.MainActivity
import com.example.audiorepeator.ui.PlayerActivity
import com.example.audiorepeator.util.MusicScanner
import com.example.audiorepeator.util.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlayingFragment : Fragment() {

    private var _binding: FragmentPlayingBinding? = null
    private val binding get() = _binding!!

    private lateinit var prefsManager: PreferencesManager
    private lateinit var songAdapter: SongAdapter
    private val songs = mutableListOf<Song>()

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            requireContext().contentResolver.takePersistableUriPermission(
                it,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val path = getPathFromUri(it.toString())
            if (path != null) {
                prefsManager.addFolder(path)
                loadMusic()
                Toast.makeText(requireContext(), "已添加文件夹", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPlayingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefsManager = PreferencesManager(requireContext())
        setupUI()
    }

    private fun setupUI() {
        songAdapter = SongAdapter(
            onItemClick = { song, position ->
                (activity as? MainActivity)?.musicService?.setPlaylist(songs, position)
                startActivity(Intent(requireContext(), PlayerActivity::class.java))
            },
            onRemoveClick = { song, position ->
                removeSongFromList(position)
            }
        )

        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = songAdapter
        }

        binding.fabAddFolder.setOnClickListener {
            showAddSourceDialog()
        }

        if ((activity as? MainActivity)?.serviceBound == true) {
            loadMusic()
        }
    }

    private fun showAddSourceDialog() {
        val playlists = prefsManager.getPlaylists().filter { it.songs.isNotEmpty() }
        
        val options = mutableListOf("从文件夹添加")
        playlists.forEach { options.add("歌单: ${it.name} (${it.songs.size}首)") }

        AlertDialog.Builder(requireContext())
            .setTitle("选择音乐来源")
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> folderPickerLauncher.launch(null)
                    else -> {
                        val playlist = playlists[which - 1]
                        loadFromPlaylist(playlist)
                    }
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun loadFromPlaylist(playlist: Playlist) {
        songs.clear()
        songs.addAll(playlist.songs)
        songAdapter.submitList(songs.toList())
        binding.tvEmpty.visibility = if (songs.isEmpty()) View.VISIBLE else View.GONE
        Toast.makeText(requireContext(), "已加载歌单「${playlist.name}」", Toast.LENGTH_SHORT).show()
    }

    fun onServiceConnected() {
        loadMusic()
    }

    fun loadMusic() {
        CoroutineScope(Dispatchers.IO).launch {
            val allSongs = mutableListOf<Song>()

            prefsManager.getFolders().forEach { folder ->
                allSongs.addAll(MusicScanner.scanFolder(requireContext(), folder))
            }

            if (allSongs.isEmpty()) {
                allSongs.addAll(MusicScanner.scanAllMusic(requireContext()))
            }

            withContext(Dispatchers.Main) {
                songs.clear()
                songs.addAll(allSongs)
                songAdapter.submitList(songs.toList())

                if (songs.isEmpty()) {
                    binding.tvEmpty.visibility = View.VISIBLE
                } else {
                    binding.tvEmpty.visibility = View.GONE
                }
            }
        }
    }

    private fun removeSongFromList(position: Int) {
        songs.removeAt(position)
        songAdapter.submitList(songs.toList())
        Toast.makeText(requireContext(), "已从列表移除", Toast.LENGTH_SHORT).show()
    }

    private fun getPathFromUri(uriString: String): String? {
        return try {
            val decoded = java.net.URLDecoder.decode(uriString, "UTF-8")
            val path = decoded.substringAfter("primary:")
            "/storage/emulated/0/$path"
        } catch (e: Exception) {
            null
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
