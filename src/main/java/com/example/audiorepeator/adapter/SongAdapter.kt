package com.example.audiorepeator.adapter

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.audiorepeator.databinding.ItemSongBinding
import com.example.audiorepeator.model.Song

class SongAdapter(
    private val onItemClick: (Song, Int) -> Unit,
    private val onRemoveClick: ((Song, Int) -> Unit)? = null
) : ListAdapter<Song, SongAdapter.SongViewHolder>(SongDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SongViewHolder {
        val binding = ItemSongBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return SongViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SongViewHolder, position: Int) {
        holder.bind(getItem(position), position)
    }

    inner class SongViewHolder(
        private val binding: ItemSongBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var startX = 0f
        private var isSwipeOpen = false
        private val swipeWidth = 72f // 与布局中tvRemove宽度一致

        @SuppressLint("ClickableViewAccessibility")
        fun bind(song: Song, position: Int) {
            binding.tvIndex.text = (position + 1).toString()
            binding.tvTitle.text = song.title
            binding.tvArtist.text = song.artist
            binding.tvDuration.text = song.formatDuration()

            binding.contentLayout.translationX = 0f
            isSwipeOpen = false

            binding.contentLayout.setOnClickListener {
                if (!isSwipeOpen) {
                    onItemClick(song, position)
                } else {
                    closeSwipe()
                }
            }

            binding.tvRemove.setOnClickListener {
                onRemoveClick?.invoke(song, position)
                closeSwipe()
            }

            if (onRemoveClick != null) {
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
                            if (deltaX < -swipeWidthPx / 2 && !isSwipeOpen) {
                                openSwipe(swipeWidthPx)
                            } else if (deltaX > swipeWidthPx / 2 && isSwipeOpen) {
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
            } else {
                binding.tvRemove.visibility = View.GONE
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

    class SongDiffCallback : DiffUtil.ItemCallback<Song>() {
        override fun areItemsTheSame(oldItem: Song, newItem: Song): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Song, newItem: Song): Boolean {
            return oldItem == newItem
        }
    }
}
