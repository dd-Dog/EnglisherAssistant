package com.example.audiorepeator.ui.fragment

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.audiorepeator.adapter.PlaylistAdapter
import com.example.audiorepeator.databinding.FragmentPlaylistBinding
import com.example.audiorepeator.model.Playlist
import com.example.audiorepeator.ui.PlaylistDetailActivity
import com.example.audiorepeator.util.PreferencesManager

class PlaylistFragment : Fragment() {

    private var _binding: FragmentPlaylistBinding? = null
    private val binding get() = _binding!!

    private lateinit var prefsManager: PreferencesManager
    private lateinit var playlistAdapter: PlaylistAdapter
    private val playlists = mutableListOf<Playlist>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPlaylistBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefsManager = PreferencesManager(requireContext())
        setupUI()
    }

    override fun onResume() {
        super.onResume()
        loadPlaylists()
    }

    private fun setupUI() {
        playlistAdapter = PlaylistAdapter(
            onItemClick = { playlist ->
                openPlaylistDetail(playlist)
            },
            onDeleteClick = { playlist ->
                deletePlaylist(playlist)
            },
            onRenameClick = { playlist ->
                showRenameDialog(playlist)
            }
        )

        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = playlistAdapter
        }

        binding.fabAddPlaylist.setOnClickListener {
            showCreatePlaylistDialog()
        }

        loadPlaylists()
    }

    private fun loadPlaylists() {
        playlists.clear()
        playlists.addAll(prefsManager.getPlaylists())
        playlistAdapter.submitList(playlists.toList())

        if (playlists.isEmpty()) {
            binding.tvEmpty.visibility = View.VISIBLE
        } else {
            binding.tvEmpty.visibility = View.GONE
        }
    }

    private fun showCreatePlaylistDialog() {
        val editText = EditText(requireContext()).apply {
            hint = "歌单名称"
            setPadding(48, 32, 48, 32)
        }

        AlertDialog.Builder(requireContext())
            .setTitle("新建歌单")
            .setView(editText)
            .setPositiveButton("创建") { _, _ ->
                val name = editText.text.toString().trim()
                if (name.isNotEmpty()) {
                    createPlaylist(name)
                } else {
                    Toast.makeText(requireContext(), "请输入歌单名称", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showRenameDialog(playlist: Playlist) {
        val editText = EditText(requireContext()).apply {
            hint = "歌单名称"
            setText(playlist.name)
            setPadding(48, 32, 48, 32)
        }

        AlertDialog.Builder(requireContext())
            .setTitle("重命名歌单")
            .setView(editText)
            .setPositiveButton("确定") { _, _ ->
                val newName = editText.text.toString().trim()
                if (newName.isNotEmpty()) {
                    renamePlaylist(playlist, newName)
                } else {
                    Toast.makeText(requireContext(), "请输入歌单名称", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun createPlaylist(name: String) {
        val newPlaylist = Playlist(
            id = System.currentTimeMillis(),
            name = name
        )
        playlists.add(newPlaylist)
        prefsManager.savePlaylists(playlists)
        playlistAdapter.submitList(playlists.toList())
        binding.tvEmpty.visibility = View.GONE
        Toast.makeText(requireContext(), "歌单已创建", Toast.LENGTH_SHORT).show()
    }

    private fun renamePlaylist(playlist: Playlist, newName: String) {
        val index = playlists.indexOfFirst { it.id == playlist.id }
        if (index >= 0) {
            playlists[index] = playlist.copy(name = newName)
            prefsManager.savePlaylists(playlists)
            playlistAdapter.submitList(playlists.toList())
            Toast.makeText(requireContext(), "已重命名", Toast.LENGTH_SHORT).show()
        }
    }

    private fun deletePlaylist(playlist: Playlist) {
        AlertDialog.Builder(requireContext())
            .setTitle("删除歌单")
            .setMessage("确定要删除歌单「${playlist.name}」吗？")
            .setPositiveButton("删除") { _, _ ->
                playlists.remove(playlist)
                prefsManager.savePlaylists(playlists)
                playlistAdapter.submitList(playlists.toList())
                if (playlists.isEmpty()) {
                    binding.tvEmpty.visibility = View.VISIBLE
                }
                Toast.makeText(requireContext(), "歌单已删除", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun openPlaylistDetail(playlist: Playlist) {
        val intent = Intent(requireContext(), PlaylistDetailActivity::class.java)
        intent.putExtra("playlist_id", playlist.id)
        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

