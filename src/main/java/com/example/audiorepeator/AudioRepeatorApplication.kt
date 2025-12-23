package com.example.audiorepeator

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.audiorepeator.database.AppDatabase
import com.example.audiorepeator.database.dao.ExamPaperDao
import com.example.audiorepeator.util.ExamDataImporterV2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.IOException

class AudioRepeatorApplication : Application() {
    
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    
    companion object {
        private const val PREFS_NAME = "app_prefs"
        private const val KEY_INITIALIZED = "database_initialized"
        private const val TAG = "AudioRepeatorApp"
        
        // 预置试卷的paperId
        private const val PRESET_PAPER_ID = "CET6_2023_12_1"
    }
    
    override fun onCreate() {
        super.onCreate()
        initializeDatabase()
    }
    
    /**
     * 初始化数据库，从assets导入预置数据
     */
    private fun initializeDatabase() {
        applicationScope.launch {
            try {
                val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
                
                if (initialized) {
                    Log.d(TAG, "Database already initialized, skipping...")
                    return@launch
                }
                
                Log.d(TAG, "Starting database initialization...")
                
                // 检查数据库中是否已存在该试卷
                val database = AppDatabase.getDatabase(this@AudioRepeatorApplication)
                val examPaperDao = database.examPaperDao()
                val existingPaper = examPaperDao.getPaperByTitle("2023年12月大学英语六级考试(第一套)")
                
                if (existingPaper != null) {
                    Log.d(TAG, "Paper already exists in database, marking as initialized")
                    prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
                    return@launch
                }
                
                // 读取试卷JSON
                val paperJson = readAssetFile("CET6_2023_12_1.json")
                if (paperJson == null) {
                    Log.e(TAG, "Failed to read CET6_2023_12_1.json from assets")
                    return@launch
                }
                
                // 读取解析JSON
                val analysisJson = readAssetFile("CET6_2023_12_1_analysis.json")
                if (analysisJson == null) {
                    Log.e(TAG, "Failed to read CET6_2023_12_1_analysis.json from assets")
                    return@launch
                }
                
                // 导入试卷数据
                val importer = ExamDataImporterV2(this@AudioRepeatorApplication)
                val paperId = importer.importFromJsonWithId(paperJson)
                
                if (paperId <= 0) {
                    Log.e(TAG, "Failed to import paper data")
                    return@launch
                }
                
                Log.d(TAG, "Paper imported successfully, paperId: $paperId")
                
                // 导入解析数据
                val analysisSuccess = importer.importAnalysisFromJson(analysisJson, paperId)
                
                if (!analysisSuccess) {
                    Log.e(TAG, "Failed to import analysis data")
                    return@launch
                }
                
                Log.d(TAG, "Analysis imported successfully")
                
                // 标记为已初始化
                prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
                Log.d(TAG, "Database initialization completed successfully")
                
            } catch (e: Exception) {
                Log.e(TAG, "Error during database initialization", e)
            }
        }
    }
    
    /**
     * 从assets文件夹读取文件内容
     */
    private fun readAssetFile(filename: String): String? {
        return try {
            assets.open(filename).bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            Log.e(TAG, "Error reading asset file: $filename", e)
            null
        }
    }
}

