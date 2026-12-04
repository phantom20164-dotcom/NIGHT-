package com.nightai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NightScreen() }
    }
}

private data class ChatLine(val role: String, val text: String)

private val Gold = Color(0xFFD4AF37)

@Composable
private fun NightScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { NightApi(context) }
    val offline = remember { OfflineAssistant(context) }
    val voice = remember { VoiceController(context) }

    val lines = remember {
        mutableStateListOf<ChatLine>().apply {
            offline.getHistory().forEach {
                add(ChatLine(it.first, it.second))
            }
            if (isEmpty()) {
                add(ChatLine("assistant", "नमस्ते! मैं NIGHT हूँ।"))
            }
        }
    }

    val queue = remember { mutableStateListOf<PendingAction>() }
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var handsFree by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(!Config.isReady(context)) }

    DisposableEffect(Unit) {
        onDispose { voice.destroy() }
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.size - 1)
        }
    }

    val permLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {}

    LaunchedEffect(Unit) {
        val wanted = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE
        )

        val missing = wanted.filter {
            ContextCompat.checkSelfPermission(context, it) !=
                PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permLauncher.launch(missing.toTypedArray())
        }
    }

    fun runAction(a: PendingAction) {
        if (a.where == "server") {
            scope.launch {
                try {
                    lines.add(
                        ChatLine(
                            "assistant",
                            "✅ " + api.executeServerAction(a)
                        )
                    )
                } catch (e: Exception) {
                    lines.add(
                        ChatLine(
                            "assistant",
                            "⚠️ " + (e.message ?: "कार्रवाई नहीं हो पाई")
                        )
                    )
                }
            }
        } else {
            val msg = DeviceActions.run(context, a.name, a.args)
            if (msg.isNotBlank()) {
                lines.add(ChatLine("assistant", msg))
            }
        }
    }

    fun sendMessage(text: String) {
        val message = text.trim()

        if (message.isEmpty() || busy) return

        lines.add(ChatLine("user", message))
        input = ""

        // बिना सर्वर के Offline Mode
        if (!Config.isReady(context)) {
            val reply = offline.reply(message)
            lines.add(ChatLine("assistant", reply))
            voice.speak(reply)
            return
        }

        val history = lines.drop(1).map {
            it.role to it.text
        }

        busy = true

        scope.launch {
            try {
                val res = api.chat(message, history)

                lines.add(ChatLine("assistant", res.reply))
                voice.speak(res.reply)

                val (auto, ask) = res.actions.partition {
                    it.where == "device" &&
                        it.name in DeviceActions.AUTO
                }

                auto.forEach { runAction(it) }
                queue.addAll(ask)

            } catch (e: Exception) {

                // Online connection fail होने पर Offline जवाब
                val reply = offline.reply(message)

                lines.add(ChatLine("assistant", reply))
                voice.speak(reply)

            } finally {
                busy = false
            }
        }
    }

    fun toggleMic() {
        if (listening) {
            voice.stopListening()
            return
        }

        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permLauncher.launch(
                arrayOf(Manifest.permission.RECORD_AUDIO)
            )
            return
        }

        voice.startListening()
    }

    SideEffect {
        voice.handsFree = handsFree
        voice.onPartial = { input = it }
        voice.onFinal = { sendMessage(it) }
        voice.onListening = { listening = it }
        voice.onError = {
            lines.add(ChatLine("assistant", "⚠️ $it"))
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold,
            background = Color(0xFF090909),
            surface = Color(0xFF171717),
            onSurface = Color(0xFFF5F5F5)
        )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF090909))
                .systemBarsPadding()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "NIGHT",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Gold
                    )
                    Text(
                        "Offline AI Assistant",
                        color = Color.LightGray
                    )
                }

                IconButton(onClick = { showSettings = true }) {
                    Icon(
                        Icons.Default.Settings,
                        "सेटिंग",
                        tint = Gold
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "हैंड्स-फ्री बातचीत",
                    color = Color.LightGray,
                    modifier = Modifier.weight(1f)
                )

                Switch(
                    checked = handsFree,
                    onCheckedChange = {
                        handsFree = it
                        voice.handsFree = it
                        if (it && !listening && !busy) toggleMic()
                    }
                )
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(lines) { line ->
                    Surface(
                        color = if (line.role == "user")
                            Color(0xFF292315)
                        else
                            Color(0xFF1B1B1B),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                if (line.role == "user") "तुम" else "NIGHT",
                                color = Gold,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(line.text, color = Color.White)
                        }
                    }
                }
            }

            if (busy) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth(),
                    color = Gold
                )
            }

            if (listening) {
                Text("सुन रहा हूँ…", color = Gold)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("NIGHT से बात करें…") },
                    maxLines = 3
                )

                IconButton(
                    onClick = {
                        voice.stopSpeaking()
                        toggleMic()
                    }
                ) {
                    Icon(
                        if (listening)
                            Icons.Default.Stop
                        else
                            Icons.Default.Mic,
                        "आवाज़",
                        tint = Gold
                    )
                }

                IconButton(onClick = { sendMessage(input) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        "भेजें",
                        tint = Gold
                    )
                }
            }

            Text(
                "NIGHT Offline Mode में भी उपलब्ध है।",
                color = Color.Gray,
                style = MaterialTheme.typography.bodySmall
            )
        }

        val current = queue.firstOrNull()

        if (current != null) {
            AlertDialog(
                onDismissRequest = { queue.removeAt(0) },
                title = { Text("NIGHT पुष्टि चाहता है") },
                text = {
                    Text(
                        DeviceActions.describe(
                            context,
                            current.name,
                            current.args
                        )
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            queue.removeAt(0)
                            runAction(current)
                        }
                    ) {
                        Text("हाँ, करो")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            queue.removeAt(0)
                            lines.add(
                                ChatLine(
                                    "assistant",
                                    "ठीक है, रद्द कर दिया।"
                                )
                            )
                        }
                    ) {
                        Text("नहीं")
                    }
                }
            )
        }

        if (showSettings) {
            var url by remember {
                mutableStateOf(Config.serverUrl(context))
            }
            var token by remember {
                mutableStateOf(Config.token(context))
            }

            AlertDialog(
                onDismissRequest = {
                    showSettings = false
                },
                title = { Text("सर्वर सेटिंग") },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            url,
                            { url = it },
                            label = { Text("सर्वर URL") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            token,
                            { token = it },
                            label = { Text("APP_TOKEN") },
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            Config.save(context, url, token)
                            showSettings = false
                        }
                    ) {
                        Text("सेव")
                    }
                }
            )
        }
    }
}
