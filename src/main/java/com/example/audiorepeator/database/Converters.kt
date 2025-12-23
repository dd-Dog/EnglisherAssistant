package com.example.audiorepeator.database

import androidx.room.TypeConverter
import com.example.audiorepeator.model.ExamType
import com.example.audiorepeator.model.QuestionType
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Room数据库类型转换器
 */
class Converters {
    private val gson = Gson()
    
    /**
     * ExamType转String
     */
    @TypeConverter
    fun fromExamType(value: ExamType): String {
        return value.name
    }
    
    /**
     * String转ExamType
     */
    @TypeConverter
    fun toExamType(value: String): ExamType {
        return ExamType.valueOf(value)
    }
    
    /**
     * QuestionType转String
     */
    @TypeConverter
    fun fromQuestionType(value: QuestionType): String {
        return value.name
    }
    
    /**
     * String转QuestionType
     */
    @TypeConverter
    fun toQuestionType(value: String): QuestionType {
        return QuestionType.valueOf(value)
    }
    
    /**
     * List<String>转JSON String
     */
    @TypeConverter
    fun fromStringList(value: List<String>): String {
        return gson.toJson(value)
    }
    
    /**
     * JSON String转List<String>
     */
    @TypeConverter
    fun toStringList(value: String): List<String> {
        val listType = object : TypeToken<List<String>>() {}.type
        return gson.fromJson(value, listType) ?: emptyList()
    }
}

