package com.example.audiorepeator.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 文章/对话/录音实体（Room数据库）
 * 用于存储共享内容，避免在多个题目中重复存储
 */
@Entity(
    tableName = "passages",
    foreignKeys = [
        ForeignKey(
            entity = ExamPaperEntity::class,
            parentColumns = ["id"],
            childColumns = ["paperId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("paperId"),
        Index("paperId", "type", "section"),
        Index("paperId", "passageId")
    ]
)
data class PassageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val paperId: Long,
    val type: String,  // "LISTENING_CONVERSATION", "LISTENING_PASSAGE", "LISTENING_RECORDING", 
                      // "READING_PASSAGE", "READING_PARAGRAPH_MATCHING"
    val section: String,  // "Section A", "Section B", "Section C"
    val passageId: String,  // JSON中的id，如"conv1", "passage1", "recording1"
    val title: String? = null,  // 如"Conversation 1", "Passage One"
    val script: String = "",  // 听力原文或阅读文章内容
    val wordBank: String? = null,  // JSON格式，用于选词填空
    val paragraphs: String? = null,  // JSON格式，用于段落匹配
    val directions: String? = null,  // 题目说明
    val audioPath: String? = null,
    val audioStartTime: Long = 0L,
    val audioEndTime: Long = 0L
)

