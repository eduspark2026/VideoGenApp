package com.videogen.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.videogen.app.model.VideoSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainViewModel : ViewModel() {
    private val _settings = MutableStateFlow(VideoSettings())
    val settings: StateFlow<VideoSettings> = _settings.asStateFlow()

    fun update(newSettings: VideoSettings) {
        _settings.value = newSettings
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val vm: MainViewModel = viewModel()
                val settings by vm.settings.collectAsStateWithLifecycle()

                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("VideoGenApp", style = MaterialTheme.typography.headlineMedium)

                    OutlinedTextField(
                        value = settings.prompt,
                        onValueChange = { vm.update(settings.copy(prompt = it)) },
                        label = { Text("Prompt") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Resolution: ${settings.resolution}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.update(settings.copy(resolution = "720p")) }) { Text("720p") }
                        Button(onClick = { vm.update(settings.copy(resolution = "1080p")) }) { Text("1080p") }
                    }

                    Text("Orientation: ${settings.orientation}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.update(settings.copy(orientation = "Portrait")) }) { Text("Portrait") }
                        Button(onClick = { vm.update(settings.copy(orientation = "Landscape")) }) { Text("Landscape") }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Subtitles: ${if (settings.subtitlesOn) "On" else "Off"}")
                        Switch(
                            checked = settings.subtitlesOn,
                            onCheckedChange = { vm.update(settings.copy(subtitlesOn = it)) }
                        )
                    }

                    Text("Logo Position: ${settings.logoPosition}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.update(settings.copy(logoPosition = "Top Left")) }) { Text("Top Left") }
                        Button(onClick = { vm.update(settings.copy(logoPosition = "Bottom Right")) }) { Text("Bottom Right") }
                    }

                    Button(
                        onClick = { vm.update(settings.copy(durationSec = 5)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Generate Video")
                    }
                }
            }
        }
    }
}
