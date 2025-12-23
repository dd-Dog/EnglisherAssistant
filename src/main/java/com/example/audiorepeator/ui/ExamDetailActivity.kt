package com.example.audiorepeator.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.audiorepeator.R
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.repository.ExamRepository
import com.example.audiorepeator.database.repository.StudyProgressRepository
import com.example.audiorepeator.databinding.ActivityExamDetailBinding
import com.example.audiorepeator.model.ExamPaper
import kotlinx.coroutines.launch

/**
 * 试卷详情Activity
 * 显示试卷各部分，可以选择进入练习
 */
class ExamDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityExamDetailBinding
    private lateinit var examRepository: ExamRepository
    private lateinit var studyProgressRepository: StudyProgressRepository
    private var paperId: Long = 0
    private var examPaper: ExamPaper? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExamDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        paperId = intent.getLongExtra("paperId", 0)
        
        val database = AppDatabase.getDatabase(this)
        examRepository = ExamRepository(database)
        studyProgressRepository = StudyProgressRepository(database)
        
        setupUI()
        loadExamPaper()
    }
    
    override fun onResume() {
        super.onResume()
        // 刷新总分分布，因为可能从练习界面返回，分数已更新
        lifecycleScope.launch {
            val progress = studyProgressRepository.getProgressByPaperId(paperId)
            if (progress != null) {
                displayScoreDistribution(progress)
                updateProgressUI(progress)
            } else {
                displayScoreDistribution(com.example.audiorepeator.model.StudyProgress(
                    id = 0,
                    paperId = paperId
                ))
            }
        }
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }
        
        // 听力练习
        binding.btnListening.setOnClickListener {
            examPaper?.let { paper ->
                showModeSelectionDialog { mode ->
                    val intent = Intent(this, ListeningPracticeActivity::class.java)
                    intent.putExtra("paperId", paper.id)
                    intent.putExtra("mode", mode)  // "exam" 或 "practice"
                    startActivity(intent)
                }
            }
        }
        
        // 阅读练习
        binding.btnReading.setOnClickListener {
            examPaper?.let { paper ->
                showModeSelectionDialog { mode ->
                    val intent = Intent(this, ReadingPracticeActivity::class.java)
                    intent.putExtra("paperId", paper.id)
                    intent.putExtra("mode", mode)
                    startActivity(intent)
                }
            }
        }
        
        // 翻译练习
        binding.btnTranslation.setOnClickListener {
            examPaper?.let { paper ->
                paper.translationQuestion?.let { question ->
                    showModeSelectionDialog { mode ->
                        val intent = Intent(this, TranslationPracticeActivity::class.java)
                        intent.putExtra("paperId", paper.id)
                        intent.putExtra("questionId", question.id)
                        intent.putExtra("mode", mode)
                        startActivity(intent)
                    }
                }
            }
        }
        
        // 写作练习
        binding.btnWriting.setOnClickListener {
            examPaper?.let { paper ->
                paper.writingQuestion?.let { question ->
                    showModeSelectionDialog { mode ->
                        val intent = Intent(this, WritingPracticeActivity::class.java)
                        intent.putExtra("paperId", paper.id)
                        intent.putExtra("questionId", question.id)
                        intent.putExtra("mode", mode)
                        startActivity(intent)
                    }
                }
            }
        }
        
        // 查看考试记录按钮
        binding.btnListeningRecord.setOnClickListener {
            val intent = Intent(this, ExamRecordActivity::class.java)
            intent.putExtra("paperId", paperId)
            intent.putExtra("section", "listening")
            startActivity(intent)
        }
        
        binding.btnReadingRecord.setOnClickListener {
            val intent = Intent(this, ExamRecordActivity::class.java)
            intent.putExtra("paperId", paperId)
            intent.putExtra("section", "reading")
            startActivity(intent)
        }
        
        binding.btnTranslationRecord.setOnClickListener {
            val intent = Intent(this, ExamRecordActivity::class.java)
            intent.putExtra("paperId", paperId)
            intent.putExtra("section", "translation")
            startActivity(intent)
        }
        
        binding.btnWritingRecord.setOnClickListener {
            val intent = Intent(this, ExamRecordActivity::class.java)
            intent.putExtra("paperId", paperId)
            intent.putExtra("section", "writing")
            startActivity(intent)
        }
    }
    
    private fun loadExamPaper() {
        lifecycleScope.launch {
            examPaper = examRepository.getFullPaperById(paperId)
            examPaper?.let { paper ->
                binding.tvTitle.text = paper.getDisplayName()
                binding.tvSubtitle.text = paper.title
                
                // 更新各部分按钮状态
                binding.btnListening.isEnabled = paper.listeningQuestions.isNotEmpty()
                binding.btnReading.isEnabled = paper.readingQuestions.isNotEmpty()
                binding.btnTranslation.isEnabled = paper.translationQuestion != null
                binding.btnWriting.isEnabled = paper.writingQuestion != null
                
                // 加载学习进度
                val progress = studyProgressRepository.getProgressByPaperId(paperId)
                if (progress != null) {
                    updateProgressUI(progress)
                } else {
                    // 没有进度数据时，显示默认的总分分布
                    displayScoreDistribution(com.example.audiorepeator.model.StudyProgress(
                        id = 0,
                        paperId = paperId
                    ))
                }
            }
        }
    }
    
    private fun updateProgressUI(progress: com.example.audiorepeator.model.StudyProgress) {
        // 更新各部分完成状态显示
        binding.btnListening.text = if (progress.listeningCompleted) "听力练习 ✓" else "听力练习"
        binding.btnReading.text = if (progress.readingCompleted) "阅读练习 ✓" else "阅读练习"
        binding.btnTranslation.text = if (progress.translationCompleted) "翻译练习 ✓" else "翻译练习"
        binding.btnWriting.text = if (progress.writingCompleted) "写作练习 ✓" else "写作练习"
        
        // 显示总体进度
        val progressPercent = progress.getProgress()
        binding.tvProgress?.text = "完成进度：$progressPercent%"
        
        // 显示总分分布
        displayScoreDistribution(progress)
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
     * 显示模式选择对话框
     */
    private fun showModeSelectionDialog(onModeSelected: (String) -> Unit) {
        android.app.AlertDialog.Builder(this)
            .setTitle("选择模式")
            .setItems(arrayOf("考试模式", "练习模式")) { _, which ->
                val mode = if (which == 0) "exam" else "practice"
                onModeSelected(mode)
            }
            .show()
    }
}

