package com.example.audiorepeator.adapter

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.audiorepeator.databinding.ItemPlaylistBinding
import com.example.audiorepeator.model.Playlist

class PlaylistAdapter(
    private val onItemClick: (Playlist) -> Unit,
    private val onDeleteClick: (Playlist) -> Unit,
    private val onRenameClick: (Playlist) -> Unit
) : ListAdapter<Playlist, PlaylistAdapter.PlaylistViewHolder>(PlaylistDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaylistViewHolder {
        val binding = ItemPlaylistBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return PlaylistViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PlaylistViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class PlaylistViewHolder(
        private val binding: ItemPlaylistBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var startX = 0f
        private var isSwipeOpen = false
        private val swipeWidth = 144f // 与布局中两个按钮总宽度一致 (72+72)

        @SuppressLint("ClickableViewAccessibility")
        fun bind(playlist: Playlist) {
            binding.tvName.text = playlist.name
            binding.tvSongCount.text = "${playlist.songs.size} 首歌曲"

            binding.contentLayout.translationX = 0f
            isSwipeOpen = false

            binding.contentLayout.setOnClickListener {
                if (!isSwipeOpen) {
                    onItemClick(playlist)
                } else {
                    closeSwipe()
                }
            }

            binding.tvRename.setOnClickListener {
                onRenameClick(playlist)
                closeSwipe()
            }

            binding.tvDelete.setOnClickListener {
                onDeleteClick(playlist)
                closeSwipe()
            }

            val density = binding.root.context.resources.displayMetrics.density
            val swipeWidthPx = swipeWidth * density

            binding.contentLayout.setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = event.rawX
                        false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val deltaX = event.rawX - startX
                        if (deltaX < 0) {
                            val translationX = deltaX.coerceAtLeast(-swipeWidthPx)
                            binding.contentLayout.translationX = translationX
                        } else if (isSwipeOpen) {
                            val translationX = (-swipeWidthPx + deltaX).coerceAtMost(0f)
                            binding.contentLayout.translationX = translationX
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val deltaX = event.rawX - startX
                        if (deltaX < -swipeWidthPx / 3 && !isSwipeOpen) {
                            openSwipe(swipeWidthPx)
                        } else if (deltaX > swipeWidthPx / 3 && isSwipeOpen) {
                            closeSwipe()
                        } else if (isSwipeOpen) {
                            openSwipe(swipeWidthPx)
                        } else {
                            closeSwipe()
                        }
                        if (kotlin.math.abs(deltaX) < 10) {
                            v.performClick()
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        private fun openSwipe(swipeWidthPx: Float) {
            binding.contentLayout.animate()
                .translationX(-swipeWidthPx)
                .setDuration(150)
                .start()
            isSwipeOpen = true
        }

        private fun closeSwipe() {
            binding.contentLayout.animate()
                .translationX(0f)
                .setDuration(150)
                .start()
            isSwipeOpen = false
        }
    }

    class PlaylistDiffCallback : DiffUtil.ItemCallback<Playlist>() {
        override fun areItemsTheSame(oldItem: Playlist, newItem: Playlist): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Playlist, newItem: Playlist): Boolean {
            return oldItem == newItem
        }
    }
}
