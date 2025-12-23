package com.example.audiorepeator.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.repository.ExamRepository
import com.example.audiorepeator.database.repository.UserAnswerRepository
import com.example.audiorepeator.databinding.ActivityWrongQuestionsBinding
import com.example.audiorepeator.model.Question
import com.example.audiorepeator.model.QuestionType
import com.example.audiorepeator.model.UserAnswer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 错题本Activity
 */
class WrongQuestionsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityWrongQuestionsBinding
    private lateinit var examRepository: ExamRepository
    private lateinit var userAnswerRepository: UserAnswerRepository
    private lateinit var adapter: WrongQuestionAdapter
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWrongQuestionsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        val database = AppDatabase.getDatabase(this)
        examRepository = ExamRepository(database)
        userAnswerRepository = UserAnswerRepository(database)
        
        setupUI()
        loadWrongQuestions()
    }
    
    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }
        
        adapter = WrongQuestionAdapter(
            onItemClick = { question, userAnswer ->
                // 点击错题，进入对应的练习界面
                when (question.type) {
                    QuestionType.LISTENING -> {
                        val intent = Intent(this, ListeningPracticeActivity::class.java)
                        intent.putExtra("paperId", question.paperId)
                        intent.putExtra("questionId", question.id)
                        startActivity(intent)
                    }
                    QuestionType.WORD_FILLING, QuestionType.PARAGRAPH_MATCHING, QuestionType.READING_COMPREHENSION -> {
                        val intent = Intent(this, ReadingPracticeActivity::class.java)
                        intent.putExtra("paperId", question.paperId)
                        intent.putExtra("questionId", question.id)
                        startActivity(intent)
                    }
                    QuestionType.TRANSLATION -> {
                        val intent = Intent(this, TranslationPracticeActivity::class.java)
                        intent.putExtra("paperId", question.paperId)
                        intent.putExtra("questionId", question.id)
                        startActivity(intent)
                    }
                    QuestionType.WRITING -> {
                        val intent = Intent(this, WritingPracticeActivity::class.java)
                        intent.putExtra("paperId", question.paperId)
                        intent.putExtra("questionId", question.id)
                        startActivity(intent)
                    }
                }
            }
        )
        
        binding.recyclerWrongQuestions.layoutManager = LinearLayoutManager(this)
        binding.recyclerWrongQuestions.adapter = adapter
    }
    
    private fun loadWrongQuestions() {
        lifecycleScope.launch {
            // 获取所有错题
            val wrongQuestions = mutableListOf<Pair<Question, UserAnswer>>()
            
            examRepository.getAllPapers().collectLatest { papers ->
                wrongQuestions.clear()
                
                papers.forEach { paper ->
                    val fullPaper = examRepository.getFullPaperById(paper.id)
                    fullPaper?.let { p ->
                        val allQuestions = p.listeningQuestions + p.readingQuestions +
                                (p.translationQuestion?.let { listOf(it) } ?: emptyList()) +
                                (p.writingQuestion?.let { listOf(it) } ?: emptyList())
                        
                        allQuestions.forEach { question ->
                            val userAnswer = userAnswerRepository.getUserAnswerByQuestionId(question.id)
                            if (userAnswer != null && !userAnswer.isCorrect) {
                                wrongQuestions.add(Pair(question, userAnswer))
                            }
                        }
                    }
                }
                
                adapter.submitList(wrongQuestions)
                
                if (wrongQuestions.isEmpty()) {
                    binding.tvEmpty.visibility = View.VISIBLE
                    binding.recyclerWrongQuestions.visibility = View.GONE
                } else {
                    binding.tvEmpty.visibility = View.GONE
                    binding.recyclerWrongQuestions.visibility = View.VISIBLE
                }
            }
        }
    }
    
    /**
     * 错题列表适配器
     */
    private class WrongQuestionAdapter(
        private val onItemClick: (Question, UserAnswer) -> Unit
    ) : RecyclerView.Adapter<WrongQuestionAdapter.ViewHolder>() {
        private var wrongQuestions: List<Pair<Question, UserAnswer>> = emptyList()
        
        fun submitList(list: List<Pair<Question, UserAnswer>>) {
            wrongQuestions = list
            notifyDataSetChanged()
        }
        
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(android.R.layout.simple_list_item_2, parent, false)
            return ViewHolder(view)
        }
        
        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val (question, userAnswer) = wrongQuestions[position]
            holder.bind(question, userAnswer)
            holder.itemView.setOnClickListener { onItemClick(question, userAnswer) }
        }
        
        override fun getItemCount() = wrongQuestions.size
        
        class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val text1: TextView = itemView.findViewById(android.R.id.text1)
            private val text2: TextView = itemView.findViewById(android.R.id.text2)
            
            fun bind(question: Question, userAnswer: UserAnswer) {
                val typeName = when (question.type) {
                    QuestionType.LISTENING -> "听力"
                    QuestionType.WORD_FILLING -> "选词填空"
                    QuestionType.PARAGRAPH_MATCHING -> "段落匹配"
                    QuestionType.READING_COMPREHENSION -> "阅读理解"
                    QuestionType.TRANSLATION -> "翻译"
                    QuestionType.WRITING -> "写作"
                }
                text1.text = "$typeName - ${question.content.take(50)}${if (question.content.length > 50) "..." else ""}"
                text2.text = "您的答案：${userAnswer.userAnswer} | 正确答案：${question.correctAnswer}"
            }
        }
    }
}

