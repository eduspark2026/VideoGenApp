package com.videogen.app.model

data class VideoSettings(
    val prompt: String = "",
    val resolution: String = "720p",
    val orientation: String = "Portrait",
    val subtitlesOn: Boolean = false,
    val logoPosition: String = "Bottom Right",
    val durationSec: Int = 5
)

data class VideoUiState(
    val settings: VideoSettings = VideoSettings(),
    val isGenerating: Boolean = false,
    val message: String = ""
)
