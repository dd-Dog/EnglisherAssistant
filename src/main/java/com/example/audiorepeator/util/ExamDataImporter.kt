package com.example.audiorepeator.util

import android.content.Context
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.repository.ExamRepository
import com.example.audiorepeator.model.ExamPaper
import com.example.audiorepeator.model.ExamType
import com.example.audiorepeator.model.Question
import com.example.audiorepeator.model.QuestionType
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream

/**
 * 试卷数据导入工具
 */
class ExamDataImporter(private val context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val examRepository = ExamRepository(database)
    private val gson = Gson()
    
    /**
     * 从assets文件夹导入试卷数据（JSON格式）
     */
    suspend fun importFromAssets(fileName: String = "exam_papers.json"): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val inputStream: InputStream = context.assets.open(fileName)
                val json = inputStream.bufferedReader().use { it.readText() }
                val papers = parseJsonToExamPapers(json)
                examRepository.savePapers(papers)
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }
    
    /**
     * 从JSON字符串解析试卷数据
     */
    fun parseJsonToExamPapers(json: String): List<ExamPaper> {
        val listType = object : TypeToken<List<ExamPaperJson>>() {}.type
        val papersJson = gson.fromJson<List<ExamPaperJson>>(json, listType)
        return papersJson.map { it.toExamPaper() }
    }
    
    /**
     * 创建示例试卷数据（用于测试）
     */
    suspend fun createSampleData() {
        val samplePaper = ExamPaper(
            id = 0,
            year = 2023,
            type = ExamType.CET4,
            title = "2023年12月大学英语四级考试",
            listeningQuestions = listOf(
                Question(
                    id = 0,
                    paperId = 0,
                    type = QuestionType.LISTENING,
                    section = "Section A",
                    number = 1,
                    content = "What does the man suggest the woman do?",
                    options = listOf("A. Take a break", "B. Continue working", "C. Ask for help", "D. Change the topic"),
                    correctAnswer = "A",
                    explanation = "男士建议女士休息一下",
                    score = 1
                )
            ),
            readingQuestions = listOf(
                Question(
                    id = 0,
                    paperId = 0,
                    type = QuestionType.WORD_FILLING,
                    section = "Section A",
                    number = 1,
                    content = "选词填空题目",
                    options = listOf("A. option1", "B. option2", "C. option3", "D. option4"),
                    correctAnswer = "A",
                    explanation = "解析内容",
                    passage = "文章内容...",
                    score = 1
                )
            )
        )
        examRepository.savePaper(samplePaper)
    }
    
    /**
     * JSON数据模型（用于解析）
     */
    private data class ExamPaperJson(
        val year: Int,
        val type: String,
        val title: String,
        val listening: List<QuestionJson>,
        val reading: List<QuestionJson>,
        val translation: QuestionJson?,
        val writing: QuestionJson?
    ) {
        fun toExamPaper(): ExamPaper {
            return ExamPaper(
                id = 0,
                year = year,
                type = if (type == "CET4") ExamType.CET4 else ExamType.CET6,
                title = title,
                listeningQuestions = listening.map { it.toQuestion(QuestionType.LISTENING) },
                readingQuestions = reading.map { questionJson ->
                    val questionType = questionJson.type?.let { typeStr ->
                        when (typeStr.uppercase()) {
                            "WORD_FILLING" -> QuestionType.WORD_FILLING
                            "PARAGRAPH_MATCHING" -> QuestionType.PARAGRAPH_MATCHING
                            "READING_COMPREHENSION" -> QuestionType.READING_COMPREHENSION
                            else -> QuestionType.READING_COMPREHENSION
                        }
                    } ?: QuestionType.READING_COMPREHENSION
                    questionJson.toQuestion(questionType)
                },
                translationQuestion = translation?.toQuestion(QuestionType.TRANSLATION),
                writingQuestion = writing?.toQuestion(QuestionType.WRITING)
            )
        }
    }
    
    private data class QuestionJson(
        val section: String,
        val number: Int,
        val content: String,
        val options: List<String>?,
        val correctAnswer: String,
        val explanation: String?,
        val audioPath: String?,
        val audioStartTime: Long?,
        val audioEndTime: Long?,
        val passage: String?,
        val referenceAnswer: String?,
        val score: Int?,
        val type: String?
    ) {
        fun toQuestion(questionType: QuestionType): Question {
            return Question(
                id = 0,
                paperId = 0,
                type = questionType,
                section = section,
                number = number,
                content = content,
                options = options ?: emptyList(),
                correctAnswer = correctAnswer,
                explanation = explanation ?: "",
                audioPath = audioPath,
                audioStartTime = audioStartTime ?: 0L,
                audioEndTime = audioEndTime ?: 0L,
                passage = passage ?: "",
                referenceAnswer = referenceAnswer ?: "",
                score = score ?: 0
            )
        }
    }
    
    private fun String.toQuestionType(): QuestionType {
        return when (this.uppercase()) {
            "WORD_FILLING" -> QuestionType.WORD_FILLING
            "PARAGRAPH_MATCHING" -> QuestionType.PARAGRAPH_MATCHING
            "READING_COMPREHENSION" -> QuestionType.READING_COMPREHENSION
            else -> QuestionType.READING_COMPREHENSION
        }
    }
}

