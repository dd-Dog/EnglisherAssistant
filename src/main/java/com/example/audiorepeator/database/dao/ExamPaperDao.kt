package com.example.audiorepeator.database.dao

import androidx.room.*
import com.example.audiorepeator.database.entity.ExamPaperEntity
import com.example.audiorepeator.model.ExamType
import kotlinx.coroutines.flow.Flow

/**
 * 试卷数据访问对象
 */
@Dao
interface ExamPaperDao {
    /**
     * 获取所有试卷
     */
    @Query("SELECT * FROM exam_papers ORDER BY year DESC, type")
    fun getAllPapers(): Flow<List<ExamPaperEntity>>
    
    /**
     * 根据年份和类型获取试卷
     */
    @Query("SELECT * FROM exam_papers WHERE year = :year AND type = :type LIMIT 1")
    suspend fun getPaperByYearAndType(year: Int, type: ExamType): ExamPaperEntity?
    
    /**
     * 根据ID获取试卷
     */
    @Query("SELECT * FROM exam_papers WHERE id = :id")
    suspend fun getPaperById(id: Long): ExamPaperEntity?
    
    /**
     * 根据类型获取试卷列表
     */
    @Query("SELECT * FROM exam_papers WHERE type = :type ORDER BY year DESC")
    fun getPapersByType(type: ExamType): Flow<List<ExamPaperEntity>>
    
    /**
     * 根据年份获取试卷列表
     */
    @Query("SELECT * FROM exam_papers WHERE year = :year ORDER BY type")
    fun getPapersByYear(year: Int): Flow<List<ExamPaperEntity>>
    
    /**
     * 插入试卷
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaper(paper: ExamPaperEntity): Long
    
    /**
     * 批量插入试卷
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPapers(papers: List<ExamPaperEntity>)
    
    /**
     * 更新试卷
     */
    @Update
    suspend fun updatePaper(paper: ExamPaperEntity)
    
    /**
     * 删除试卷
     */
    @Delete
    suspend fun deletePaper(paper: ExamPaperEntity)
    
    /**
     * 获取试卷总数
     */
    @Query("SELECT COUNT(*) FROM exam_papers")
    suspend fun getPaperCount(): Int
    
    /**
     * 根据标题获取试卷
     */
    @Query("SELECT * FROM exam_papers WHERE title = :title LIMIT 1")
    suspend fun getPaperByTitle(title: String): ExamPaperEntity?
}

