package com.example.audiorepeator.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 数据库迁移脚本
 */
object Migration {
    /**
     * 从版本1迁移到版本2
     * 主要变更：
     * 1. 新增passages表
     * 2. 新增question_analyses表
     * 3. 新增writing_analyses表
     * 4. 新增translation_analyses表
     * 5. 修改questions表：添加passageId字段，移除passage字段（保留作为兼容）
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // 1. 创建passages表
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS passages (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    paperId INTEGER NOT NULL,
                    type TEXT NOT NULL,
                    section TEXT NOT NULL,
                    passageId TEXT NOT NULL,
                    title TEXT,
                    script TEXT NOT NULL,
                    wordBank TEXT,
                    paragraphs TEXT,
                    directions TEXT,
                    audioPath TEXT,
                    audioStartTime INTEGER NOT NULL,
                    audioEndTime INTEGER NOT NULL,
                    FOREIGN KEY(paperId) REFERENCES exam_papers(id) ON DELETE CASCADE
                )
            """.trimIndent())
            
            // 2. 创建索引
            database.execSQL("CREATE INDEX IF NOT EXISTS index_passages_paperId ON passages(paperId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_passages_paperId_type_section ON passages(paperId, type, section)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_passages_paperId_passageId ON passages(paperId, passageId)")
            
            // 3. 修改questions表：添加passageId字段
            database.execSQL("ALTER TABLE questions ADD COLUMN passageId INTEGER")
            database.execSQL("ALTER TABLE questions ADD COLUMN position TEXT")
            database.execSQL("ALTER TABLE questions ADD COLUMN word TEXT")
            database.execSQL("ALTER TABLE questions ADD COLUMN paragraphLetter TEXT")
            
            // 4. 添加外键约束（SQLite不支持ALTER TABLE添加外键，需要在创建表时添加）
            // 注意：由于SQLite的限制，我们无法直接为已存在的表添加外键
            // 如果需要外键约束，需要重建表，但这里为了简化，暂时不添加外键约束
            // 在实际使用中，通过应用层逻辑保证数据一致性
            
            // 5. 创建索引
            database.execSQL("CREATE INDEX IF NOT EXISTS index_questions_passageId ON questions(passageId)")
            database.execSQL("CREATE INDEX IF NOT EXISTS index_questions_paperId_type_section ON questions(paperId, type, section)")
            
            // 6. 创建question_analyses表
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS question_analyses (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    questionId INTEGER NOT NULL,
                    keyClue TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    detailedExplanation TEXT NOT NULL,
                    grammarAnalysis TEXT,
                    semanticAnalysis TEXT,
                    FOREIGN KEY(questionId) REFERENCES questions(id) ON DELETE CASCADE
                )
            """.trimIndent())
            
            database.execSQL("CREATE INDEX IF NOT EXISTS index_question_analyses_questionId ON question_analyses(questionId)")
            
            // 7. 创建writing_analyses表
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS writing_analyses (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    paperId INTEGER NOT NULL,
                    referenceEssay TEXT NOT NULL,
                    translation TEXT NOT NULL,
                    structureAnalysis TEXT NOT NULL,
                    usefulExpressions TEXT NOT NULL,
                    writingPatterns TEXT NOT NULL,
                    FOREIGN KEY(paperId) REFERENCES exam_papers(id) ON DELETE CASCADE
                )
            """.trimIndent())
            
            database.execSQL("CREATE INDEX IF NOT EXISTS index_writing_analyses_paperId ON writing_analyses(paperId)")
            
            // 8. 创建translation_analyses表
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS translation_analyses (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    paperId INTEGER NOT NULL,
                    referenceTranslation TEXT NOT NULL,
                    keyWords TEXT NOT NULL,
                    translationPoints TEXT NOT NULL,
                    FOREIGN KEY(paperId) REFERENCES exam_papers(id) ON DELETE CASCADE
                )
            """.trimIndent())
            
            database.execSQL("CREATE INDEX IF NOT EXISTS index_translation_analyses_paperId ON translation_analyses(paperId)")
        }
    }
}

