package com.example.audiorepeator.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.view.LayoutInflater
import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.audiorepeator.R
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.dao.QuestionAnalysisDao
import com.example.audiorepeator.database.entity.QuestionAnalysisEntity
import com.example.audiorepeator.database.repository.ExamRepository
import com.example.audiorepeator.database.repository.StudyProgressRepository
import com.example.audiorepeator.database.repository.UserAnswerRepository
import com.example.audiorepeator.databinding.ActivityListeningPracticeBinding
import com.example.audiorepeator.databinding.ItemListeningQuestionBinding
import com.example.audiorepeator.model.ExamType
import com.example.audiorepeator.model.ListeningUnit
import com.example.audiorepeator.model.Question
import com.example.audiorepeator.model.Song
import com.example.audiorepeator.model.UserAnswer
import com.example.audiorepeator.service.MusicService
import com.example.audiorepeator.util.AssetAudioHelper
import com.example.audiorepeator.util.ScoreCalculator
import kotlinx.coroutines.launch

/**
 * 听力练习Activity
 * 改进：按Section分组，每个对话/短文和相关题目放在一个界面
 */
class ListeningPracticeActivity : AppCompatActivity() {
    private lateinit var binding: ActivityListeningPracticeBinding
    private lateinit var examRepository: ExamRepository
    private lateinit var userAnswerRepository: UserAnswerRepository
    private lateinit var studyProgressRepository: StudyProgressRepository
    private lateinit var questionAnalysisDao: QuestionAnalysisDao
    private var paperId: Long = 0
    private var mode: String = "practice"  // "exam" 或 "practice"
    private var examType: ExamType = ExamType.CET6
    private var listeningUnits: List<ListeningUnit> = emptyList()
    private var currentUnitIndex = 0
    private val userAnswers = mutableMapOf<Long, String>()  // questionId -> userAnswer
    private val questionViews = mutableMapOf<Long, View>()  // questionId -> view
    private var countDownTimer: CountDownTimer? = null
    private var isTimeUp = false
    private var answerTimeLimit: Long = 15000  // 默认15秒（六级）
    private var isExamCompleted = false  // 考试模式是否已完成
    private var audioPlaybackHandler: Handler? = null
    private var isPlayingAudio = false
    private var fullAudioPath: String? = null  // 完整音频文件路径
    private var examTimer: CountDownTimer? = null  // 考试倒计时（25/30分钟）
    private var examTimeLimit: Long = 1800000L  // 默认30分钟（六级）
    private var savedAudioPosition: Long = 0L  // 保存的音频播放位置
    private var savedExamTimeRemaining: Long = 0L  // 保存的考试剩余时间
    private var positionUpdateHandler: Handler? = null  // 用于更新播放位置的Handler
    private var positionUpdateRunnable: Runnable? = null  // 用于更新播放位置的Runnable
    
    private var musicService: MusicService? = null
    private var serviceBound = false
    
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MusicService.MusicBinder
            musicService = binder.getService()
            serviceBound = true
            updateAudioControls()
        }
        
        override fun onServiceDisconnected(name: ComponentName?) {
            musicService = null
            serviceBound = false
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListeningPracticeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        paperId = intent.getLongExtra("paperId", 0)
        mode = intent.getStringExtra("mode") ?: "practice"
        
        val database = AppDatabase.getDatabase(this)
        audioPlaybackHandler = Handler(Looper.getMainLooper())
        examRepository = ExamRepository(database)
        userAnswerRepository = UserAnswerRepository(database)
        studyProgressRepository = StudyProgressRepository(database)
        questionAnalysisDao = database.questionAnalysisDao()
        
        bindMusicService()
        setupUI()
        loadListeningUnits()
    }
    
    private fun bindMusicService() {
        val intent = Intent(this, MusicService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }
    
    
    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
        examTimer?.cancel()
        audioPlaybackHandler?.removeCallbacksAndMessages(null)
        stopPositionUpdate()
        
        // 退出时停止音频播放
        musicService?.stop()
        
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
    }
    
    override fun onPause() {
        super.onPause()
        stopPositionUpdate()
        // 保存播放状态
        if (mode == "exam") {
            saveExamState()
        }
    }
    
    override fun onResume() {
        super.onResume()
        // 恢复播放状态
        if (mode == "exam" && !isExamCompleted) {
            restoreExamState()
        }
        updateAudioControls()
        // 练习模式：恢复位置更新
        if (mode == "practice") {
            startPositionUpdate()
        }
    }
    
    /**
     * 保存考试状态
     */
    private fun saveExamState() {
        val prefs = getSharedPreferences("listening_exam_${paperId}", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        editor.putLong("audio_position", musicService?.getCurrentPosition() ?: 0L)
        editor.putLong("exam_time_remaining", savedExamTimeRemaining)
        editor.putBoolean("is_playing", musicService?.isPlaying() == true)
        editor.putBoolean("is_completed", isExamCompleted)
        editor.apply()
    }
    
    /**
     * 恢复考试状态
     */
    private fun restoreExamState() {
        val prefs = getSharedPreferences("listening_exam_${paperId}", Context.MODE_PRIVATE)
        savedAudioPosition = prefs.getLong("audio_position", 0L)
        savedExamTimeRemaining = prefs.getLong("exam_time_remaining", examTimeLimit)
        val wasPlaying = prefs.getBoolean("is_playing", false)
        
        if (savedExamTimeRemaining > 0 && savedExamTimeRemaining < examTimeLimit) {
            // 恢复倒计时
            startExamCountdown(savedExamTimeRemaining)
            // 恢复音频播放
            if (fullAudioPath != null && wasPlaying) {
                playFullAudio(savedAudioPosition)
            }
        }
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }
        
        binding.btnPrevious.setOnClickListener {
            if (currentUnitIndex > 0) {
                saveCurrentAnswers()
                currentUnitIndex--
                showUnit()
            }
        }
        
        binding.btnNext.setOnClickListener {
            saveCurrentAnswers()
            // 考试模式和练习模式都支持手动切换单元
            if (currentUnitIndex < listeningUnits.size - 1) {
                currentUnitIndex++
                showUnit()
            } else {
                // 最后一个单元，显示结果
                showResult()
            }
        }
        
        binding.btnShowAnswer.setOnClickListener {
            if (mode == "exam" && !isExamCompleted) {
                // 考试模式未完成时禁止查看答案
                android.widget.Toast.makeText(this, "考试模式中，完成所有题目后才能查看答案", android.widget.Toast.LENGTH_SHORT).show()
            } else {
                showAllAnswers()
            }
        }
        
        // 考试模式：默认禁用查看答案按钮
        if (mode == "exam") {
            binding.btnShowAnswer.isEnabled = false
        }
        
        // 音频播放控制
        binding.btnPlayAudio.setOnClickListener {
            if (mode == "practice") {
                // 练习模式：可以重复播放
                playFullAudio()
            }
        }
        
        binding.btnPauseAudio.setOnClickListener {
            musicService?.togglePlayPause()
            updateAudioControls()
        }
        
        // 快进快退按钮（仅练习模式）
        binding.btnFastForward.setOnClickListener {
            musicService?.fastForward()
        }
        
        binding.btnRewind.setOnClickListener {
            musicService?.rewind()
        }
        
        // 设置快进快退时长为10秒
        musicService?.setSkipDuration(10000L)
        
        // 跳转到当前unit音频位置按钮（仅练习模式）
        binding.btnJumpToUnitAudio.setOnClickListener {
            if (currentUnitIndex < listeningUnits.size) {
                val unit = listeningUnits[currentUnitIndex]
                if (unit.audioStartTime > 0 && fullAudioPath != null) {
                    musicService?.seekTo(unit.audioStartTime)
                    // 如果未播放，先播放
                    if (musicService?.isPlaying() != true) {
                        playFullAudio(unit.audioStartTime)
                    }
                }
            }
        }
    }
    
    private fun loadListeningUnits() {
        lifecycleScope.launch {
            // 获取试卷类型
            val paper = examRepository.getFullPaperById(paperId)
            examType = paper?.type ?: ExamType.CET6
            answerTimeLimit = if (examType == ExamType.CET4) 10000 else 15000  // 四级10秒，六级15秒
            examTimeLimit = if (examType == ExamType.CET4) 1500000L else 1800000L  // 四级25分钟，六级30分钟
            
            // 加载完整音频文件（从assets）
            paper?.let {
                val audioFileName = AssetAudioHelper.getAudioFileName(it.year, it.type.name, null, null)
                fullAudioPath = AssetAudioHelper.loadAudioFromAssets(this@ListeningPracticeActivity, audioFileName)
            }
            
            // 获取听力单元
            listeningUnits = examRepository.getListeningUnitsByPaperId(paperId)
            
            if (listeningUnits.isNotEmpty()) {
                showUnit()
                // 根据模式启动
                if (mode == "exam") {
                    startExamMode()
                } else {
                    startPracticeMode()
                }
            } else {
                binding.tvEmpty.visibility = View.VISIBLE
                binding.layoutQuestion.visibility = View.GONE
                // 没有单元时，保持默认标题
                binding.tvActionBarTitle.text = "听力练习"
            }
        }
    }
    
    /**
     * 开始考试模式
     * 播放完整音频，显示25/30分钟倒计时
     */
    private fun startExamMode() {
        // 恢复保存的状态
        val prefs = getSharedPreferences("listening_exam_${paperId}", Context.MODE_PRIVATE)
        savedAudioPosition = prefs.getLong("audio_position", 0L)
        savedExamTimeRemaining = prefs.getLong("exam_time_remaining", examTimeLimit)
        
        // 播放完整音频
        if (fullAudioPath != null) {
            playFullAudio(savedAudioPosition)
        }
        
        // 开始考试倒计时
        startExamCountdown(savedExamTimeRemaining)
    }
    
    /**
     * 开始练习模式
     * 播放完整音频，显示播放控制按钮
     */
    private fun startPracticeMode() {
        // 播放完整音频
        if (fullAudioPath != null) {
            playFullAudio(0L)
        }
        
        // 显示播放控制按钮
        updateAudioControls()
    }
    
    /**
     * 播放完整音频文件
     */
    private fun playFullAudio(startPosition: Long = 0L) {
        fullAudioPath?.let { path ->
            val song = Song(
                id = paperId,
                path = path,
                title = "听力音频",
                artist = "",
                album = "",
                duration = 0L
            )
            musicService?.playSong(song, startPosition)
            isPlayingAudio = true
            updateAudioControls()
        }
    }
    
    /**
     * 开始考试倒计时（25/30分钟）
     */
    private fun startExamCountdown(timeRemaining: Long = examTimeLimit) {
        examTimer?.cancel()
        binding.tvCountdown.visibility = View.VISIBLE
        
        examTimer = object : CountDownTimer(timeRemaining, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                savedExamTimeRemaining = millisUntilFinished
                val minutes = millisUntilFinished / 60000
                val seconds = (millisUntilFinished % 60000) / 1000
                binding.tvCountdown.text = "剩余时间：${minutes}分${seconds}秒"
            }
            
            override fun onFinish() {
                binding.tvCountdown.text = "考试时间到！"
                isTimeUp = true
                isExamCompleted = true
                // 启用查看答案按钮
                binding.btnShowAnswer.isEnabled = true
                // 禁用所有选项
                questionViews.values.forEach { view ->
                    val itemBinding = ItemListeningQuestionBinding.bind(view)
                    for (i in 0 until itemBinding.radioGroupOptions.childCount) {
                        val radioButton = itemBinding.radioGroupOptions.getChildAt(i) as? RadioButton
                        radioButton?.isEnabled = !isTimeUp && !isExamCompleted
                    }
                }
                // 停止音频播放
                musicService?.stop()
                // 自动显示结果
                showResult()
            }
        }.start()
    }
    
    private fun showUnit() {
        // 清除之前的题目视图
        binding.layoutQuestions.removeAllViews()
        questionViews.clear()
        
        if (currentUnitIndex >= listeningUnits.size) return
        
        val unit = listeningUnits[currentUnitIndex]
        
        // 更新ActionBar标题，显示当前Section和标题
        val actionBarTitle = if (unit.title != null && unit.title.isNotEmpty()) {
            "${unit.section} ${unit.title}"
        } else {
            unit.section
        }
        binding.tvActionBarTitle.text = actionBarTitle
        
        // 默认隐藏听力原文，只有在查看答案时才显示
        binding.tvScript.visibility = View.GONE
        if (unit.script.isNotEmpty()) {
            binding.tvScript.text = unit.script
        }
        
        // 显示当前单元的题目
        unit.questions.forEach { question ->
            val questionView = createQuestionView(question)
            binding.layoutQuestions.addView(questionView)
            questionViews[question.id] = questionView
        }
        
        // 更新按钮状态
        if (mode == "exam") {
            // 考试模式：显示上一个/下一个按钮，允许手动切换
            binding.btnPrevious.visibility = View.VISIBLE
            binding.btnPrevious.isEnabled = currentUnitIndex > 0
            binding.btnNext.text = if (currentUnitIndex == listeningUnits.size - 1) "完成考试" else "下一个"
        } else {
            // 练习模式：显示上一个/下一个按钮
            binding.btnPrevious.visibility = View.VISIBLE
            binding.btnPrevious.isEnabled = currentUnitIndex > 0
            binding.btnNext.text = if (currentUnitIndex == listeningUnits.size - 1) "完成" else "下一个"
        }
        
        // 隐藏所有答案
        hideAllAnswers()
        
        // 更新音频控制
        updateAudioControls()
        
        // 练习模式：不显示倒计时，显示跳转按钮和当前位置提示
        if (mode == "practice") {
            binding.tvCountdown.visibility = View.GONE
            // 显示跳转到音频位置按钮
            if (unit.audioStartTime > 0) {
                binding.btnJumpToUnitAudio.visibility = View.VISIBLE
            } else {
                binding.btnJumpToUnitAudio.visibility = View.GONE
            }
            // 开始更新当前位置显示
            startPositionUpdate()
        } else {
            binding.btnJumpToUnitAudio.visibility = View.GONE
            binding.tvCurrentPosition.visibility = View.GONE
            stopPositionUpdate()
        }
        // 考试模式的倒计时在startExamMode中启动
    }
    
    private fun createQuestionView(question: Question): View {
        val itemBinding = ItemListeningQuestionBinding.inflate(LayoutInflater.from(this))
        val view = itemBinding.root
        
        // 设置题目编号和内容
        itemBinding.tvQuestionNumber.text = "第${question.number}题"
        itemBinding.tvQuestionContent.text = question.content
        // 默认隐藏题目内容，只有在查看答案时才显示
        itemBinding.tvQuestionContent.visibility = View.GONE
        
        // 设置选项
        itemBinding.radioGroupOptions.removeAllViews()
        question.options.forEachIndexed { index, option ->
            val radioButton = RadioButton(this)
            radioButton.id = index
            radioButton.text = option
            radioButton.textSize = 15f
            radioButton.isEnabled = !isTimeUp && !isExamCompleted  // 超时或考试完成后禁用
            itemBinding.radioGroupOptions.addView(radioButton)
        }
        
        // 恢复用户答案
        userAnswers[question.id]?.let { answer ->
            val optionIndex = question.options.indexOf(answer)
            if (optionIndex >= 0) {
                itemBinding.radioGroupOptions.check(optionIndex)
            }
        }
        
        // 监听选项变化
        itemBinding.radioGroupOptions.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId != -1 && !isTimeUp && !isExamCompleted) {
                val selectedIndex = itemBinding.radioGroupOptions.indexOfChild(
                    itemBinding.radioGroupOptions.findViewById(checkedId)
                )
                if (selectedIndex >= 0 && selectedIndex < question.options.size) {
                    userAnswers[question.id] = question.options[selectedIndex]
                }
            }
        }
        
        // 初始状态：如果考试已完成，禁用选项
        if (isExamCompleted) {
            for (i in 0 until itemBinding.radioGroupOptions.childCount) {
                val radioButton = itemBinding.radioGroupOptions.getChildAt(i) as? RadioButton
                radioButton?.isEnabled = false
            }
        }
        
        return view
    }
    
    
    
    private fun updateAudioControls() {
        val hasAudio = fullAudioPath != null
        
        if (hasAudio) {
            val isPlaying = musicService?.isPlaying() == true
            
            if (mode == "exam") {
                // 考试模式：不显示播放控制按钮
                binding.layoutPracticeAudioControls.visibility = View.GONE
            } else {
                // 练习模式：显示所有播放控制按钮（在底部操作栏上方）
                binding.layoutPracticeAudioControls.visibility = View.VISIBLE
                binding.btnPlayAudio.visibility = if (isPlaying) View.GONE else View.VISIBLE
                binding.btnPauseAudio.visibility = if (isPlaying) View.VISIBLE else View.GONE
                binding.btnFastForward.visibility = View.VISIBLE
                binding.btnRewind.visibility = View.VISIBLE
            }
        } else {
            binding.layoutPracticeAudioControls.visibility = View.GONE
        }
    }
    
    private fun saveCurrentAnswers() {
        // 获取当前单元的题目
        val allQuestions = if (currentUnitIndex < listeningUnits.size) {
            listeningUnits[currentUnitIndex].questions
        } else {
            emptyList()
        }
        
        questionViews.forEach { (questionId, view) ->
            val itemBinding = ItemListeningQuestionBinding.bind(view)
            val selectedId = itemBinding.radioGroupOptions.checkedRadioButtonId
            if (selectedId != -1) {
                val selectedIndex = itemBinding.radioGroupOptions.indexOfChild(
                    itemBinding.radioGroupOptions.findViewById(selectedId)
                )
                val question = allQuestions.find { it.id == questionId } ?: return@forEach
                if (selectedIndex >= 0 && selectedIndex < question.options.size) {
                    val userAnswer = question.options[selectedIndex]
                    userAnswers[questionId] = userAnswer
                    
                    // 保存到数据库
                    lifecycleScope.launch {
                        val isCorrect = userAnswer == question.correctAnswer
                        val userAnswerEntity = UserAnswer(
                            id = 0,
                            paperId = paperId,
                            questionId = questionId,
                            userAnswer = userAnswer,
                            isCorrect = isCorrect
                        )
                        userAnswerRepository.saveUserAnswer(userAnswerEntity)
                    }
                }
            }
        }
    }
    
    private fun showAllAnswers() {
        // 显示听力原文（如果有）
        if (currentUnitIndex < listeningUnits.size) {
            val unit = listeningUnits[currentUnitIndex]
            if (unit.script.isNotEmpty()) {
                binding.tvScript.visibility = View.VISIBLE
                binding.tvScript.text = unit.script
            }
        }
        
        // 获取当前单元的题目
        val allQuestions = if (currentUnitIndex < listeningUnits.size) {
            listeningUnits[currentUnitIndex].questions
        } else {
            emptyList()
        }
        
        questionViews.forEach { (questionId, view) ->
            val itemBinding = ItemListeningQuestionBinding.bind(view)
            val question = allQuestions.find { it.id == questionId } ?: return@forEach
            
            // 显示题目内容（查看答案时才显示）
            itemBinding.tvQuestionNumber.visibility = View.VISIBLE
            itemBinding.tvQuestionContent.visibility = View.VISIBLE
            itemBinding.radioGroupOptions.visibility = View.VISIBLE
            
            // 设置题目内容
            if (question.content.isEmpty()) {
                itemBinding.tvQuestionContent.text = "（题目在音频中读出）"
            } else {
                itemBinding.tvQuestionContent.text = question.content
            }
            
            // 显示答案区域
            itemBinding.layoutAnswer.visibility = View.VISIBLE
            itemBinding.tvCorrectAnswer.text = "正确答案：${question.correctAnswer}"
            
            // 加载并显示详细解析
            lifecycleScope.launch {
                val analysis = questionAnalysisDao.getAnalysisByQuestionId(questionId)
                if (analysis != null) {
                    if (analysis.keyClue.isNotEmpty()) {
                        itemBinding.tvKeyClue.visibility = View.VISIBLE
                        itemBinding.tvKeyClue.text = "关键线索：${analysis.keyClue}"
                    }
                    if (analysis.reason.isNotEmpty()) {
                        itemBinding.tvReason.visibility = View.VISIBLE
                        itemBinding.tvReason.text = "原因：${analysis.reason}"
                    }
                    if (analysis.detailedExplanation.isNotEmpty()) {
                        itemBinding.tvDetailedExplanation.visibility = View.VISIBLE
                        itemBinding.tvDetailedExplanation.text = "详细解析：${analysis.detailedExplanation}"
                    }
                } else {
                    // 如果没有解析数据，显示基础解析
                    if (question.explanation.isNotEmpty()) {
                        itemBinding.tvDetailedExplanation.visibility = View.VISIBLE
                        itemBinding.tvDetailedExplanation.text = "解析：${question.explanation}"
                    }
                }
            }
        }
    }
    
    private fun hideAllAnswers() {
        // 隐藏听力原文
        binding.tvScript.visibility = View.GONE
        
        questionViews.values.forEach { view ->
            val itemBinding = ItemListeningQuestionBinding.bind(view)
            // 隐藏题目内容
            itemBinding.tvQuestionContent.visibility = View.GONE
            // 隐藏答案区域
            itemBinding.layoutAnswer.visibility = View.GONE
            itemBinding.tvKeyClue.visibility = View.GONE
            itemBinding.tvReason.visibility = View.GONE
            itemBinding.tvDetailedExplanation.visibility = View.GONE
        }
    }
    
    private fun showResult() {
        saveCurrentAnswers()
        
        lifecycleScope.launch {
            // 获取所有用户答案
            val allQuestions = listeningUnits.flatMap { it.questions }
            val allUserAnswers = userAnswers.map { (questionId, answer) ->
                val question = allQuestions.find { it.id == questionId } ?: return@map null
                UserAnswer(
                    id = 0,
                    paperId = paperId,
                    questionId = questionId,
                    userAnswer = answer,
                    isCorrect = answer == question.correctAnswer
                )
            }.filterNotNull()
            
            // 计算得分
            val score = ScoreCalculator.calculateListeningScore(allQuestions, allUserAnswers)
            val totalScore = allQuestions.sumOf { it.score }
            val accuracy = ScoreCalculator.calculateAccuracy(allQuestions, allUserAnswers)
            
            // 更新学习进度
            var progress = studyProgressRepository.getProgressByPaperId(paperId)
            if (progress == null) {
                progress = com.example.audiorepeator.model.StudyProgress(
                    id = 0,
                    paperId = paperId,
                    listeningCompleted = true,
                    listeningScore = score
                )
            } else {
                // 如果是考试模式，更新分数；如果是练习模式，只更新完成状态
                val newListeningScore = if (mode == "exam") score else progress.listeningScore
                progress = progress.copy(
                    listeningCompleted = true,
                    listeningScore = newListeningScore
                )
            }
            
            // 计算并更新总分
            progress = calculateAndUpdateTotalScore(progress)
            studyProgressRepository.saveProgress(progress)
            
            // 考试模式：标记为已完成，允许查看答案
            if (mode == "exam") {
                isExamCompleted = true
                // 启用查看答案按钮
                binding.btnShowAnswer.isEnabled = true
                // 显示所有答案
                showAllAnswers()
            }
            
            // 显示结果对话框
            val title = if (mode == "exam") "考试完成" else "练习完成"
            android.app.AlertDialog.Builder(this@ListeningPracticeActivity)
                .setTitle(title)
                .setMessage("得分：$score / $totalScore\n正确率：${String.format("%.1f", accuracy)}%")
                .setPositiveButton("确定") { _, _ ->
                    if (mode == "exam") {
                        // 考试模式：显示答案后不关闭，让用户查看
                    } else {
                        finish()
                    }
                }
                .show()
        }
    }
    
    /**
     * 计算并更新总分
     */
    private fun calculateAndUpdateTotalScore(progress: com.example.audiorepeator.model.StudyProgress): com.example.audiorepeator.model.StudyProgress {
        val totalScore = progress.listeningScore + progress.readingScore + 
                        progress.translationScore + progress.writingScore
        return progress.copy(totalScore = totalScore)
    }
    
    /**
     * 开始更新播放位置显示
     */
    private fun startPositionUpdate() {
        stopPositionUpdate()
        
        if (mode != "practice") return
        
        positionUpdateHandler = Handler(Looper.getMainLooper())
        positionUpdateRunnable = object : Runnable {
            override fun run() {
                updateCurrentPosition()
                positionUpdateHandler?.postDelayed(this, 500)  // 每500ms更新一次
            }
        }
        positionUpdateHandler?.post(positionUpdateRunnable!!)
    }
    
    /**
     * 停止更新播放位置显示
     */
    private fun stopPositionUpdate() {
        positionUpdateRunnable?.let {
            positionUpdateHandler?.removeCallbacks(it)
        }
        positionUpdateRunnable = null
        positionUpdateHandler = null
    }
    
    /**
     * 更新当前播放位置显示
     */
    private fun updateCurrentPosition() {
        if (mode != "practice" || fullAudioPath == null) {
            binding.tvCurrentPosition.visibility = View.GONE
            return
        }
        
        val currentPosition = musicService?.getCurrentPosition() ?: 0L
        
        // 查找当前播放位置对应的unit
        val currentUnit = listeningUnits.find { unit ->
            unit.audioStartTime > 0 && 
            currentPosition >= unit.audioStartTime && 
            (unit.audioEndTime == 0L || currentPosition <= unit.audioEndTime)
        }
        
        if (currentUnit != null) {
            val unitTitle = if (currentUnit.title != null && currentUnit.title.isNotEmpty()) {
                "${currentUnit.section} ${currentUnit.title}"
            } else {
                currentUnit.section
            }
            binding.tvCurrentPosition.text = "当前播放：$unitTitle"
            binding.tvCurrentPosition.visibility = View.VISIBLE
        } else {
            // 如果不在任何unit的时间范围内，显示"未定位"
            binding.tvCurrentPosition.text = "当前播放：未定位"
            binding.tvCurrentPosition.visibility = View.VISIBLE
        }
    }
}
