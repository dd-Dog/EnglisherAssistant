package com.example.audiorepeator.database.dao

import androidx.room.*
import com.example.audiorepeator.database.entity.TranslationAnalysisEntity
import kotlinx.coroutines.flow.Flow

/**
 * 翻译解析数据访问对象
 */
@Dao
interface TranslationAnalysisDao {
    /**
     * 插入翻译解析
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalysis(analysis: TranslationAnalysisEntity): Long
    
    /**
     * 更新翻译解析
     */
    @Update
    suspend fun updateAnalysis(analysis: TranslationAnalysisEntity)
    
    /**
     * 删除翻译解析
     */
    @Delete
    suspend fun deleteAnalysis(analysis: TranslationAnalysisEntity)
    
    /**
     * 根据试卷ID获取翻译解析
     */
    @Query("SELECT * FROM translation_analyses WHERE paperId = :paperId")
    suspend fun getAnalysisByPaperId(paperId: Long): TranslationAnalysisEntity?
    
    /**
     * 根据试卷ID获取翻译解析（Flow）
     */
    @Query("SELECT * FROM translation_analyses WHERE paperId = :paperId")
    fun getAnalysisByPaperIdFlow(paperId: Long): Flow<TranslationAnalysisEntity?>
    
    /**
     * 删除试卷的翻译解析
     */
    @Query("DELETE FROM translation_analyses WHERE paperId = :paperId")
    suspend fun deleteAnalysisByPaperId(paperId: Long)
}

