package com.example.audiorepeator.database.dao

import androidx.room.*
import com.example.audiorepeator.database.entity.QuestionEntity
import com.example.audiorepeator.model.QuestionType
import kotlinx.coroutines.flow.Flow

/**
 * 题目数据访问对象
 */
@Dao
interface QuestionDao {
    /**
     * 根据试卷ID获取所有题目
     */
    @Query("SELECT * FROM questions WHERE paperId = :paperId ORDER BY type, number")
    fun getQuestionsByPaperId(paperId: Long): Flow<List<QuestionEntity>>
    
    /**
     * 根据试卷ID和题目类型获取题目
     */
    @Query("SELECT * FROM questions WHERE paperId = :paperId AND type = :type ORDER BY number")
    suspend fun getQuestionsByPaperIdAndType(paperId: Long, type: QuestionType): List<QuestionEntity>
    
    /**
     * 根据ID获取题目
     */
    @Query("SELECT * FROM questions WHERE id = :id")
    suspend fun getQuestionById(id: Long): QuestionEntity?
    
    /**
     * 根据试卷ID获取题目数量
     */
    @Query("SELECT COUNT(*) FROM questions WHERE paperId = :paperId")
    suspend fun getQuestionCountByPaperId(paperId: Long): Int
    
    /**
     * 插入题目
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestion(question: QuestionEntity): Long
    
    /**
     * 批量插入题目
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(questions: List<QuestionEntity>)
    
    /**
     * 更新题目
     */
    @Update
    suspend fun updateQuestion(question: QuestionEntity)
    
    /**
     * 删除题目
     */
    @Delete
    suspend fun deleteQuestion(question: QuestionEntity)
    
    /**
     * 删除试卷的所有题目
     */
    @Query("DELETE FROM questions WHERE paperId = :paperId")
    suspend fun deleteQuestionsByPaperId(paperId: Long)
}

