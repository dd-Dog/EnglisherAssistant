package com.example.audiorepeator.database.dao

import androidx.room.*
import com.example.audiorepeator.database.entity.UserAnswerEntity
import kotlinx.coroutines.flow.Flow

/**
 * 用户答题记录数据访问对象
 */
@Dao
interface UserAnswerDao {
    /**
     * 根据试卷ID获取所有答题记录
     */
    @Query("SELECT * FROM user_answers WHERE paperId = :paperId ORDER BY answerTime")
    fun getUserAnswersByPaperId(paperId: Long): Flow<List<UserAnswerEntity>>
    
    /**
     * 根据题目ID获取答题记录
     */
    @Query("SELECT * FROM user_answers WHERE questionId = :questionId ORDER BY answerTime DESC LIMIT 1")
    suspend fun getUserAnswerByQuestionId(questionId: Long): UserAnswerEntity?
    
    /**
     * 根据试卷ID和题目ID获取答题记录
     */
    @Query("SELECT * FROM user_answers WHERE paperId = :paperId AND questionId = :questionId ORDER BY answerTime DESC LIMIT 1")
    suspend fun getUserAnswer(paperId: Long, questionId: Long): UserAnswerEntity?
    
    /**
     * 获取试卷的正确答题数
     */
    @Query("SELECT COUNT(*) FROM user_answers WHERE paperId = :paperId AND isCorrect = 1")
    suspend fun getCorrectCountByPaperId(paperId: Long): Int
    
    /**
     * 获取试卷的总答题数
     */
    @Query("SELECT COUNT(*) FROM user_answers WHERE paperId = :paperId")
    suspend fun getTotalAnswerCountByPaperId(paperId: Long): Int
    
    /**
     * 插入答题记录
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserAnswer(answer: UserAnswerEntity): Long
    
    /**
     * 批量插入答题记录
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserAnswers(answers: List<UserAnswerEntity>)
    
    /**
     * 更新答题记录
     */
    @Update
    suspend fun updateUserAnswer(answer: UserAnswerEntity)
    
    /**
     * 删除答题记录
     */
    @Delete
    suspend fun deleteUserAnswer(answer: UserAnswerEntity)
    
    /**
     * 删除试卷的所有答题记录
     */
    @Query("DELETE FROM user_answers WHERE paperId = :paperId")
    suspend fun deleteUserAnswersByPaperId(paperId: Long)
}

