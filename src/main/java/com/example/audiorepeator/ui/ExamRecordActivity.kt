package com.example.audiorepeator.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.repository.ExamRepository
import com.example.audiorepeator.database.repository.StudyProgressRepository
import com.example.audiorepeator.database.repository.UserAnswerRepository
import com.example.audiorepeator.databinding.ActivityExamRecordBinding
import com.example.audiorepeator.model.ExamPaper
import com.example.audiorepeator.model.QuestionType
import kotlinx.coroutines.launch

/**
 * 考试记录Activity
 * 显示试卷各部分的考试分数和总分
 */
class ExamRecordActivity : AppCompatActivity() {
    private lateinit var binding: ActivityExamRecordBinding
    private lateinit var examRepository: ExamRepository
    private lateinit var studyProgressRepository: StudyProgressRepository
    private lateinit var userAnswerRepository: UserAnswerRepository
    private var paperId: Long = 0
    private var section: String = ""  // "listening", "reading", "translation", "writing"
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExamRecordBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        paperId = intent.getLongExtra("paperId", 0)
        section = intent.getStringExtra("section") ?: ""
        
        val database = AppDatabase.getDatabase(this)
        examRepository = ExamRepository(database)
        studyProgressRepository = StudyProgressRepository(database)
        userAnswerRepository = UserAnswerRepository(database)
        
        setupUI()
        loadExamRecord()
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }
    }
    
    private fun loadExamRecord() {
        lifecycleScope.launch {
            val paper = examRepository.getFullPaperById(paperId)
            val progress = studyProgressRepository.getProgressByPaperId(paperId)
            
            paper?.let { p ->
                binding.tvTitle.text = p.getDisplayName()
                binding.tvSubtitle.text = p.title
                
                progress?.let { prog ->
                    // 显示总分分布
                    displayScoreDistribution(prog)
                    // 显示详细记录
                    displayRecord(p, prog, section)
                } ?: run {
                    binding.tvScoreDistribution.text = "未考试"
                    binding.tvRecord.text = "暂无考试记录"
                }
            }
        }
    }
    
    /**
     * 显示总分分布
     */
    private fun displayScoreDistribution(progress: com.example.audiorepeator.model.StudyProgress) {
        val distributionText = StringBuilder()
        
        distributionText.append("听力：")
        if (progress.listeningCompleted) {
            distributionText.append("${progress.listeningScore}分\n")
        } else {
            distributionText.append("未考试\n")
        }
        
        distributionText.append("阅读：")
        if (progress.readingCompleted) {
            distributionText.append("${progress.readingScore}分\n")
        } else {
            distributionText.append("未考试\n")
        }
        
        distributionText.append("翻译：")
        if (progress.translationCompleted) {
            distributionText.append("${progress.translationScore}分\n")
        } else {
            distributionText.append("未考试\n")
        }
        
        distributionText.append("写作：")
        if (progress.writingCompleted) {
            distributionText.append("${progress.writingScore}分\n")
        } else {
            distributionText.append("未考试\n")
        }
        
        distributionText.append("\n总分：${progress.totalScore}分")
        
        binding.tvScoreDistribution.text = distributionText.toString()
    }
    
    /**
     * 显示详细记录（具体题目和分数）
     */
    private suspend fun displayRecord(
        paper: ExamPaper,
        progress: com.example.audiorepeator.model.StudyProgress,
        section: String
    ) {
        val recordText = StringBuilder()
        
        when (section) {
            "listening" -> {
                binding.tvSectionTitle.text = "听力考试记录"
                binding.tvDetailTitle.text = "听力详细记录"
                displayQuestionDetails(paper.listeningQuestions, recordText)
            }
            "reading" -> {
                binding.tvSectionTitle.text = "阅读考试记录"
                binding.tvDetailTitle.text = "阅读详细记录"
                displayQuestionDetails(paper.readingQuestions, recordText)
            }
            "translation" -> {
                binding.tvSectionTitle.text = "翻译考试记录"
                binding.tvDetailTitle.text = "翻译详细记录"
                paper.translationQuestion?.let { question ->
                    recordText.append("第${question.number}题：")
                    val userAnswer = userAnswerRepository.getUserAnswerByQuestionId(question.id)
                    if (userAnswer != null) {
                        recordText.append("得分 ${if (userAnswer.isCorrect) question.score else 0}/${question.score}分")
                        recordText.append(if (userAnswer.isCorrect) " ✓\n" else " ✗\n")
                    } else {
                        recordText.append("未作答\n")
                    }
                } ?: recordText.append("暂无题目\n")
            }
            "writing" -> {
                binding.tvSectionTitle.text = "写作考试记录"
                binding.tvDetailTitle.text = "写作详细记录"
                paper.writingQuestion?.let { question ->
                    recordText.append("第${question.number}题：")
                    val userAnswer = userAnswerRepository.getUserAnswerByQuestionId(question.id)
                    if (userAnswer != null) {
                        recordText.append("得分 ${if (userAnswer.isCorrect) question.score else 0}/${question.score}分")
                        recordText.append(if (userAnswer.isCorrect) " ✓\n" else " ✗\n")
                    } else {
                        recordText.append("未作答\n")
                    }
                } ?: recordText.append("暂无题目\n")
            }
            else -> {
                binding.tvSectionTitle.text = "考试记录"
                binding.tvDetailTitle.text = "全部详细记录"
                recordText.append("听力部分：\n")
                displayQuestionDetails(paper.listeningQuestions, recordText)
                recordText.append("\n阅读部分：\n")
                displayQuestionDetails(paper.readingQuestions, recordText)
            }
        }
        
        if (recordText.isEmpty()) {
            recordText.append("暂无考试记录")
        }
        
        binding.tvRecord.text = recordText.toString()
    }
    
    /**
     * 显示题目详情
     */
    private suspend fun displayQuestionDetails(
        questions: List<com.example.audiorepeator.model.Question>,
        recordText: StringBuilder
    ) {
        questions.sortedBy { it.number }.forEach { question ->
            recordText.append("第${question.number}题：")
            val userAnswer = userAnswerRepository.getUserAnswerByQuestionId(question.id)
            if (userAnswer != null) {
                recordText.append("得分 ${if (userAnswer.isCorrect) question.score else 0}/${question.score}分")
                recordText.append(if (userAnswer.isCorrect) " ✓\n" else " ✗\n")
            } else {
                recordText.append("未作答\n")
            }
        }
    }
}

