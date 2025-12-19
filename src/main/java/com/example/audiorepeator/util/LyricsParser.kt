package com.example.audiorepeator.util

import java.io.File
import java.util.regex.Pattern

data class LyricLine(
    val time: Long, // 毫秒
    val text: String
)

object LyricsParser {

    private val TIME_PATTERN = Pattern.compile("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})]")

    fun parseLrcFile(lrcPath: String): List<LyricLine> {
        val lyrics = mutableListOf<LyricLine>()
        val file = File(lrcPath)
        
        if (!file.exists()) return lyrics

        file.readLines().forEach { line ->
            val matcher = TIME_PATTERN.matcher(line)
            val times = mutableListOf<Long>()
            var lastEnd = 0

            while (matcher.find()) {
                val minutes = matcher.group(1)?.toLongOrNull() ?: 0
                val seconds = matcher.group(2)?.toLongOrNull() ?: 0
                val millis = matcher.group(3)?.let {
                    if (it.length == 2) it.toLong() * 10 else it.toLong()
                } ?: 0
                
                times.add(minutes * 60 * 1000 + seconds * 1000 + millis)
                lastEnd = matcher.end()
            }

            if (times.isNotEmpty()) {
                val text = line.substring(lastEnd).trim()
                times.forEach { time ->
                    lyrics.add(LyricLine(time, text))
                }
            }
        }

        return lyrics.sortedBy { it.time }
    }

    fun findLrcFile(audioPath: String): String? {
        val audioFile = File(audioPath)
        val baseName = audioFile.nameWithoutExtension
        val parentDir = audioFile.parentFile ?: return null

        // 尝试同名.lrc文件
        val lrcFile = File(parentDir, "$baseName.lrc")
        if (lrcFile.exists()) return lrcFile.absolutePath

        // 尝试同名.txt文件
        val txtFile = File(parentDir, "$baseName.txt")
        if (txtFile.exists()) return txtFile.absolutePath

        return null
    }

    fun getCurrentLyricIndex(lyrics: List<LyricLine>, currentTime: Long): Int {
        if (lyrics.isEmpty()) return -1
        
        for (i in lyrics.indices.reversed()) {
            if (currentTime >= lyrics[i].time) {
                return i
            }
        }
        return 0
    }
}

