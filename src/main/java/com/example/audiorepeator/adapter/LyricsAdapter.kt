package com.example.audiorepeator.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.audiorepeator.databinding.ItemLyricBinding
import com.example.audiorepeator.util.LyricLine

class LyricsAdapter : ListAdapter<LyricLine, LyricsAdapter.LyricViewHolder>(LyricDiffCallback()) {

    private var currentIndex = -1

    fun setCurrentIndex(index: Int) {
        val oldIndex = currentIndex
        currentIndex = index
        if (oldIndex >= 0) notifyItemChanged(oldIndex)
        if (currentIndex >= 0) notifyItemChanged(currentIndex)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LyricViewHolder {
        val binding = ItemLyricBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return LyricViewHolder(binding)
    }

    override fun onBindViewHolder(holder: LyricViewHolder, position: Int) {
        holder.bind(getItem(position), position == currentIndex)
    }

    inner class LyricViewHolder(
        private val binding: ItemLyricBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(lyric: LyricLine, isHighlighted: Boolean) {
            binding.tvLyric.text = lyric.text
            binding.tvLyric.setTextColor(
                if (isHighlighted) Color.parseColor("#2196F3") else Color.parseColor("#666666")
            )
            binding.tvLyric.textSize = if (isHighlighted) 18f else 16f
        }
    }

    class LyricDiffCallback : DiffUtil.ItemCallback<LyricLine>() {
        override fun areItemsTheSame(oldItem: LyricLine, newItem: LyricLine): Boolean {
            return oldItem.time == newItem.time
        }

        override fun areContentsTheSame(oldItem: LyricLine, newItem: LyricLine): Boolean {
            return oldItem == newItem
        }
    }
}

