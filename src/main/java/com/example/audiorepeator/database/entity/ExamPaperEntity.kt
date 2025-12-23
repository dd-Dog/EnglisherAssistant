package com.example.audiorepeator.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.audiorepeator.model.ExamType

/**
 * 试卷实体（Room数据库）
 */
@Entity(tableName = "exam_papers")
data class ExamPaperEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val year: Int,
    val type: ExamType,
    val title: String
)

