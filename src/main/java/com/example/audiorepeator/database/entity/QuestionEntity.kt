package com.example.audiorepeator.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.audiorepeator.model.QuestionType

/**
 * 题目实体（Room数据库）
 */
@Entity(
    tableName = "questions",
    foreignKeys = [
        ForeignKey(
            entity = ExamPaperEntity::class,
            parentColumns = ["id"],
            childColumns = ["paperId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PassageEntity::class,
            parentColumns = ["id"],
            childColumns = ["passageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("paperId"),
        Index("passageId"),
        Index("paperId", "type", "section")
    ]
)
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val paperId: Long,
    val passageId: Long? = null,  // 关联到passage/conversation，独立题目为null
    val type: QuestionType,
    val section: String,
    val number: Int,
    val content: String,
    val options: String,  // JSON格式存储选项列表
    val correctAnswer: String,
    val explanation: String = "",
    val audioPath: String? = null,  // 保留，用于独立题目的音频
    val audioStartTime: Long = 0L,
    val audioEndTime: Long = 0L,
    val referenceAnswer: String = "",
    val score: Int = 0,
    // 用于选词填空和段落匹配的特殊字段
    val position: String? = null,  // 如"first blank", "second blank"
    val word: String? = null,  // 选词填空的单词
    val paragraphLetter: String? = null  // 段落匹配的段落字母
)

