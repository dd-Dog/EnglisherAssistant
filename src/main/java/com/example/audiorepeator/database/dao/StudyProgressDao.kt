package com.example.audiorepeator.database.dao

import androidx.room.*
import com.example.audiorepeator.database.entity.StudyProgressEntity
import kotlinx.coroutines.flow.Flow

/**
 * 学习进度数据访问对象
 */
@Dao
interface StudyProgressDao {
    /**
     * 根据试卷ID获取学习进度
     */
    @Query("SELECT * FROM study_progress WHERE paperId = :paperId LIMIT 1")
    suspend fun getProgressByPaperId(paperId: Long): StudyProgressEntity?
    
    /**
     * 获取所有学习进度
     */
    @Query("SELECT * FROM study_progress ORDER BY lastUpdateTime DESC")
    fun getAllProgress(): Flow<List<StudyProgressEntity>>
    
    /**
     * 获取已完成的学习进度
     */
    @Query("SELECT * FROM study_progress WHERE listeningCompleted = 1 AND readingCompleted = 1 AND translationCompleted = 1 AND writingCompleted = 1 ORDER BY lastUpdateTime DESC")
    fun getCompletedProgress(): Flow<List<StudyProgressEntity>>
    
    /**
     * 插入学习进度
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgress(progress: StudyProgressEntity): Long
    
    /**
     * 更新学习进度
     */
    @Update
    suspend fun updateProgress(progress: StudyProgressEntity)
    
    /**
     * 删除学习进度
     */
    @Delete
    suspend fun deleteProgress(progress: StudyProgressEntity)
}

