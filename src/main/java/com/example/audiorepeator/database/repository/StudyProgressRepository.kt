package com.example.audiorepeator.database.repository

import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.entity.StudyProgressEntity
import com.example.audiorepeator.model.StudyProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 学习进度仓库
 */
class StudyProgressRepository(private val database: AppDatabase) {
    private val studyProgressDao = database.studyProgressDao()
    
    /**
     * 根据试卷ID获取学习进度
     */
    suspend fun getProgressByPaperId(paperId: Long): StudyProgress? {
        val entity = studyProgressDao.getProgressByPaperId(paperId) ?: return null
        return convertToStudyProgress(entity)
    }
    
    /**
     * 获取所有学习进度
     */
    fun getAllProgress(): Flow<List<StudyProgress>> {
        return studyProgressDao.getAllProgress().map { entities ->
            entities.map { convertToStudyProgress(it) }
        }
    }
    
    /**
     * 获取已完成的学习进度
     */
    fun getCompletedProgress(): Flow<List<StudyProgress>> {
        return studyProgressDao.getCompletedProgress().map { entities ->
            entities.map { convertToStudyProgress(it) }
        }
    }
    
    /**
     * 保存或更新学习进度
     */
    suspend fun saveProgress(progress: StudyProgress): Long {
        val entity = convertToStudyProgressEntity(progress)
        val existing = studyProgressDao.getProgressByPaperId(progress.paperId)
        return if (existing != null) {
            studyProgressDao.updateProgress(entity)
            entity.id
        } else {
            studyProgressDao.insertProgress(entity)
        }
    }
    
    /**
     * Entity转Model
     */
    private fun convertToStudyProgress(entity: StudyProgressEntity): StudyProgress {
        return StudyProgress(
            id = entity.id,
            paperId = entity.paperId,
            listeningCompleted = entity.listeningCompleted,
            readingCompleted = entity.readingCompleted,
            translationCompleted = entity.translationCompleted,
            writingCompleted = entity.writingCompleted,
            totalScore = entity.totalScore,
            listeningScore = entity.listeningScore,
            readingScore = entity.readingScore,
            translationScore = entity.translationScore,
            writingScore = entity.writingScore,
            practiceTime = entity.practiceTime,
            lastUpdateTime = entity.lastUpdateTime
        )
    }
    
    /**
     * Model转Entity
     */
    private fun convertToStudyProgressEntity(progress: StudyProgress): StudyProgressEntity {
        return StudyProgressEntity(
            id = progress.id,
            paperId = progress.paperId,
            listeningCompleted = progress.listeningCompleted,
            readingCompleted = progress.readingCompleted,
            translationCompleted = progress.translationCompleted,
            writingCompleted = progress.writingCompleted,
            totalScore = progress.totalScore,
            listeningScore = progress.listeningScore,
            readingScore = progress.readingScore,
            translationScore = progress.translationScore,
            writingScore = progress.writingScore,
            practiceTime = progress.practiceTime,
            lastUpdateTime = progress.lastUpdateTime
        )
    }
}

