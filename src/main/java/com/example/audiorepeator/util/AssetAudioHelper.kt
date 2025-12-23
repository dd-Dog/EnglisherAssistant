package com.example.audiorepeator.util

import android.content.Context
import java.io.File
import java.io.FileOutputStream

/**
 * Assets音频文件辅助类
 * 用于从assets加载音频文件并转换为可播放的文件路径
 */
object AssetAudioHelper {
    /**
     * 从assets加载音频文件到临时文件
     * @param context 上下文
     * @param assetPath assets中的文件路径，如"CET6_2023_12_1_AUDIO.mp3"
     * @return 临时文件路径，如果失败返回null
     */
    fun loadAudioFromAssets(context: Context, assetPath: String): String? {
        return try {
            val tempFile = File(context.cacheDir, assetPath)
            
            // 如果文件已存在，直接返回
            if (tempFile.exists()) {
                return tempFile.absolutePath
            }
            
            // 从assets复制到临时文件
            context.assets.open(assetPath).use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }
            
            tempFile.absolutePath
        } catch (e: Exception) {
            android.util.Log.e("AssetAudioHelper", "Error loading audio from assets: $assetPath", e)
            null
        }
    }
    
    /**
     * 根据试卷信息构造音频文件名
     * 格式：CET6_2023_12_1_AUDIO.mp3 或 CET4_2023_12_1_AUDIO.mp3
     */
    fun getAudioFileName(year: Int, type: String, month: Int? = null, index: Int? = null): String {
        // 如果提供了month和index，使用完整格式
        if (month != null && index != null) {
            return "${type}_${year}_${month}_${index}_AUDIO.mp3"
        }
        // 否则尝试从常见格式构造（默认12月第1套）
        return "${type}_${year}_12_1_AUDIO.mp3"
    }
    
    /**
     * 检查assets中是否存在音频文件
     */
    fun hasAudioFile(context: Context, fileName: String): Boolean {
        return try {
            context.assets.open(fileName).close()
            true
        } catch (e: Exception) {
            false
        }
    }
}

