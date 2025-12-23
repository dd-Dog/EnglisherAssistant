package com.example.audiorepeator.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 题目解析实体（Room数据库）
 */
@Entity(
    tableName = "question_analyses",
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("questionId")]
)
data class QuestionAnalysisEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val questionId: Long,
    val keyClue: String = "",  // 关键线索
    val reason: String = "",  // 原因
    val detailedExplanation: String = "",  // 详细解析
    // 用于选词填空的特殊字段
    val grammarAnalysis: String? = null,  // 语法判断
    val semanticAnalysis: String? = null  // 语义判断
)

