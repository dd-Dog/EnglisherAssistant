package com.example.audiorepeator.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * 试卷类型枚举
 */
enum class ExamType {
    CET4,  // 四级
    CET6   // 六级
}

/**
 * 试卷数据模型
 */
@Parcelize
data class ExamPaper(
    val id: Long = 0,
    val year: Int,  // 年份，如2023
    val type: ExamType,  // 试卷类型：四级/六级
    val title: String,  // 试卷标题，如"2023年12月大学英语四级考试"
    val listeningQuestions: List<Question> = emptyList(),  // 听力题目
    val readingQuestions: List<Question> = emptyList(),  // 阅读题目（包含选词填空、段落匹配、精读）
    val translationQuestion: Question? = null,  // 翻译题目
    val writingQuestion: Question? = null  // 写作题目
) : Parcelable {
    /**
     * 获取总题目数
     */
    fun getTotalQuestions(): Int {
        return listeningQuestions.size + readingQuestions.size + 
               (if (translationQuestion != null) 1 else 0) + 
               (if (writingQuestion != null) 1 else 0)
    }
    
    /**
     * 获取试卷显示名称
     */
    fun getDisplayName(): String {
        val typeName = if (type == ExamType.CET4) "四级" else "六级"
        return "${year}年$typeName"
    }
}

