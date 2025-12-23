package com.example.audiorepeator.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * 听力单元数据模型
 * 表示一个对话/短文及其相关的所有题目
 */
@Parcelize
data class ListeningUnit(
    val passageId: Long,  // Passage的ID
    val section: String,  // Section A, B, C
    val title: String? = null,  // 标题，如"Conversation 1"
    val script: String = "",  // 听力原文
    val audioPath: String? = null,  // 音频路径
    val audioStartTime: Long = 0L,  // 音频开始时间
    val audioEndTime: Long = 0L,  // 音频结束时间
    val questions: List<Question> = emptyList()  // 相关题目
) : Parcelable

