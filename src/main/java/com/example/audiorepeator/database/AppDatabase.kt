package com.example.audiorepeator.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.audiorepeator.database.dao.*
import com.example.audiorepeator.database.entity.*

/**
 * Room数据库
 */
@Database(
    entities = [
        ExamPaperEntity::class,
        PassageEntity::class,
        QuestionEntity::class,
        QuestionAnalysisEntity::class,
        WritingAnalysisEntity::class,
        TranslationAnalysisEntity::class,
        UserAnswerEntity::class,
        StudyProgressEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun examPaperDao(): ExamPaperDao
    abstract fun passageDao(): PassageDao
    abstract fun questionDao(): QuestionDao
    abstract fun questionAnalysisDao(): QuestionAnalysisDao
    abstract fun writingAnalysisDao(): WritingAnalysisDao
    abstract fun translationAnalysisDao(): TranslationAnalysisDao
    abstract fun userAnswerDao(): UserAnswerDao
    abstract fun studyProgressDao(): StudyProgressDao
    
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "english_exam_database"
                )
                    .addMigrations(Migration.MIGRATION_1_2)
                    .fallbackToDestructiveMigration()  // 开发阶段使用，正式版本需要Migration
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

