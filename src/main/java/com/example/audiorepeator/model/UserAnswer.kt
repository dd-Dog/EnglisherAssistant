package com.example.audiorepeator.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * 用户答题记录
 */
@Parcelize
data class UserAnswer(
    val id: Long = 0,
    val paperId: Long,  // 试卷ID
    val questionId: Long,  // 题目ID
    val userAnswer: String,  // 用户答案
    val isCorrect: Boolean = false,  // 是否正确
    val answerTime: Long = System.currentTimeMillis(),  // 答题时间
    val timeSpent: Long = 0L  // 答题用时（毫秒）
) : Parcelable

