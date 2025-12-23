package com.example.audiorepeator.util

import android.content.Context
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.entity.*
import com.example.audiorepeator.model.ExamPaper
import com.example.audiorepeator.model.ExamType
import com.example.audiorepeator.model.Question
import com.example.audiorepeator.model.QuestionType
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 试卷数据导入工具 V2
 * 支持层级JSON结构（passage -> questions）
 */
class ExamDataImporterV2(private val context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val examPaperDao = database.examPaperDao()
    private val passageDao = database.passageDao()
    private val questionDao = database.questionDao()
    private val questionAnalysisDao = database.questionAnalysisDao()
    private val writingAnalysisDao = database.writingAnalysisDao()
    private val translationAnalysisDao = database.translationAnalysisDao()
    private val gson = Gson()
    
    /**
     * 从JSON字符串导入试卷数据（新格式）
     */
    suspend fun importFromJson(json: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val paperJson = gson.fromJson(json, ExamPaperJson::class.java)
                val paperId = savePaperFromJson(paperJson)
                paperId > 0
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }
    
    /**
     * 从JSON字符串导入试卷数据，返回paperId
     */
    suspend fun importFromJsonWithId(json: String): Long {
        return withContext(Dispatchers.IO) {
            try {
                val paperJson = gson.fromJson(json, ExamPaperJson::class.java)
                savePaperFromJson(paperJson)
            } catch (e: Exception) {
                e.printStackTrace()
                -1L
            }
        }
    }
    
    /**
     * 从JSON字符串导入解析数据
     */
    suspend fun importAnalysisFromJson(json: String, paperId: Long): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val analysisJson = gson.fromJson(json, AnalysisJson::class.java)
                saveAnalysisFromJson(analysisJson, paperId)
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }
    
    /**
     * 保存试卷数据
     */
    private suspend fun savePaperFromJson(paperJson: ExamPaperJson): Long {
        // 1. 保存试卷基本信息
        val paperEntity = ExamPaperEntity(
            id = 0,
            year = paperJson.year,
            type = if (paperJson.type == "CET4") ExamType.CET4 else ExamType.CET6,
            title = paperJson.title
        )
        val paperId = examPaperDao.insertPaper(paperEntity)
        
        // 2. 保存听力部分
        paperJson.listening?.let { listening ->
            listening.sectionA?.conversations?.forEach { conv ->
                val passageId = savePassage(
                    paperId = paperId,
                    type = "LISTENING_CONVERSATION",
                    section = "Section A",
                    passageId = conv.id,
                    title = conv.title,
                    script = conv.script ?: "",
                    audioPath = conv.audioPath,
                    audioStartTime = conv.audioStartTime ?: 0L,
                    audioEndTime = conv.audioEndTime ?: 0L
                )
                conv.questions?.forEach { q ->
                    saveQuestion(paperId, passageId, QuestionType.LISTENING, "Section A", q)
                }
            }
            
            listening.sectionB?.passages?.forEach { passage ->
                val passageId = savePassage(
                    paperId = paperId,
                    type = "LISTENING_PASSAGE",
                    section = "Section B",
                    passageId = passage.id,
                    title = passage.title,
                    script = passage.script ?: "",
                    audioPath = passage.audioPath,
                    audioStartTime = passage.audioStartTime ?: 0L,
                    audioEndTime = passage.audioEndTime ?: 0L
                )
                passage.questions?.forEach { q ->
                    saveQuestion(paperId, passageId, QuestionType.LISTENING, "Section B", q)
                }
            }
            
            listening.sectionC?.recordings?.forEach { recording ->
                val passageId = savePassage(
                    paperId = paperId,
                    type = "LISTENING_RECORDING",
                    section = "Section C",
                    passageId = recording.id,
                    title = recording.title,
                    script = recording.script ?: "",
                    audioPath = recording.audioPath,
                    audioStartTime = recording.audioStartTime ?: 0L,
                    audioEndTime = recording.audioEndTime ?: 0L
                )
                recording.questions?.forEach { q ->
                    saveQuestion(paperId, passageId, QuestionType.LISTENING, "Section C", q)
                }
            }
        }
        
        // 3. 保存阅读部分
        paperJson.reading?.let { reading ->
            // Section A: 选词填空
            reading.sectionA?.let { sectionA ->
                val passageId = savePassage(
                    paperId = paperId,
                    type = "READING_PASSAGE",
                    section = "Section A",
                    passageId = "sectionA",
                    title = sectionA.title,
                    script = sectionA.passage ?: "",
                    wordBank = gson.toJson(sectionA.wordBank),
                    directions = sectionA.directions
                )
                sectionA.blanks?.forEach { blank ->
                    saveQuestion(
                        paperId = paperId,
                        passageId = passageId,
                        type = QuestionType.WORD_FILLING,
                        section = "Section A",
                        blankJson = blank,
                        position = blank.position
                    )
                }
            }
            
            // Section B: 段落匹配
            reading.sectionB?.let { sectionB ->
                val passageId = savePassage(
                    paperId = paperId,
                    type = "READING_PARAGRAPH_MATCHING",
                    section = "Section B",
                    passageId = "sectionB",
                    title = sectionB.title,
                    script = sectionB.passage ?: "",
                    paragraphs = gson.toJson(sectionB.paragraphs),
                    directions = sectionB.directions
                )
                sectionB.statements?.forEach { statement ->
                    saveQuestion(
                        paperId = paperId,
                        passageId = passageId,
                        type = QuestionType.PARAGRAPH_MATCHING,
                        section = "Section B",
                        statementJson = statement
                    )
                }
            }
            
            // Section C: 仔细阅读
            reading.sectionC?.passages?.forEach { passage ->
                val passageId = savePassage(
                    paperId = paperId,
                    type = "READING_PASSAGE",
                    section = "Section C",
                    passageId = passage.id,
                    title = passage.title,
                    script = passage.passage ?: ""
                )
                passage.questions?.forEach { q ->
                    saveQuestion(paperId, passageId, QuestionType.READING_COMPREHENSION, "Section C", q)
                }
            }
        }
        
        // 4. 保存写作和翻译（独立题目，无passage）
        paperJson.writing?.let { writing ->
            saveQuestion(paperId, null, QuestionType.WRITING, "Part I", writing)
        }
        
        paperJson.translation?.let { translation ->
            saveQuestion(paperId, null, QuestionType.TRANSLATION, "Part IV", translation)
        }
        
        return paperId
    }
    
    /**
     * 保存Passage
     */
    private suspend fun savePassage(
        paperId: Long,
        type: String,
        section: String,
        passageId: String,
        title: String? = null,
        script: String = "",
        wordBank: String? = null,
        paragraphs: String? = null,
        directions: String? = null,
        audioPath: String? = null,
        audioStartTime: Long = 0L,
        audioEndTime: Long = 0L
    ): Long {
        val passageEntity = PassageEntity(
            id = 0,
            paperId = paperId,
            type = type,
            section = section,
            passageId = passageId,
            title = title,
            script = script,
            wordBank = wordBank,
            paragraphs = paragraphs,
            directions = directions,
            audioPath = audioPath,
            audioStartTime = audioStartTime,
            audioEndTime = audioEndTime
        )
        return passageDao.insertPassage(passageEntity)
    }
    
    /**
     * 保存Question（通用方法）
     */
    private suspend fun saveQuestion(
        paperId: Long,
        passageId: Long?,
        type: QuestionType,
        section: String,
        number: Int,
        content: String? = null,
        options: List<String>? = null,
        correctAnswer: String? = null,
        explanation: String? = null,
        audioPath: String? = null,
        audioStartTime: Long? = null,
        audioEndTime: Long? = null,
        referenceAnswer: String? = null,
        score: Int? = null,
        position: String? = null,
        word: String? = null,
        paragraphLetter: String? = null
    ) {
        val questionEntity = QuestionEntity(
            id = 0,
            paperId = paperId,
            passageId = passageId,
            type = type,
            section = section,
            number = number,
            content = content ?: "",
            options = gson.toJson(options ?: emptyList<String>()),
            correctAnswer = correctAnswer ?: "",
            explanation = explanation ?: "",
            audioPath = audioPath,
            audioStartTime = audioStartTime ?: 0L,
            audioEndTime = audioEndTime ?: 0L,
            referenceAnswer = referenceAnswer ?: "",
            score = score ?: 0,
            position = position,
            word = word,
            paragraphLetter = paragraphLetter
        )
        questionDao.insertQuestion(questionEntity)
    }
    
    /**
     * 保存Question（从QuestionJson）
     */
    private suspend fun saveQuestion(
        paperId: Long,
        passageId: Long?,
        type: QuestionType,
        section: String,
        questionJson: QuestionJson
    ) {
        saveQuestion(
            paperId = paperId,
            passageId = passageId,
            type = type,
            section = section,
            number = questionJson.number,
            content = questionJson.content,
            options = questionJson.options,
            correctAnswer = questionJson.correctAnswer,
            explanation = questionJson.explanation,
            audioPath = questionJson.audioPath,
            audioStartTime = questionJson.audioStartTime,
            audioEndTime = questionJson.audioEndTime,
            referenceAnswer = questionJson.referenceAnswer,
            score = questionJson.score,
            position = questionJson.position,
            word = questionJson.word,
            paragraphLetter = questionJson.paragraphLetter
        )
    }
    
    /**
     * 保存Question（从BlankJson - 选词填空）
     */
    private suspend fun saveQuestion(
        paperId: Long,
        passageId: Long?,
        type: QuestionType,
        section: String,
        blankJson: BlankJson,
        position: String? = null
    ) {
        saveQuestion(
            paperId = paperId,
            passageId = passageId,
            type = type,
            section = section,
            number = blankJson.number,
            content = blankJson.content,
            options = blankJson.options,
            correctAnswer = blankJson.correctAnswer,
            explanation = blankJson.explanation,
            score = blankJson.score,
            position = position ?: blankJson.position
        )
    }
    
    /**
     * 保存Question（从StatementJson - 段落匹配）
     */
    private suspend fun saveQuestion(
        paperId: Long,
        passageId: Long?,
        type: QuestionType,
        section: String,
        statementJson: StatementJson
    ) {
        saveQuestion(
            paperId = paperId,
            passageId = passageId,
            type = type,
            section = section,
            number = statementJson.number,
            content = statementJson.content,
            options = statementJson.options,
            correctAnswer = statementJson.correctAnswer,
            explanation = statementJson.explanation,
            score = statementJson.score
        )
    }
    
    /**
     * 保存Question（从WritingJson - 写作）
     */
    private suspend fun saveQuestion(
        paperId: Long,
        passageId: Long?,
        type: QuestionType,
        section: String,
        writingJson: WritingJson
    ) {
        saveQuestion(
            paperId = paperId,
            passageId = passageId,
            type = type,
            section = section,
            number = writingJson.number ?: 1,
            content = writingJson.content,
            referenceAnswer = writingJson.referenceAnswer,
            explanation = writingJson.explanation,
            score = writingJson.score
        )
    }
    
    /**
     * 保存Question（从TranslationJson - 翻译）
     */
    private suspend fun saveQuestion(
        paperId: Long,
        passageId: Long?,
        type: QuestionType,
        section: String,
        translationJson: TranslationJson
    ) {
        saveQuestion(
            paperId = paperId,
            passageId = passageId,
            type = type,
            section = section,
            number = translationJson.number ?: 1,
            content = translationJson.content,
            referenceAnswer = translationJson.referenceAnswer,
            explanation = translationJson.explanation,
            score = translationJson.score
        )
    }
    
    /**
     * 保存解析数据
     * 注意：由于解析JSON结构复杂（使用Map<String, Any>），这里使用JsonObject手动解析
     */
    private suspend fun saveAnalysisFromJson(analysisJson: AnalysisJson, paperId: Long) {
        // 将analysisJson转换为JsonObject以便手动解析
        val jsonString = gson.toJson(analysisJson)
        val jsonObject = JsonParser.parseString(jsonString).asJsonObject
        
        // 1. 处理听力部分的script和题目解析
        jsonObject.getAsJsonObject("listening")?.let { listening ->
            // Section A: 对话
            listening.getAsJsonObject("sectionA")?.let { sectionA ->
                sectionA.keySet().forEach { convKey ->
                    val convObj = sectionA.getAsJsonObject(convKey)
                    // 更新Passage的script
                    convObj.get("script")?.asString?.let { script ->
                        val passage = passageDao.getPassageByPaperIdAndPassageId(paperId, convKey)
                        passage?.let {
                            passageDao.updatePassage(it.copy(script = script))
                        }
                    }
                    // 处理题目解析
                    convObj.keySet().forEach { key ->
                        if (key != "script" && key.matches(Regex("\\d+"))) {
                            val questionNum = key.toInt()
                            val questionObj = convObj.getAsJsonObject(key)
                            saveQuestionAnalysis(paperId, questionNum, questionObj)
                        }
                    }
                }
            }
            // Section B: 短文
            listening.getAsJsonObject("sectionB")?.let { sectionB ->
                sectionB.keySet().forEach { passageKey ->
                    val passageObj = sectionB.getAsJsonObject(passageKey)
                    passageObj.get("script")?.asString?.let { script ->
                        val passage = passageDao.getPassageByPaperIdAndPassageId(paperId, passageKey)
                        passage?.let {
                            passageDao.updatePassage(it.copy(script = script))
                        }
                    }
                    passageObj.keySet().forEach { key ->
                        if (key != "script" && key.matches(Regex("\\d+"))) {
                            val questionNum = key.toInt()
                            val questionObj = passageObj.getAsJsonObject(key)
                            saveQuestionAnalysis(paperId, questionNum, questionObj)
                        }
                    }
                }
            }
            // Section C: 录音
            listening.getAsJsonObject("sectionC")?.let { sectionC ->
                sectionC.keySet().forEach { recordingKey ->
                    val recordingObj = sectionC.getAsJsonObject(recordingKey)
                    recordingObj.get("script")?.asString?.let { script ->
                        val passage = passageDao.getPassageByPaperIdAndPassageId(paperId, recordingKey)
                        passage?.let {
                            passageDao.updatePassage(it.copy(script = script))
                        }
                    }
                    recordingObj.keySet().forEach { key ->
                        if (key != "script" && key.matches(Regex("\\d+"))) {
                            val questionNum = key.toInt()
                            val questionObj = recordingObj.getAsJsonObject(key)
                            saveQuestionAnalysis(paperId, questionNum, questionObj)
                        }
                    }
                }
            }
        }
        
        // 2. 处理阅读部分的题目解析
        jsonObject.getAsJsonObject("reading")?.let { reading ->
            // Section A: 选词填空
            reading.getAsJsonObject("sectionA")?.let { sectionA ->
                sectionA.keySet().forEach { key ->
                    if (key.matches(Regex("\\d+"))) {
                        val questionNum = key.toInt()
                        val questionObj = sectionA.getAsJsonObject(key)
                        saveQuestionAnalysis(paperId, questionNum, questionObj, isWordFilling = true)
                    }
                }
            }
            // Section B: 段落匹配
            reading.getAsJsonObject("sectionB")?.let { sectionB ->
                sectionB.keySet().forEach { key ->
                    if (key.matches(Regex("\\d+"))) {
                        val questionNum = key.toInt()
                        val questionObj = sectionB.getAsJsonObject(key)
                        saveQuestionAnalysis(paperId, questionNum, questionObj)
                    }
                }
            }
            // Section C: 仔细阅读
            reading.getAsJsonObject("sectionC")?.let { sectionC ->
                sectionC.getAsJsonObject("passage1")?.let { passage1 ->
                    passage1.keySet().forEach { key ->
                        if (key.matches(Regex("\\d+"))) {
                            val questionNum = key.toInt()
                            val questionObj = passage1.getAsJsonObject(key)
                            saveQuestionAnalysis(paperId, questionNum, questionObj)
                        }
                    }
                }
                sectionC.getAsJsonObject("passage2")?.let { passage2 ->
                    passage2.keySet().forEach { key ->
                        if (key.matches(Regex("\\d+"))) {
                            val questionNum = key.toInt()
                            val questionObj = passage2.getAsJsonObject(key)
                            saveQuestionAnalysis(paperId, questionNum, questionObj)
                        }
                    }
                }
            }
        }
        
        // 3. 处理写作解析
        jsonObject.getAsJsonObject("writing")?.let { writing ->
            val writingAnalysis = WritingAnalysisEntity(
                id = 0,
                paperId = paperId,
                referenceEssay = writing.getAsJsonObject("referenceEssay")?.get("text")?.asString ?: "",
                translation = writing.getAsJsonObject("referenceEssay")?.get("translation")?.asString ?: "",
                structureAnalysis = gson.toJson(writing.get("structureAnalysis")),
                usefulExpressions = gson.toJson(writing.get("usefulExpressions")),
                writingPatterns = gson.toJson(writing.get("writingPatterns"))
            )
            writingAnalysisDao.insertAnalysis(writingAnalysis)
        }
        
        // 4. 处理翻译解析
        jsonObject.getAsJsonObject("translation")?.let { translation ->
            val translationAnalysis = TranslationAnalysisEntity(
                id = 0,
                paperId = paperId,
                referenceTranslation = translation.get("referenceTranslation")?.asString ?: "",
                keyWords = gson.toJson(translation.get("keyWords")),
                translationPoints = gson.toJson(translation.get("translationPoints"))
            )
            translationAnalysisDao.insertAnalysis(translationAnalysis)
        }
    }
    
    /**
     * 保存题目解析
     */
    private suspend fun saveQuestionAnalysis(
        paperId: Long,
        questionNumber: Int,
        questionObj: JsonObject,
        isWordFilling: Boolean = false
    ) {
        // 根据paperId和questionNumber查找题目
        val questions = questionDao.getQuestionsByPaperIdAndType(paperId, QuestionType.LISTENING)
        val question = questions.find { it.number == questionNumber }
            ?: questionDao.getQuestionsByPaperIdAndType(paperId, QuestionType.READING_COMPREHENSION).find { it.number == questionNumber }
            ?: questionDao.getQuestionsByPaperIdAndType(paperId, QuestionType.WORD_FILLING).find { it.number == questionNumber }
            ?: questionDao.getQuestionsByPaperIdAndType(paperId, QuestionType.PARAGRAPH_MATCHING).find { it.number == questionNumber }
        
        question?.let { q ->
            // 更新题目的内容和正确答案
            var updatedQuestion = q
            questionObj.get("question")?.asString?.let { questionContent ->
                // 如果题目内容为空，从解析JSON中更新
                if (q.content.isEmpty() && questionContent.isNotEmpty()) {
                    updatedQuestion = updatedQuestion.copy(content = questionContent)
                }
            }
            questionObj.get("correctAnswer")?.asString?.let { correctAnswer ->
                updatedQuestion = updatedQuestion.copy(correctAnswer = correctAnswer)
            }
            
            // 如果有更新，保存到数据库
            if (updatedQuestion != q) {
                questionDao.updateQuestion(updatedQuestion)
            }
            
            // 保存解析
            val analysisObj = questionObj.getAsJsonObject("analysis")
            if (analysisObj != null) {
                val analysis = QuestionAnalysisEntity(
                    id = 0,
                    questionId = q.id,
                    keyClue = analysisObj.get("keyClue")?.asString ?: "",
                    reason = analysisObj.get("reason")?.asString ?: "",
                    detailedExplanation = analysisObj.get("detailedExplanation")?.asString ?: "",
                    grammarAnalysis = if (isWordFilling) analysisObj.get("grammar")?.asString else null,
                    semanticAnalysis = if (isWordFilling) analysisObj.get("semantic")?.asString else null
                )
                questionAnalysisDao.insertAnalysis(analysis)
            }
        }
    }
    
    // JSON数据模型
    private data class ExamPaperJson(
        val paperId: String?,
        val content_type: String?,
        val year: Int,
        val month: Int?,
        val index: Int?,
        val type: String,
        val title: String,
        val writing: WritingJson?,
        val listening: ListeningJson?,
        val reading: ReadingJson?,
        val translation: TranslationJson?
    )
    
    private data class ListeningJson(
        val sectionA: ListeningSectionA?,
        val sectionB: ListeningSectionB?,
        val sectionC: ListeningSectionC?
    )
    
    private data class ListeningSectionA(
        val conversations: List<ConversationJson>?
    )
    
    private data class ConversationJson(
        val id: String,
        val title: String?,
        val script: String?,
        val audioPath: String?,
        val audioStartTime: Long?,
        val audioEndTime: Long?,
        val questions: List<QuestionJson>?
    )
    
    private data class ListeningSectionB(
        val passages: List<PassageJson>?
    )
    
    private data class ListeningSectionC(
        val recordings: List<RecordingJson>?
    )
    
    private data class PassageJson(
        val id: String,
        val title: String?,
        val script: String?,
        val passage: String?,
        val audioPath: String?,
        val audioStartTime: Long?,
        val audioEndTime: Long?,
        val questions: List<QuestionJson>?
    )
    
    private data class RecordingJson(
        val id: String,
        val title: String?,
        val script: String?,
        val audioPath: String?,
        val audioStartTime: Long?,
        val audioEndTime: Long?,
        val questions: List<QuestionJson>?
    )
    
    private data class ReadingJson(
        val sectionA: ReadingSectionA?,
        val sectionB: ReadingSectionB?,
        val sectionC: ReadingSectionC?
    )
    
    private data class ReadingSectionA(
        val title: String?,
        val directions: String?,
        val passage: String?,
        val wordBank: List<String>?,
        val blanks: List<BlankJson>?
    )
    
    private data class BlankJson(
        val number: Int,
        val position: String?,
        val content: String? = null,
        val options: List<String>? = null,
        val correctAnswer: String?,
        val explanation: String?,
        val score: Int?
    )
    
    private data class ReadingSectionB(
        val title: String?,
        val directions: String?,
        val passage: String?,
        val paragraphs: List<ParagraphJson>?,
        val statements: List<StatementJson>?
    )
    
    private data class ParagraphJson(
        val letter: String,
        val content: String
    )
    
    private data class StatementJson(
        val number: Int,
        val content: String?,
        val options: List<String>? = null,
        val correctAnswer: String?,
        val explanation: String?,
        val score: Int?
    )
    
    private data class ReadingSectionC(
        val passages: List<PassageJson>?
    )
    
    private data class WritingJson(
        val section: String?,
        val number: Int?,
        val content: String?,
        val referenceAnswer: String?,
        val explanation: String?,
        val score: Int?
    )
    
    private data class TranslationJson(
        val section: String?,
        val number: Int?,
        val content: String?,
        val referenceAnswer: String?,
        val explanation: String?,
        val score: Int?
    )
    
    private data class QuestionJson(
        val number: Int,
        val content: String?,
        val options: List<String>?,
        val correctAnswer: String?,
        val explanation: String?,
        val audioPath: String?,
        val audioStartTime: Long?,
        val audioEndTime: Long?,
        val referenceAnswer: String?,
        val score: Int?,
        val position: String? = null,
        val word: String? = null,
        val paragraphLetter: String? = null
    )
    
    private data class AnalysisJson(
        val paperId: String?,
        val content_type: String?,
        val year: Int,
        val month: Int?,
        val index: Int?,
        val type: String,
        val title: String,
        val writing: WritingAnalysisJson?,
        val listening: ListeningAnalysisJson?,
        val reading: ReadingAnalysisJson?,
        val translation: TranslationAnalysisJson?
    )
    
    private data class WritingAnalysisJson(
        val referenceEssay: ReferenceEssayJson?,
        val structureAnalysis: List<StructureAnalysisJson>?,
        val usefulExpressions: List<UsefulExpressionJson>?,
        val writingPatterns: List<WritingPatternJson>?
    )
    
    private data class ReferenceEssayJson(
        val text: String?,
        val translation: String?
    )
    
    private data class StructureAnalysisJson(
        val part: String?,
        val comment: String?
    )
    
    private data class UsefulExpressionJson(
        val expression: String?,
        val meaning: String?
    )
    
    private data class WritingPatternJson(
        val pattern: String?,
        val meaning: String?,
        val usage: String?
    )
    
    private data class ListeningAnalysisJson(
        val sectionA: Map<String, Any>?,
        val sectionB: Map<String, Any>?,
        val sectionC: Map<String, Any>?
    )
    
    private data class ReadingAnalysisJson(
        val sectionA: Map<String, Any>?,
        val sectionB: Map<String, Any>?,
        val sectionC: Map<String, Any>?
    )
    
    private data class TranslationAnalysisJson(
        val referenceTranslation: String?,
        val keyWords: List<KeyWordJson>?,
        val translationPoints: List<TranslationPointJson>?
    )
    
    private data class KeyWordJson(
        val chinese: String?,
        val english: String?
    )
    
    private data class TranslationPointJson(
        val sentence: String?,
        val translation: String?,
        val points: String?
    )
}

