package com.example.audiorepeator.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.audiorepeator.R
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.repository.ExamRepository
import com.example.audiorepeator.databinding.ActivityExamPaperListBinding
import com.example.audiorepeator.model.ExamPaper
import com.example.audiorepeator.util.ExamDataImporter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.InputStream

/**
 * 试卷列表Activity
 */
class ExamPaperListActivity : AppCompatActivity() {
    private lateinit var binding: ActivityExamPaperListBinding
    private lateinit var examRepository: ExamRepository
    private lateinit var adapter: ExamPaperAdapter
    private lateinit var dataImporter: ExamDataImporter
    
    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { importFromUri(it) }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExamPaperListBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        val database = AppDatabase.getDatabase(this)
        examRepository = ExamRepository(database)
        dataImporter = ExamDataImporter(this)
        
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        
        setupUI()
        loadExamPapers()
    }
    
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_exam_paper_list, menu)
        return true
    }
    
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.menu_import_json -> {
                filePickerLauncher.launch("application/json")
                true
            }
            R.id.menu_import_sample -> {
                importSampleData()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
    
    private fun setupUI() {
        binding.toolbar.setNavigationOnClickListener { finish() }
        
        adapter = ExamPaperAdapter { paper ->
            // 点击试卷，进入试卷详情/练习界面
            val intent = Intent(this, ExamDetailActivity::class.java)
            intent.putExtra("paperId", paper.id)
            startActivity(intent)
        }
        
        binding.recyclerPapers.layoutManager = LinearLayoutManager(this)
        binding.recyclerPapers.adapter = adapter
    }
    
    private fun importFromUri(uri: Uri) {
        lifecycleScope.launch {
            try {
                val inputStream: InputStream? = contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    val json = inputStream.bufferedReader().use { it.readText() }
                    val papers = dataImporter.parseJsonToExamPapers(json)
                    examRepository.savePapers(papers)
                    Toast.makeText(this@ExamPaperListActivity, "成功导入${papers.size}份试卷", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@ExamPaperListActivity, "无法读取文件", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this@ExamPaperListActivity, "导入失败：${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun importSampleData() {
        lifecycleScope.launch {
            try {
                dataImporter.createSampleData()
                Toast.makeText(this@ExamPaperListActivity, "示例数据已导入", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this@ExamPaperListActivity, "导入失败：${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun loadExamPapers() {
        lifecycleScope.launch {
            examRepository.getAllPapers().collectLatest { papers ->
                adapter.submitList(papers)
                if (papers.isEmpty()) {
                    binding.tvEmpty.visibility = View.VISIBLE
                    binding.recyclerPapers.visibility = View.GONE
                } else {
                    binding.tvEmpty.visibility = View.GONE
                    binding.recyclerPapers.visibility = View.VISIBLE
                }
            }
        }
    }
    
    /**
     * 试卷列表适配器
     */
    private class ExamPaperAdapter(
        private val onItemClick: (ExamPaper) -> Unit
    ) : RecyclerView.Adapter<ExamPaperAdapter.ViewHolder>() {
        private var papers: List<ExamPaper> = emptyList()
        
        fun submitList(list: List<ExamPaper>) {
            papers = list
            notifyDataSetChanged()
        }
        
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(android.R.layout.simple_list_item_2, parent, false)
            return ViewHolder(view)
        }
        
        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val paper = papers[position]
            holder.bind(paper)
            holder.itemView.setOnClickListener { onItemClick(paper) }
        }
        
        override fun getItemCount() = papers.size
        
        class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val text1: TextView = itemView.findViewById(android.R.id.text1)
            private val text2: TextView = itemView.findViewById(android.R.id.text2)
            
            fun bind(paper: ExamPaper) {
                text1.text = paper.getDisplayName()
                text2.text = paper.title
            }
        }
    }
}

