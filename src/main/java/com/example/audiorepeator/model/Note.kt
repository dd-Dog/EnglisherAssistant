package com.example.audiorepeator.model

data class Note(
    val id: Long,
    val content: String,
    val audioPath: String,
    val audioTitle: String,
    val timePosition: Long, // 音频时间点（毫秒）
    val createdAt: Long
) {
    fun formatTimePosition(): String {
        val minutes = timePosition / 1000 / 60
        val seconds = (timePosition / 1000) % 60
        return String.format("%d:%02d", minutes, seconds)
    }
    
    fun formatCreatedAt(): String {
        val sdf = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(createdAt))
    }
}

