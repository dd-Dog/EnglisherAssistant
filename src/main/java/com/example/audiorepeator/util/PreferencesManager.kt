package com.example.audiorepeator.util

import android.content.Context
import android.content.SharedPreferences
import com.example.audiorepeator.model.Note
import com.example.audiorepeator.model.Playlist
import com.example.audiorepeator.model.Recording
import com.example.audiorepeator.model.Song
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    // 文件夹管理
    fun addFolder(path: String) {
        val folders = getFolders().toMutableSet()
        folders.add(path)
        prefs.edit().putStringSet(KEY_FOLDERS, folders).apply()
    }

    fun removeFolder(path: String) {
        val folders = getFolders().toMutableSet()
        folders.remove(path)
        prefs.edit().putStringSet(KEY_FOLDERS, folders).apply()
    }

    fun getFolders(): Set<String> {
        return prefs.getStringSet(KEY_FOLDERS, emptySet()) ?: emptySet()
    }

    // 歌单管理
    fun savePlaylists(playlists: List<Playlist>) {
        val json = gson.toJson(playlists)
        prefs.edit().putString(KEY_PLAYLISTS, json).apply()
    }

    fun getPlaylists(): List<Playlist> {
        val json = prefs.getString(KEY_PLAYLISTS, null) ?: return emptyList()
        val type = object : TypeToken<List<Playlist>>() {}.type
        return gson.fromJson(json, type)
    }

    // 播放设置
    fun setPlaybackSpeed(speed: Float) {
        prefs.edit().putFloat(KEY_PLAYBACK_SPEED, speed).apply()
    }

    fun getPlaybackSpeed(): Float {
        return prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f)
    }

    fun setSkipDuration(duration: Long) {
        prefs.edit().putLong(KEY_SKIP_DURATION, duration).apply()
    }

    fun getSkipDuration(): Long {
        return prefs.getLong(KEY_SKIP_DURATION, 5000L)
    }

    // 上次播放
    fun saveLastPlaying(song: Song?, position: Long) {
        if (song != null) {
            prefs.edit()
                .putString(KEY_LAST_SONG, gson.toJson(song))
                .putLong(KEY_LAST_POSITION, position)
                .apply()
        }
    }

    fun getLastSong(): Song? {
        val json = prefs.getString(KEY_LAST_SONG, null) ?: return null
        return gson.fromJson(json, Song::class.java)
    }

    fun getLastPosition(): Long {
        return prefs.getLong(KEY_LAST_POSITION, 0L)
    }

    // 录音管理
    fun saveRecordings(recordings: List<Recording>) {
        val json = gson.toJson(recordings)
        prefs.edit().putString(KEY_RECORDINGS, json).apply()
    }

    fun getRecordings(): List<Recording> {
        val json = prefs.getString(KEY_RECORDINGS, null) ?: return emptyList()
        val type = object : TypeToken<List<Recording>>() {}.type
        return gson.fromJson(json, type)
    }

    fun addRecording(recording: Recording) {
        val recordings = getRecordings().toMutableList()
        recordings.add(0, recording)
        saveRecordings(recordings)
    }

    fun removeRecording(recording: Recording) {
        val recordings = getRecordings().toMutableList()
        recordings.removeAll { it.id == recording.id }
        saveRecordings(recordings)
    }

    // 笔记管理
    fun saveNotes(notes: List<Note>) {
        val json = gson.toJson(notes)
        prefs.edit().putString(KEY_NOTES, json).apply()
    }

    fun getNotes(): List<Note> {
        val json = prefs.getString(KEY_NOTES, null) ?: return emptyList()
        val type = object : TypeToken<List<Note>>() {}.type
        return gson.fromJson(json, type)
    }

    fun addNote(note: Note) {
        val notes = getNotes().toMutableList()
        notes.add(0, note)
        saveNotes(notes)
    }

    fun removeNote(note: Note) {
        val notes = getNotes().toMutableList()
        notes.removeAll { it.id == note.id }
        saveNotes(notes)
    }

    fun getNotesForAudio(audioPath: String): List<Note> {
        return getNotes().filter { it.audioPath == audioPath }
    }

    companion object {
        private const val PREFS_NAME = "audio_repeater_prefs"
        private const val KEY_FOLDERS = "folders"
        private const val KEY_PLAYLISTS = "playlists"
        private const val KEY_PLAYBACK_SPEED = "playback_speed"
        private const val KEY_SKIP_DURATION = "skip_duration"
        private const val KEY_LAST_SONG = "last_song"
        private const val KEY_LAST_POSITION = "last_position"
        private const val KEY_RECORDINGS = "recordings"
        private const val KEY_NOTES = "notes"
    }
}
