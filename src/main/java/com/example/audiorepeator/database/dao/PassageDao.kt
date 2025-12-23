package com.example.audiorepeator.database.dao

import androidx.room.*
import com.example.audiorepeator.database.entity.PassageEntity
import kotlinx.coroutines.flow.Flow

/**
 * 文章/对话/录音数据访问对象
 */
@Dao
interface PassageDao {
    /**
     * 插入文章
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPassage(passage: PassageEntity): Long
    
    /**
     * 批量插入文章
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPassages(passages: List<PassageEntity>)
    
    /**
     * 更新文章
     */
    @Update
    suspend fun updatePassage(passage: PassageEntity)
    
    /**
     * 删除文章
     */
    @Delete
    suspend fun deletePassage(passage: PassageEntity)
    
    /**
     * 根据ID获取文章
     */
    @Query("SELECT * FROM passages WHERE id = :id")
    suspend fun getPassageById(id: Long): PassageEntity?
    
    /**
     * 根据试卷ID获取所有文章
     */
    @Query("SELECT * FROM passages WHERE paperId = :paperId ORDER BY section, passageId")
    suspend fun getPassagesByPaperId(paperId: Long): List<PassageEntity>
    
    /**
     * 根据试卷ID获取所有文章（Flow）
     */
    @Query("SELECT * FROM passages WHERE paperId = :paperId ORDER BY section, passageId")
    fun getPassagesByPaperIdFlow(paperId: Long): Flow<List<PassageEntity>>
    
    /**
     * 根据试卷ID、类型和部分获取文章
     */
    @Query("SELECT * FROM passages WHERE paperId = :paperId AND type = :type AND section = :section")
    suspend fun getPassagesByPaperIdAndTypeAndSection(
        paperId: Long,
        type: String,
        section: String
    ): List<PassageEntity>
    
    /**
     * 根据试卷ID和passageId获取文章
     */
    @Query("SELECT * FROM passages WHERE paperId = :paperId AND passageId = :passageId")
    suspend fun getPassageByPaperIdAndPassageId(paperId: Long, passageId: String): PassageEntity?
    
    /**
     * 删除试卷的所有文章
     */
    @Query("DELETE FROM passages WHERE paperId = :paperId")
    suspend fun deletePassagesByPaperId(paperId: Long)
}

