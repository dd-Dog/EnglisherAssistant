package com.example.audiorepeator.database.dao

import androidx.room.*
import com.example.audiorepeator.database.entity.QuestionAnalysisEntity
import kotlinx.coroutines.flow.Flow

/**
 * 题目解析数据访问对象
 */
@Dao
interface QuestionAnalysisDao {
    /**
     * 插入解析
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalysis(analysis: QuestionAnalysisEntity): Long
    
    /**
     * 批量插入解析
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalyses(analyses: List<QuestionAnalysisEntity>)
    
    /**
     * 更新解析
     */
    @Update
    suspend fun updateAnalysis(analysis: QuestionAnalysisEntity)
    
    /**
     * 删除解析
     */
    @Delete
    suspend fun deleteAnalysis(analysis: QuestionAnalysisEntity)
    
    /**
     * 根据题目ID获取解析
     */
    @Query("SELECT * FROM question_analyses WHERE questionId = :questionId")
    suspend fun getAnalysisByQuestionId(questionId: Long): QuestionAnalysisEntity?
    
    /**
     * 根据题目ID获取解析（Flow）
     */
    @Query("SELECT * FROM question_analyses WHERE questionId = :questionId")
    fun getAnalysisByQuestionIdFlow(questionId: Long): Flow<QuestionAnalysisEntity?>
    
    /**
     * 根据题目ID列表批量获取解析
     */
    @Query("SELECT * FROM question_analyses WHERE questionId IN (:questionIds)")
    suspend fun getAnalysesByQuestionIds(questionIds: List<Long>): List<QuestionAnalysisEntity>
    
    /**
     * 删除题目的解析
     */
    @Query("DELETE FROM question_analyses WHERE questionId = :questionId")
    suspend fun deleteAnalysisByQuestionId(questionId: Long)
}

