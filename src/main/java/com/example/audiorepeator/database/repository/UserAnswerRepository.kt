package com.example.audiorepeator.database.repository

import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.entity.UserAnswerEntity
import com.example.audiorepeator.model.UserAnswer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 用户答题记录仓库
 */
class UserAnswerRepository(private val database: AppDatabase) {
    private val userAnswerDao = database.userAnswerDao()
    
    /**
     * 根据试卷ID获取所有答题记录
     */
    fun getUserAnswersByPaperId(paperId: Long): Flow<List<UserAnswer>> {
        return userAnswerDao.getUserAnswersByPaperId(paperId).map { entities ->
            entities.map { convertToUserAnswer(it) }
        }
    }
    
    /**
     * 根据题目ID获取答题记录
     */
    suspend fun getUserAnswerByQuestionId(questionId: Long): UserAnswer? {
        val entity = userAnswerDao.getUserAnswerByQuestionId(questionId) ?: return null
        return convertToUserAnswer(entity)
    }
    
    /**
     * 保存答题记录
     */
    suspend fun saveUserAnswer(answer: UserAnswer): Long {
        return userAnswerDao.insertUserAnswer(convertToUserAnswerEntity(answer))
    }
    
    /**
     * 批量保存答题记录
     */
    suspend fun saveUserAnswers(answers: List<UserAnswer>) {
        userAnswerDao.insertUserAnswers(answers.map { convertToUserAnswerEntity(it) })
    }
    
    /**
     * 获取试卷的正确答题数
     */
    suspend fun getCorrectCountByPaperId(paperId: Long): Int {
        return userAnswerDao.getCorrectCountByPaperId(paperId)
    }
    
    /**
     * 获取试卷的总答题数
     */
    suspend fun getTotalAnswerCountByPaperId(paperId: Long): Int {
        return userAnswerDao.getTotalAnswerCountByPaperId(paperId)
    }
    
    /**
     * Entity转Model
     */
    private fun convertToUserAnswer(entity: UserAnswerEntity): UserAnswer {
        return UserAnswer(
            id = entity.id,
            paperId = entity.paperId,
            questionId = entity.questionId,
            userAnswer = entity.userAnswer,
            isCorrect = entity.isCorrect,
            answerTime = entity.answerTime,
            timeSpent = entity.timeSpent
        )
    }
    
    /**
     * Model转Entity
     */
    private fun convertToUserAnswerEntity(answer: UserAnswer): UserAnswerEntity {
        return UserAnswerEntity(
            id = answer.id,
            paperId = answer.paperId,
            questionId = answer.questionId,
            userAnswer = answer.userAnswer,
            isCorrect = answer.isCorrect,
            answerTime = answer.answerTime,
            timeSpent = answer.timeSpent
        )
    }
}

