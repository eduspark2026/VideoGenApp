package com.videogen.app.model

import android.net.Uri

enum class Resolution(val label: String, val width: Int, val height: Int) {
    P_720("720p", 1280, 720),
    P_1080("1080p", 1920, 1080),
    P_480("480p", 854, 480)
}
enum class Orientation(val label: String) { LANDSCAPE("Landscape 16:9"), PORTRAIT("Portrait 9:16"), SQUARE("Square 1:1") }

data class AppSettings(
    val resolution: Resolution = Resolution.P_720,
    val orientation: Orientation = Orientation.LANDSCAPE,
    val subtitlesOn: Boolean = true,
    val logoUri: Uri? = null,
    val logoPosition: String = "Top Right",
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f
)

data class Scene(
    val id: Long = System.currentTimeMillis(),
    val script: String = "",
    val language: String = "auto",
    val imageUri: Uri? = null,
    val durationMs: Long = 5000L,
    val audioUri: Uri? = null
)

data class HistoryItem(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val videoUri: String,
    val createdAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L
)
