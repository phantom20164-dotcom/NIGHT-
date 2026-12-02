package com.nightai.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NightHome() }
    }
}

private data class ChatLine(val role: String, val text: String)

private val Gold = Color(0xFFE0B94F)
private val Dark = Color(0xFF080808)

@Composable
private fun NightHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { NightApi(context) }

    val messages = remember {
        mutableStateListOf<ChatLine>()
    }

    var input by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(!Config.isReady(context)) }
    var backgroundVoice by remember { mutableStateOf(false) }
    var selectedFile by remember { mutableStateOf<Uri?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        selectedFile = uri
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                val serviceIntent = Intent(context, NightVoiceService::class.java)
                ContextCompat.startForegroundService(context, serviceIntent)
                listening = true
            }
        }

    val pulse = rememberInfiniteTransition(label = "voice-pulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (listening) 1.13f else 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "circle-scale"
    )

    fun toggleVoice() {
        if (listening) {
            context.stopService(Intent(context, NightVoiceService::class.java))
            listening = false
        } else {
            if (ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                val serviceIntent = Intent(context, NightVoiceService::class.java)
                ContextCompat.startForegroundService(context, serviceIntent)
                listening = true
            }
        }
    }

    fun sendMessage() {
        val message = input.trim()
        if (message.isEmpty() || busy) return

        if (!Config.isReady(context)) {
            showSettings = true
            return
        }

        messages.add(ChatLine("user", message))
        input = ""
        busy = true

        scope.launch {
            try {
                val history = messages.dropLast(1).map {
                    it.role to it.text
                }
                val result = api.chat(message, history)
                messages.add(ChatLine("assistant", result.reply))

                result.actions.forEach { action ->
                    messages.add(
                        ChatLine(
                            "assistant",
                            "इस काम के लिए पुष्टि आवश्यक है: ${action.name}"
                        )
                    )
                }
            } catch (e: Exception) {
                messages.add(
                    ChatLine(
                        "assistant",
                        "कनेक्शन में दिक्कत: ${e.message ?: "फिर कोशिश करें।"}"
                    )
                )
            } finally {
                busy = false
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold,
            background = Dark,
            surface = Color(0xFF171717),
            onSurface = Color.White
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Dark)
                .systemBarsPadding()
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showSettings = true }) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Gold
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Main animated voice circle
            Box(
                modifier = Modifier
                    .size(230.dp)
                    .scale(pulseScale)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                Color(0xFF59451A),
                                Color(0xFF211A0B),
                                Color(0xFF111111)
                            )
                        ),
                        CircleShape
                    )
                    .clickable { toggleVoice() },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(174.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFFFFE6A0),
                                    Gold,
                                    Color(0xFF8C641B)
                                )
                            ),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (listening) Icons.Default.Stop
                        else Icons.Default.Mic,
                        contentDescription = "Voice",
                        tint = Color(0xFF17120A),
                        modifier = Modifier.size(66.dp)
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = if (listening) "सुन रहा हूँ…" else "बातचीत शुरू करने के लिए टैप करें",
                color = Gold,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = if (chatOpen) "वापस Voice स्क्रीन पर जाएँ"
                else "लिखकर बातचीत करें",
                color = Color.LightGray,
                modifier = Modifier.clickable {
                    chatOpen = !chatOpen
                }
            )

            Spacer(Modifier.height(18.dp))

            AnimatedVisibility(visible = chatOpen) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(messages) { line ->
                            Surface(
                                color = if (line.role == "user")
                                    Color(0xFF302719)
                                else Color(0xFF1B1B1B),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    line.text,
                                    color = Color.White,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("यहाँ लिखें…") },
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp)
                    )

                    // Options unlock only after typing
                    AnimatedVisibility(visible = input.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { filePicker.launch("*/*") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AttachFile, null)
                                Spacer(Modifier.width(5.dp))
                                Text("File")
                            }

                            Button(
                                onClick = { sendMessage() },
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Send, null)
                                Spacer(Modifier.width(5.dp))
                                Text("Chat")
                            }
                        }
                    }

                    selectedFile?.let {
                        Text(
                            "File चुनी गई: ${it.lastPathSegment ?: "Selected"}",
                            color = Gold
                        )
                    }

                    if (busy) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = Gold
                        )
                    }

                    Text(
                        "ध्यान दें: File चुनने का विकल्प तैयार है; server upload अभी जोड़ना बाकी है।",
                        color = Color.Gray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                "NIGHT",
                color = Color(0xFF777777),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(bottom = 14.dp)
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
                    if (Config.isReady(context)) showSettings = false
                },
                title = { Text("Server Settings") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("Server URL") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = token,
                            onValueChange = { token = it },
                            label = { Text("APP_TOKEN") },
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        Config.save(context, url, token)
                        if (Config.isReady(context)) showSettings = false
                    }) {
                        Text("Save")
                    }
                }
            )
        }
    }
}
