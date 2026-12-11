package com.videogen.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.videogen.app.model.*
import com.videogen.app.util.VideoGenerator
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class ProjectViewModel(app: Application) : AndroidViewModel(app) {
    private val _scenes = MutableStateFlow<List<Scene>>(emptyList())
    val scenes: StateFlow<List<Scene>> = _scenes.asStateFlow()
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()
    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()
    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun addScene(scene: Scene) {
        val dur = if (scene.durationMs <= 0) VideoGenerator.estimateDuration(scene.script) else scene.durationMs
        _scenes.value = _scenes.value + scene.copy(durationMs = dur)
    }
    fun removeScene(id: Long) { _scenes.value = _scenes.value.filter { it.id != id } }
    fun moveScene(from: Int, to: Int) {
        val l = _scenes.value.toMutableList(); if (from in l.indices && to in l.indices) { val it = l.removeAt(from); l.add(to, it); _scenes.value = l }
    }
    fun updateSettings(s: AppSettings) { _settings.value = s }
    fun clearMessage() { _message.value = null }
    fun generateVideo() {
        val current = _scenes.value
        if (current.isEmpty()) { _message.value = "Age ekta scene add koro"; return }
        if (_isGenerating.value) return
        viewModelScope.launch {
            _isGenerating.value = true; _progress.value = 0f
            try {
                val file = VideoGenerator.generate(getApplication(), current, _settings.value) { p -> _progress.value = p.coerceIn(0f, 1f) }
                val total = current.sumOf { it.durationMs }
                _history.value = listOf(HistoryItem(title = "Video ${ _history.value.size + 1} - ${current.first().script.take(30)}", videoUri = file.absolutePath, durationMs = total)) + _history.value
                _message.value = "Video toiri! Saved: ${file.name}"
                _scenes.value = emptyList()
            } catch (e: Exception) {
                _message.value = "Error: ${e.message ?: "Video banano jayni"}"
            } finally { _isGenerating.value = false; _progress.value = 0f }
        }
    }
}
