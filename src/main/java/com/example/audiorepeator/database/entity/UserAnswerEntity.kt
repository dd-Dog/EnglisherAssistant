package com.example.audiorepeator.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 用户答题记录实体（Room数据库）
 */
@Entity(
    tableName = "user_answers",
    foreignKeys = [
        ForeignKey(
            entity = ExamPaperEntity::class,
            parentColumns = ["id"],
            childColumns = ["paperId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("paperId"), Index("questionId")]
)
data class UserAnswerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val paperId: Long,
    val questionId: Long,
    val userAnswer: String,
    val isCorrect: Boolean = false,
    val answerTime: Long = System.currentTimeMillis(),
    val timeSpent: Long = 0L
)

