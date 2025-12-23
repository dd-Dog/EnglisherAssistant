package com.example.audiorepeator.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.audiorepeator.R
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.repository.ExamRepository
import com.example.audiorepeator.database.repository.UserAnswerRepository
import com.example.audiorepeator.databinding.ActivityReadingPracticeBinding
import com.example.audiorepeator.model.Question
import com.example.audiorepeator.model.QuestionType
import com.example.audiorepeator.model.UserAnswer
import com.example.audiorepeator.util.ScoreCalculator
import kotlinx.coroutines.launch

/**
 * 阅读练习Activity
 * 支持选词填空、段落匹配、精读三种题型
 */
class ReadingPracticeActivity : AppCompatActivity() {
    private lateinit var binding: ActivityReadingPracticeBinding
    private lateinit var examRepository: ExamRepository
    private lateinit var userAnswerRepository: UserAnswerRepository
    private var paperId: Long = 0
    private var readingQuestions: List<Question> = emptyList()
    private var currentQuestionIndex = 0
    private val userAnswers = mutableMapOf<Long, String>()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReadingPracticeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        paperId = intent.getLongExtra("paperId", 0)
        
        val database = AppDatabase.getDatabase(this)
        examRepository = ExamRepository(database)
        userAnswerRepository = UserAnswerRepository(database)
        
        setupUI()
        loadQuestions()
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }
        
        binding.btnPrevious.setOnClickListener {
            if (currentQuestionIndex > 0) {
                saveCurrentAnswer()
                currentQuestionIndex--
                showQuestion()
            }
        }
        
        binding.btnNext.setOnClickListener {
            saveCurrentAnswer()
            if (currentQuestionIndex < readingQuestions.size - 1) {
                currentQuestionIndex++
                showQuestion()
            } else {
                showResult()
            }
        }
        
        binding.btnShowAnswer.setOnClickListener {
            showAnswer()
        }
    }
    
    private fun loadQuestions() {
        lifecycleScope.launch {
            val paper = examRepository.getFullPaperById(paperId)
            readingQuestions = paper?.readingQuestions ?: emptyList()
            
            if (readingQuestions.isNotEmpty()) {
                showQuestion()
            } else {
                binding.tvEmpty.visibility = View.VISIBLE
                binding.layoutQuestion.visibility = View.GONE
            }
        }
    }
    
    private fun showQuestion() {
        if (currentQuestionIndex >= readingQuestions.size) return
        
        val question = readingQuestions[currentQuestionIndex]
        
        binding.tvQuestionNumber.text = "第 ${currentQuestionIndex + 1} 题 / 共 ${readingQuestions.size} 题"
        binding.tvQuestionType.text = when (question.type) {
            QuestionType.WORD_FILLING -> "选词填空"
            QuestionType.PARAGRAPH_MATCHING -> "段落匹配"
            QuestionType.READING_COMPREHENSION -> "阅读理解"
            else -> "阅读"
        }
        binding.tvQuestionContent.text = question.content
        
        // 显示文章（如果有）
        if (question.passage.isNotEmpty()) {
            binding.tvPassage.visibility = View.VISIBLE
            binding.tvPassage.text = question.passage
        } else {
            binding.tvPassage.visibility = View.GONE
        }
        
        // 根据题型显示不同的答题界面
        when (question.type) {
            QuestionType.WORD_FILLING, QuestionType.READING_COMPREHENSION -> {
                // 选择题：显示选项
                binding.radioGroupOptions.visibility = View.VISIBLE
                binding.radioGroupOptions.removeAllViews()
                question.options.forEachIndexed { index, option ->
                    val radioButton = android.widget.RadioButton(this)
                    radioButton.id = index
                    radioButton.text = option
                    radioButton.textSize = 16f
                    binding.radioGroupOptions.addView(radioButton)
                }
                
                // 恢复用户答案
                userAnswers[question.id]?.let { answer ->
                    val optionIndex = question.options.indexOf(answer)
                    if (optionIndex >= 0) {
                        binding.radioGroupOptions.check(optionIndex)
                    }
                }
            }
            QuestionType.PARAGRAPH_MATCHING -> {
                // 段落匹配：显示段落列表和选项
                binding.radioGroupOptions.visibility = View.VISIBLE
                binding.radioGroupOptions.removeAllViews()
                question.options.forEachIndexed { index, option ->
                    val radioButton = android.widget.RadioButton(this)
                    radioButton.id = index
                    radioButton.text = option
                    radioButton.textSize = 16f
                    binding.radioGroupOptions.addView(radioButton)
                }
                
                userAnswers[question.id]?.let { answer ->
                    val optionIndex = question.options.indexOf(answer)
                    if (optionIndex >= 0) {
                        binding.radioGroupOptions.check(optionIndex)
                    }
                }
            }
            else -> {
                binding.radioGroupOptions.visibility = View.GONE
            }
        }
        
        binding.btnPrevious.isEnabled = currentQuestionIndex > 0
        binding.btnNext.text = if (currentQuestionIndex == readingQuestions.size - 1) "完成" else "下一题"
        
        binding.layoutAnswer.visibility = View.GONE
    }
    
    private fun saveCurrentAnswer() {
        if (currentQuestionIndex >= readingQuestions.size) return
        
        val question = readingQuestions[currentQuestionIndex]
        val selectedId = binding.radioGroupOptions.checkedRadioButtonId
        if (selectedId != -1) {
            val selectedIndex = binding.radioGroupOptions.indexOfChild(
                binding.radioGroupOptions.findViewById(selectedId)
            )
            if (selectedIndex >= 0 && selectedIndex < question.options.size) {
                val userAnswer = question.options[selectedIndex]
                userAnswers[question.id] = userAnswer
                
                lifecycleScope.launch {
                    val isCorrect = userAnswer == question.correctAnswer
                    val userAnswerEntity = UserAnswer(
                        id = 0,
                        paperId = paperId,
                        questionId = question.id,
                        userAnswer = userAnswer,
                        isCorrect = isCorrect
                    )
                    userAnswerRepository.saveUserAnswer(userAnswerEntity)
                }
            }
        }
    }
    
    private fun showAnswer() {
        if (currentQuestionIndex >= readingQuestions.size) return
        
        val question = readingQuestions[currentQuestionIndex]
        binding.layoutAnswer.visibility = View.VISIBLE
        binding.tvCorrectAnswer.text = "正确答案：${question.correctAnswer}"
        binding.tvExplanation.text = question.explanation.ifEmpty { "暂无解析" }
    }
    
    private fun showResult() {
        saveCurrentAnswer()
        
        lifecycleScope.launch {
            val allUserAnswers = userAnswers.map { (questionId, answer) ->
                val question = readingQuestions.find { it.id == questionId } ?: return@map null
                UserAnswer(
                    id = 0,
                    paperId = paperId,
                    questionId = questionId,
                    userAnswer = answer,
                    isCorrect = answer == question.correctAnswer
                )
            }.filterNotNull()
            
            val score = ScoreCalculator.calculateReadingScore(readingQuestions, allUserAnswers)
            val totalScore = readingQuestions.sumOf { it.score }
            val accuracy = ScoreCalculator.calculateAccuracy(readingQuestions, allUserAnswers)
            
            android.app.AlertDialog.Builder(this@ReadingPracticeActivity)
                .setTitle("练习完成")
                .setMessage("得分：$score / $totalScore\n正确率：${String.format("%.1f", accuracy)}%")
                .setPositiveButton("确定") { _, _ ->
                    finish()
                }
                .show()
        }
    }
}

