package com.example.audiorepeator.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * 题目类型枚举
 */
enum class QuestionType {
    LISTENING,           // 听力
    WORD_FILLING,        // 选词填空
    PARAGRAPH_MATCHING,  // 段落匹配
    READING_COMPREHENSION, // 精读
    TRANSLATION,         // 翻译
    WRITING             // 写作
}

/**
 * 题目数据模型
 */
@Parcelize
data class Question(
    val id: Long = 0,
    val paperId: Long,  // 所属试卷ID
    val type: QuestionType,  // 题目类型
    val section: String,  // 所属部分，如"听力Section A"、"阅读Section B"
    val number: Int,  // 题目编号
    val content: String,  // 题目内容/题干
    val options: List<String> = emptyList(),  // 选项（适用于选择题）
    val correctAnswer: String,  // 正确答案
    val explanation: String = "",  // 解析
    val audioPath: String? = null,  // 音频路径（适用于听力）
    val audioStartTime: Long = 0L,  // 音频开始时间（毫秒）
    val audioEndTime: Long = 0L,  // 音频结束时间（毫秒）
    val passage: String = "",  // 文章内容（适用于阅读）
    val referenceAnswer: String = "",  // 参考答案（适用于写作、翻译）
    val score: Int = 0  // 分值
) : Parcelable {
    /**
     * 是否为选择题
     */
    fun isMultipleChoice(): Boolean {
        return type == QuestionType.LISTENING || 
               type == QuestionType.READING_COMPREHENSION ||
               type == QuestionType.WORD_FILLING
    }
    
    /**
     * 是否需要音频
     */
    fun needsAudio(): Boolean {
        return type == QuestionType.LISTENING && audioPath != null
    }
}

