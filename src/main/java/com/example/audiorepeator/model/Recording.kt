package com.example.audiorepeator.model

data class Recording(
    val id: Long,
    val fileName: String,
    val filePath: String,
    val sourceSongTitle: String,
    val sourceSongPath: String,
    val duration: Long,
    val createdAt: Long,
    val sourcePosition: Long = 0L  // 录音时音频文件的位置（毫秒）
) {
    fun formatDuration(): String {
        val minutes = duration / 1000 / 60
        val seconds = (duration / 1000) % 60
        return String.format("%d:%02d", minutes, seconds)
    }
    
    fun formatCreatedAt(): String {
        val sdf = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(createdAt))
    }
}

