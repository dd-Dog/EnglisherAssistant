package com.example.audiorepeator.ui

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.repository.ExamRepository
import com.example.audiorepeator.database.repository.StudyProgressRepository
import com.example.audiorepeator.database.repository.UserAnswerRepository
import com.example.audiorepeator.databinding.ActivityWritingPracticeBinding
import com.example.audiorepeator.model.UserAnswer
import kotlinx.coroutines.launch

/**
 * 写作练习Activity
 */
class WritingPracticeActivity : AppCompatActivity() {
    private lateinit var binding: ActivityWritingPracticeBinding
    private lateinit var examRepository: ExamRepository
    private lateinit var userAnswerRepository: UserAnswerRepository
    private lateinit var studyProgressRepository: StudyProgressRepository
    private var paperId: Long = 0
    private var questionId: Long = 0
    private var startTime: Long = 0L
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWritingPracticeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        paperId = intent.getLongExtra("paperId", 0)
        questionId = intent.getLongExtra("questionId", 0)
        startTime = System.currentTimeMillis()
        
        val database = AppDatabase.getDatabase(this)
        examRepository = ExamRepository(database)
        userAnswerRepository = UserAnswerRepository(database)
        studyProgressRepository = StudyProgressRepository(database)
        
        setupUI()
        loadQuestion()
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }
        
        binding.etAnswer.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                updateWordCount()
            }
        })
        
        binding.btnSave.setOnClickListener {
            saveAnswer()
        }
        
        binding.btnShowReference.setOnClickListener {
            binding.layoutReference.visibility = if (binding.layoutReference.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        
        binding.btnSubmit.setOnClickListener {
            submitAnswer()
        }
    }
    
    private fun loadQuestion() {
        lifecycleScope.launch {
            val paper = examRepository.getFullPaperById(paperId)
            val question = paper?.writingQuestion
            
            question?.let { q ->
                questionId = q.id
                binding.tvQuestionContent.text = q.content
                binding.tvReferenceAnswer.text = q.referenceAnswer.ifEmpty { "暂无参考答案" }
                
                // 加载已保存的答案
                val savedAnswer = userAnswerRepository.getUserAnswerByQuestionId(q.id)
                savedAnswer?.let {
                    binding.etAnswer.setText(it.userAnswer)
                }
            }
        }
    }
    
    private fun updateWordCount() {
        val text = binding.etAnswer.text.toString()
        val wordCount = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size
        binding.tvWordCount.text = "字数：$wordCount"
    }
    
    private fun saveAnswer() {
        val answer = binding.etAnswer.text.toString()
        if (answer.isBlank()) {
            android.widget.Toast.makeText(this, "请输入内容", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        
        lifecycleScope.launch {
            val timeSpent = System.currentTimeMillis() - startTime
            val userAnswer = UserAnswer(
                id = 0,
                paperId = paperId,
                questionId = questionId,
                userAnswer = answer,
                isCorrect = false, // 写作题需要人工评分
                timeSpent = timeSpent
            )
            userAnswerRepository.saveUserAnswer(userAnswer)
            android.widget.Toast.makeText(this@WritingPracticeActivity, "已保存", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun submitAnswer() {
        saveAnswer()
        
        lifecycleScope.launch {
            // 更新学习进度
            var progress = studyProgressRepository.getProgressByPaperId(paperId)
            if (progress == null) {
                progress = com.example.audiorepeator.model.StudyProgress(
                    id = 0,
                    paperId = paperId,
                    writingCompleted = true
                )
            } else {
                progress = progress.copy(writingCompleted = true)
            }
            studyProgressRepository.saveProgress(progress)
            
            android.app.AlertDialog.Builder(this@WritingPracticeActivity)
                .setTitle("提交完成")
                .setMessage("您的答案已提交，写作题需要人工评分")
                .setPositiveButton("确定") { _, _ ->
                    finish()
                }
                .show()
        }
    }
}

