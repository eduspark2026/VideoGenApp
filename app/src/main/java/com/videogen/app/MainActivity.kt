package com.videogen.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.videogen.app.model.*
import com.videogen.app.viewmodel.ProjectViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val vm: ProjectViewModel = viewModel()
                val drawer = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                var showAdd by remember { mutableStateOf(false) }
                val scenes by vm.scenes.collectAsStateWithLifecycle()
                val isGenerating by vm.isGenerating.collectAsStateWithLifecycle()
                val progress by vm.progress.collectAsStateWithLifecycle()
                val message by vm.message.collectAsStateWithLifecycle()
                val snackbar = remember { SnackbarHostState() }
                LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }
                ModalNavigationDrawer(drawerState = drawer, drawerContent = { SidebarContent(vm) }) {
                    Scaffold(
                        topBar = { TopAppBar(title = { Text("VideoGen") }, navigationIcon = { IconButton(onClick = { scope.launch { drawer.open() } }) { Icon(Icons.Filled.Menu, null) } }) },
                        floatingActionButton = { FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, null) } },
                        snackbarHost = { SnackbarHost(snackbar) }
                    ) { pad ->
                        Column(Modifier.padding(pad).padding(16.dp)) {
                            Text("Kemon video banabe?", style = MaterialTheme.typography.headlineMedium)
                            Text("Scene image + voiceover script dao, baki ta app korbe.", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(16.dp))
                            if (scenes.isEmpty()) { Text("Ekhono kono scene nei. + diye scene add koro.") }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(scenes) { i, s ->
                                    Card(Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(12.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("Scene - ${i + 1}", style = MaterialTheme.typography.titleMedium)
                                                IconButton(onClick = { vm.removeScene(s.id) }) { Icon(Icons.Filled.Delete, null) }
                                            }
                                            Text(s.script.take(80))
                                            Text("Language: ${s.language} | Duration: ${s.durationMs}ms | Image: ${if (s.imageUri != null) "Yes" else "No"}")
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { vm.generateVideo() }, enabled = scenes.isNotEmpty() && !isGenerating, modifier = Modifier.fillMaxWidth()) {
                                Text(if (isGenerating) "Generating... ${(progress * 100).toInt()}%" else "Generate Video")
                            }
                            if (isGenerating) { Spacer(Modifier.height(8.dp)); LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth()) }
                            if (showAdd) AddSceneDialog(vm) { showAdd = false }
                        }
                    }
                }
            }
        }
    }
}

@Composable fun SidebarContent(vm: ProjectViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    Column(Modifier.padding(16.dp)) {
        Text("Options", style = MaterialTheme.typography.titleLarge)
        Text("Resolution: ${settings.resolution.label}")
        Resolution.values().forEach { r -> TextButton(onClick = { vm.updateSettings(settings.copy(resolution = r)) }) { Text(r.label) } }
        Text("Orientation: ${settings.orientation.label}")
        Orientation.values().forEach { o -> TextButton(onClick = { vm.updateSettings(settings.copy(orientation = o)) }) { Text(o.label) } }
        Row { Text("Subtitles: ${if (settings.subtitlesOn) "ON" else "OFF"}"); Switch(checked = settings.subtitlesOn, onCheckedChange = { vm.updateSettings(settings.copy(subtitlesOn = it)) }) }
        Text("Logo: Add + Position + Size - sidebar theke")
        Text("Logo Position: ${settings.logoPosition}")
        listOf("Top Right", "Top Left", "Bottom Right", "Bottom Left").forEach { p -> TextButton(onClick = { vm.updateSettings(settings.copy(logoPosition = p)) }) { Text(p) } }
        Divider(Modifier.padding(vertical = 12.dp))
        Text("History", style = MaterialTheme.typography.titleLarge)
        history.forEach { Text(it.title) }
        if (history.isEmpty()) Text("Kono video ekhono banano hoyni")
    }
}

@Composable fun AddSceneDialog(vm: ProjectViewModel, onClose: () -> Unit) {
    var script by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var language by remember { mutableStateOf("auto") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> imageUri = uri }
    AlertDialog(onDismissRequest = onClose, title = { Text("Add Scene") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = script, onValueChange = { script = it }, label = { Text("Voiceover script likho...") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language (auto / bn / hi / en)") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { picker.launch("image/*") }) { Text(if (imageUri == null) "Scene Image Choose Koro" else "Image Selected ✓") }
            Text("Tip: Bangla likhle TTS Bangla te bolbe (device e Bangla TTS thakle).")
        }
    }, confirmButton = { Button(onClick = { if (script.isNotBlank()) vm.addScene(Scene(script = script, language = language, imageUri = imageUri)); onClose() }) { Text("Add") } }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}
