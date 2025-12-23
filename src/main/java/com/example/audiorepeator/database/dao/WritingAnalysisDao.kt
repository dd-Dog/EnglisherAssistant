package com.example.audiorepeator.database.dao

import androidx.room.*
import com.example.audiorepeator.database.entity.WritingAnalysisEntity
import kotlinx.coroutines.flow.Flow

/**
 * 写作解析数据访问对象
 */
@Dao
interface WritingAnalysisDao {
    /**
     * 插入写作解析
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalysis(analysis: WritingAnalysisEntity): Long
    
    /**
     * 更新写作解析
     */
    @Update
    suspend fun updateAnalysis(analysis: WritingAnalysisEntity)
    
    /**
     * 删除写作解析
     */
    @Delete
    suspend fun deleteAnalysis(analysis: WritingAnalysisEntity)
    
    /**
     * 根据试卷ID获取写作解析
     */
    @Query("SELECT * FROM writing_analyses WHERE paperId = :paperId")
    suspend fun getAnalysisByPaperId(paperId: Long): WritingAnalysisEntity?
    
    /**
     * 根据试卷ID获取写作解析（Flow）
     */
    @Query("SELECT * FROM writing_analyses WHERE paperId = :paperId")
    fun getAnalysisByPaperIdFlow(paperId: Long): Flow<WritingAnalysisEntity?>
    
    /**
     * 删除试卷的写作解析
     */
    @Query("DELETE FROM writing_analyses WHERE paperId = :paperId")
    suspend fun deleteAnalysisByPaperId(paperId: Long)
}

