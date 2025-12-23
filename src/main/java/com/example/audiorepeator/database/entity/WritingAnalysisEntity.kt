package com.example.audiorepeator.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 写作解析实体（Room数据库）
 */
@Entity(
    tableName = "writing_analyses",
    foreignKeys = [
        ForeignKey(
            entity = ExamPaperEntity::class,
            parentColumns = ["id"],
            childColumns = ["paperId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("paperId")]
)
data class WritingAnalysisEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val paperId: Long,
    val referenceEssay: String = "",  // 参考范文
    val translation: String = "",  // 翻译
    val structureAnalysis: String = "",  // JSON格式：结构分析数组
    val usefulExpressions: String = "",  // JSON格式：亮点词汇数组
    val writingPatterns: String = ""  // JSON格式：写作句型数组
)

