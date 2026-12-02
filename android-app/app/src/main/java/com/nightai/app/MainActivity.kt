package com.nightai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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

private val Gold = Color(0xFFD4AF37)

data class ChatLine(val role: String, val text: String)

class MainActivity : ComponentActivity() {
    private val permissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val needed = arrayOf(
            Manifest.permission.RECORD_AUDIO
        )

        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) !=
                PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }

        setContent {
            NightScreen()
        }
    }
}

@Composable
private fun NightScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { NightApi(context) }

    val lines = remember {
        mutableStateListOf(
            ChatLine("assistant", "नमस्ते! मैं NIGHT हूँ। आप क्या करना चाहते हैं?")
        )
    }

    val history = remember {
        mutableStateListOf<Pair<String, String>>()
    }

    val queue = remember {
        mutableStateListOf<PendingAction>()
    }

    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var handsFree by remember { mutableStateOf(false) }
    var showSettings by remember {
        mutableStateOf(!Config.isReady(context))
    }

    val sendMessageRef = remember {
        mutableStateOf<(String) -> Unit>({})
    }

    val voice = remember {
        VoiceController(context).apply {
            onFinal = { spoken ->
                input = spoken
                scope.launch {
                    sendMessageRef.value(spoken)
                }
            }

            onListening = {
                listening = it
            }

            onError = { error ->
                lines.add(ChatLine("assistant", error))
            }
        }
    }

    val listState = rememberLazyListState()

    fun addLine(role: String, text: String) {
        lines.add(ChatLine(role, text))
        scope.launch {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    sendMessageRef.value = { raw ->
        val message = raw.trim()

        if (message.isNotBlank() && !busy) {
            input = ""
            addLine("user", message)
            history.add("user" to message)
            busy = true
            voice.stopListening()

            scope.launch {
                try {
                    val result = api.chat(message, history.toList())

                    addLine("assistant", result.reply)
                    history.add("assistant" to result.reply)
                    queue.addAll(result.actions)

                    voice.speak(result.reply)
                } catch (e: Exception) {
                    addLine(
                        "assistant",
                        e.message ?: "सर्वर से संपर्क नहीं हो पाया।"
                    )
                } finally {
                    busy = false
                }
            }
        }
    }

    fun runAction(action: PendingAction) {
        scope.launch {
            try {
                val result = if (action.where == "server") {
                    api.executeServerAction(action)
                } else {
                    DeviceActions.run(
                        context,
                        action.name,
                        action.args
                    )
                }

                addLine("assistant", result)
            } catch (e: Exception) {
                addLine(
                    "assistant",
                    e.message ?: "कार्रवाई नहीं हो पाई।"
                )
            }
        }
    }

    fun toggleMic() {
        if (listening) {
            voice.stopListening()
        } else {
            voice.startListening()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voice.destroy()
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold,
            background = Color(0xFF101010),
            surface = Color(0xFF1B1B1B)
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF101010)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "NIGHT AI",
                        color = Gold,
                        style = MaterialTheme.typography.headlineSmall
                    )

                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = { showSettings = true }
                    ) {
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

                            if (it && !listening && !busy) {
                                toggleMic()
                            }
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(lines) { line ->
                        Surface(
                            color = if (line.role == "user") {
                                Color(0xFF292315)
                            } else {
                                Color(0xFF1B1B1B)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    if (line.role == "user") "तुम" else "NIGHT",
                                    color = Gold,
                                    style = MaterialTheme.typography.labelMedium
                                )

                                Text(
                                    line.text,
                                    color = Color.White
                                )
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
                    Text(
                        "सुन रहा हूँ…",
                        color = Gold,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text("NIGHT से बात करें…")
                        },
                        maxLines = 3
                    )

                    IconButton(
                        onClick = {
                            voice.stopSpeaking()
                            toggleMic()
                        }
                    ) {
                        Icon(
                            if (listening) Icons.Default.Stop
                            else Icons.Default.Mic,
                            "आवाज़",
                            tint = Gold
                        )
                    }

                    IconButton(
                        onClick = {
                            sendMessageRef.value(input)
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            "भेजें",
                            tint = Gold
                        )
                    }
                }

                Text(
                    "कॉल और संदेश जैसे काम आपकी पुष्टि के बाद ही होंगे।",
                    color = Color.Gray,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            val current = queue.firstOrNull()

            if (current != null) {
                AlertDialog(
                    onDismissRequest = {
                        queue.removeAt(0)
                    },
                    title = {
                        Text("NIGHT पुष्टि चाहता है")
                    },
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
                        if (Config.isReady(context)) {
                            showSettings = false
                        }
                    },
                    title = {
                        Text("सर्वर सेटिंग")
                    },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                url,
                                { url = it },
                                label = {
                                    Text("सर्वर URL (https://...)")
                                },
                                singleLine = true
                            )

                            OutlinedTextField(
                                token,
                                { token = it },
                                label = {
                                    Text("APP_TOKEN")
                                },
                                singleLine = true
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                Config.save(context, url, token)

                                if (Config.isReady(context)) {
                                    showSettings = false
                                }
                            }
                        ) {
                            Text("सेव")
                        }
                    }
                )
            }
        }
    }
}
