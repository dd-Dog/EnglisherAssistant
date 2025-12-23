package com.example.audiorepeator.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 翻译解析实体（Room数据库）
 */
@Entity(
    tableName = "translation_analyses",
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
data class TranslationAnalysisEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val paperId: Long,
    val referenceTranslation: String = "",  // 参考译文
    val keyWords: String = "",  // JSON格式：关键词数组
    val translationPoints: String = ""  // JSON格式：译点精析数组
)

