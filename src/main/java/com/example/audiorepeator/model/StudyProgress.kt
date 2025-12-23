package com.example.audiorepeator.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * 学习进度
 */
@Parcelize
data class StudyProgress(
    val id: Long = 0,
    val paperId: Long,  // 试卷ID
    val listeningCompleted: Boolean = false,  // 听力是否完成
    val readingCompleted: Boolean = false,  // 阅读是否完成
    val translationCompleted: Boolean = false,  // 翻译是否完成
    val writingCompleted: Boolean = false,  // 写作是否完成
    val totalScore: Int = 0,  // 总分
    val listeningScore: Int = 0,  // 听力得分
    val readingScore: Int = 0,  // 阅读得分
    val translationScore: Int = 0,  // 翻译得分
    val writingScore: Int = 0,  // 写作得分
    val practiceTime: Long = System.currentTimeMillis(),  // 练习时间
    val lastUpdateTime: Long = System.currentTimeMillis()  // 最后更新时间
) : Parcelable {
    /**
     * 是否全部完成
     */
    fun isCompleted(): Boolean {
        return listeningCompleted && readingCompleted && 
               translationCompleted && writingCompleted
    }
    
    /**
     * 完成进度（0-100）
     */
    fun getProgress(): Int {
        var completed = 0
        if (listeningCompleted) completed++
        if (readingCompleted) completed++
        if (translationCompleted) completed++
        if (writingCompleted) completed++
        return (completed * 100 / 4)
    }
}

