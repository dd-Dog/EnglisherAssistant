package com.example.audiorepeator.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 学习进度实体（Room数据库）
 */
@Entity(
    tableName = "study_progress",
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
data class StudyProgressEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val paperId: Long,
    val listeningCompleted: Boolean = false,
    val readingCompleted: Boolean = false,
    val translationCompleted: Boolean = false,
    val writingCompleted: Boolean = false,
    val totalScore: Int = 0,
    val listeningScore: Int = 0,
    val readingScore: Int = 0,
    val translationScore: Int = 0,
    val writingScore: Int = 0,
    val practiceTime: Long = System.currentTimeMillis(),
    val lastUpdateTime: Long = System.currentTimeMillis()
)

