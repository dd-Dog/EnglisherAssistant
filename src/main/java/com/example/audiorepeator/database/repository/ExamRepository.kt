package com.example.audiorepeator.database.repository

import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.entity.*
import com.example.audiorepeator.model.ExamPaper
import com.example.audiorepeator.model.ExamType
import com.example.audiorepeator.model.ListeningUnit
import com.example.audiorepeator.model.Question
import com.example.audiorepeator.model.QuestionType
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 试卷数据仓库
 */
class ExamRepository(private val database: AppDatabase) {
    private val examPaperDao = database.examPaperDao()
    private val passageDao = database.passageDao()
    private val questionDao = database.questionDao()
    private val gson = Gson()
    
    /**
     * 获取所有试卷
     */
    fun getAllPapers(): Flow<List<ExamPaper>> {
        return examPaperDao.getAllPapers().map { entities ->
            entities.map { entity ->
                convertToExamPaper(entity)
            }
        }
    }
    
    /**
     * 根据年份和类型获取试卷
     */
    suspend fun getPaperByYearAndType(year: Int, type: ExamType): ExamPaper? {
        val entity = examPaperDao.getPaperByYearAndType(year, type) ?: return null
        return convertToExamPaper(entity)
    }
    
    /**
     * 根据ID获取完整试卷（包含所有题目）
     */
    suspend fun getFullPaperById(id: Long): ExamPaper? {
        val paperEntity = examPaperDao.getPaperById(id) ?: return null
        
        // 获取所有passages
        val passages = passageDao.getPassagesByPaperId(id)
        val passageMap = passages.associateBy { it.id }
        
        val listeningQuestions = questionDao.getQuestionsByPaperIdAndType(id, QuestionType.LISTENING)
        val wordFillingQuestions = questionDao.getQuestionsByPaperIdAndType(id, QuestionType.WORD_FILLING)
        val paragraphMatchingQuestions = questionDao.getQuestionsByPaperIdAndType(id, QuestionType.PARAGRAPH_MATCHING)
        val readingQuestions = questionDao.getQuestionsByPaperIdAndType(id, QuestionType.READING_COMPREHENSION)
        val translationQuestions = questionDao.getQuestionsByPaperIdAndType(id, QuestionType.TRANSLATION)
        val writingQuestions = questionDao.getQuestionsByPaperIdAndType(id, QuestionType.WRITING)
        
        return ExamPaper(
            id = paperEntity.id,
            year = paperEntity.year,
            type = paperEntity.type,
            title = paperEntity.title,
            listeningQuestions = listeningQuestions.map { convertToQuestion(it, passageMap) },
            readingQuestions = (wordFillingQuestions + paragraphMatchingQuestions + readingQuestions).map { convertToQuestion(it, passageMap) },
            translationQuestion = translationQuestions.firstOrNull()?.let { convertToQuestion(it, passageMap) },
            writingQuestion = writingQuestions.firstOrNull()?.let { convertToQuestion(it, passageMap) }
        )
    }
    
    /**
     * 保存试卷
     */
    suspend fun savePaper(paper: ExamPaper): Long {
        val paperId = examPaperDao.insertPaper(convertToExamPaperEntity(paper))
        
        // 保存所有题目
        val allQuestions = paper.listeningQuestions + paper.readingQuestions +
                          (paper.translationQuestion?.let { listOf(it) } ?: emptyList()) +
                          (paper.writingQuestion?.let { listOf(it) } ?: emptyList())
        
        questionDao.insertQuestions(allQuestions.map { convertToQuestionEntity(it, paperId) })
        
        return paperId
    }
    
    /**
     * 批量保存试卷
     */
    suspend fun savePapers(papers: List<ExamPaper>) {
        papers.forEach { savePaper(it) }
    }
    
    /**
     * 根据试卷ID获取听力单元列表（按Section分组）
     */
    suspend fun getListeningUnitsByPaperId(paperId: Long): List<ListeningUnit> {
        // 获取所有听力相关的passages
        val listeningPassages = passageDao.getPassagesByPaperIdAndTypeAndSection(
            paperId, 
            "LISTENING_CONVERSATION", 
            "Section A"
        ) + passageDao.getPassagesByPaperIdAndTypeAndSection(
            paperId, 
            "LISTENING_PASSAGE", 
            "Section B"
        ) + passageDao.getPassagesByPaperIdAndTypeAndSection(
            paperId, 
            "LISTENING_RECORDING", 
            "Section C"
        )
        
        // 获取所有听力题目
        val allListeningQuestions = questionDao.getQuestionsByPaperIdAndType(paperId, QuestionType.LISTENING)
        val questionMap = allListeningQuestions.groupBy { it.passageId }
        
        // 构建听力单元
        return listeningPassages.map { passage ->
            val questions = questionMap[passage.id]?.map { convertToQuestion(it, mapOf(passage.id to passage)) } ?: emptyList()
            ListeningUnit(
                passageId = passage.id,
                section = passage.section,
                title = passage.title,
                script = passage.script,
                audioPath = passage.audioPath,
                audioStartTime = passage.audioStartTime,
                audioEndTime = passage.audioEndTime,
                questions = questions.sortedBy { it.number }
            )
        }.sortedBy { it.section }
    }
    
    /**
     * Entity转Model
     */
    private fun convertToExamPaper(entity: ExamPaperEntity): ExamPaper {
        return ExamPaper(
            id = entity.id,
            year = entity.year,
            type = entity.type,
            title = entity.title
        )
    }
    
    /**
     * Model转Entity
     */
    private fun convertToExamPaperEntity(paper: ExamPaper): ExamPaperEntity {
        return ExamPaperEntity(
            id = paper.id,
            year = paper.year,
            type = paper.type,
            title = paper.title
        )
    }
    
    /**
     * Entity转Model
     */
    private fun convertToQuestion(entity: QuestionEntity, passageMap: Map<Long, PassageEntity> = emptyMap()): Question {
        val options = try {
            gson.fromJson(entity.options, Array<String>::class.java).toList()
        } catch (e: Exception) {
            emptyList()
        }
        
        // 如果有关联的passage，从passage中获取内容
        val passage = entity.passageId?.let { passageId ->
            passageMap[passageId]?.script ?: ""
        } ?: ""
        
        return Question(
            id = entity.id,
            paperId = entity.paperId,
            type = entity.type,
            section = entity.section,
            number = entity.number,
            content = entity.content,
            options = options,
            correctAnswer = entity.correctAnswer,
            explanation = entity.explanation,
            audioPath = entity.audioPath ?: entity.passageId?.let { passageMap[it]?.audioPath },
            audioStartTime = entity.audioStartTime.takeIf { it > 0 } ?: entity.passageId?.let { passageMap[it]?.audioStartTime ?: 0L } ?: 0L,
            audioEndTime = entity.audioEndTime.takeIf { it > 0 } ?: entity.passageId?.let { passageMap[it]?.audioEndTime ?: 0L } ?: 0L,
            passage = passage,
            referenceAnswer = entity.referenceAnswer,
            score = entity.score
        )
    }
    
    /**
     * Model转Entity
     * 注意：passage字段已移除，passage内容应存储在PassageEntity中
     * 此方法用于向后兼容，passageId需要单独设置
     */
    private fun convertToQuestionEntity(question: Question, paperId: Long, passageId: Long? = null): QuestionEntity {
        return QuestionEntity(
            id = question.id,
            paperId = paperId,
            passageId = passageId,
            type = question.type,
            section = question.section,
            number = question.number,
            content = question.content,
            options = gson.toJson(question.options),
            correctAnswer = question.correctAnswer,
            explanation = question.explanation,
            audioPath = question.audioPath,
            audioStartTime = question.audioStartTime,
            audioEndTime = question.audioEndTime,
            referenceAnswer = question.referenceAnswer,
            score = question.score
        )
    }
}

