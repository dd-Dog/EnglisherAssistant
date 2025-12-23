package com.example.audiorepeator.util

import com.example.audiorepeator.model.Question
import com.example.audiorepeator.model.QuestionType
import com.example.audiorepeator.model.UserAnswer

/**
 * 自动打分工具类
 */
object ScoreCalculator {
    /**
     * 计算客观题得分（听力、阅读选择题）
     */
    fun calculateObjectiveScore(questions: List<Question>, userAnswers: List<UserAnswer>): Int {
        var totalScore = 0
        questions.forEach { question ->
            if (question.isMultipleChoice()) {
                val userAnswer = userAnswers.find { it.questionId == question.id }
                if (userAnswer != null && userAnswer.isCorrect) {
                    totalScore += question.score
                }
            }
        }
        return totalScore
    }
    
    /**
     * 计算听力部分得分
     */
    fun calculateListeningScore(listeningQuestions: List<Question>, userAnswers: List<UserAnswer>): Int {
        return calculateObjectiveScore(listeningQuestions, userAnswers)
    }
    
    /**
     * 计算阅读部分得分
     */
    fun calculateReadingScore(readingQuestions: List<Question>, userAnswers: List<UserAnswer>): Int {
        return calculateObjectiveScore(readingQuestions, userAnswers)
    }
    
    /**
     * 计算总得分
     */
    fun calculateTotalScore(
        listeningQuestions: List<Question>,
        readingQuestions: List<Question>,
        userAnswers: List<UserAnswer>
    ): Int {
        val listeningScore = calculateListeningScore(listeningQuestions, userAnswers)
        val readingScore = calculateReadingScore(readingQuestions, userAnswers)
        // 写作和翻译需要人工评分，这里返回客观题总分
        return listeningScore + readingScore
    }
    
    /**
     * 计算正确率
     */
    fun calculateAccuracy(questions: List<Question>, userAnswers: List<UserAnswer>): Float {
        if (questions.isEmpty()) return 0f
        var correctCount = 0
        questions.forEach { question ->
            if (question.isMultipleChoice()) {
                val userAnswer = userAnswers.find { it.questionId == question.id }
                if (userAnswer != null && userAnswer.isCorrect) {
                    correctCount++
                }
            }
        }
        return (correctCount.toFloat() / questions.size) * 100f
    }
}

