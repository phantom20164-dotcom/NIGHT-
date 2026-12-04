package com.nightai.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NightHome() }
    }
}

private data class ChatLine(val role: String, val text: String)

private val NightBlack = Color(0xFF030609)
private val NightBlue = Color(0xFF087FA8)
private val NightCyan = Color(0xFF62E8FF)
private val NightPurple = Color(0xFF9B70FF)

@Composable
private fun NightHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { NightApi(context) }

    val messages = remember { mutableStateListOf<ChatLine>() }

    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("NIGHT तैयार है") }

    fun startVoice() {
        try {
            val i = Intent(context, NightVoiceService::class.java).apply {
                action = NightVoiceService.ACTION_START
            }
            ContextCompat.startForegroundService(context, i)
            listening = true
            statusText = "NIGHT सुन रहा है..."
        } catch (_: Exception) {
            listening = false
            statusText = "Voice शुरू नहीं हो पाया"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoice()
        } else {
            statusText = "Voice के लिए Microphone permission जरूरी है"
        }
    }

    fun toggleVoice() {
        if (listening) {
            context.stopService(Intent(context, NightVoiceService::class.java))
            listening = false
            statusText = "NIGHT तैयार है"
        } else if (
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startVoice()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun sendMessage() {
        val message = input.trim()
        if (message.isBlank() || busy) return

        messages.add(ChatLine("user", message))
        input = ""
        chatOpen = true

        // 1. Phone app launch command
        val app = LocalBrain.appName(message)
        if (app != null) {
            try {
                val result = DeviceActions.run(
                    context, "open_app",
                    JSONObject().put("app_name", app)
                )
                messages.add(ChatLine("assistant", result))
            } catch (_: Exception) {
                messages.add(ChatLine("assistant", "यह ऐप नहीं खुल पाया। ऐप का नाम जाँचें।"))
            }
            return
        }

        // 2. Offline local answer
        val localAnswer = LocalBrain.answer(message)
        if (localAnswer != null) {
            messages.add(ChatLine("assistant", localAnswer))
            statusText = "Offline जवाब तैयार है"
            return
        }

        // 3. Only difficult questions go to server
        if (!Config.isReady(context)) {
            messages.add(
                ChatLine(
                    "assistant",
                    "मैं आपकी बात समझ रहा हूँ। इस सवाल का सही जवाब देने के लिए ऑनलाइन जानकारी चाहिए। अभी मैं सामान्य बातचीत और फोन के कुछ काम ऑफलाइन कर सकता हूँ।"
                )
            )
            statusText = "Offline Mode"
            return
        }

        busy = true
        statusText = "NIGHT सोच रहा है..."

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

                statusText = "जवाब तैयार है"

            } catch (_: Exception) {
                messages.add(
                    ChatLine(
                        "assistant",
                        "अभी मुझे इस सवाल की जानकारी नहीं है। सामान्य बातचीत और फोन के काम हम ऑफलाइन जारी रख सकते हैं।"
                    )
                )
                statusText = "Offline Mode"
            } finally {
                busy = false
            }
        }
    }

    val transition = rememberInfiniteTransition(label = "night-eye")

    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    busy -> 1200
                    listening -> 1800
                    else -> 9000
                },
                easing = LinearEasing
            )
        ),
        label = "eye-rotation"
    )

    val innerRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(6500, easing = LinearEasing)
        ),
        label = "inner-rotation"
    )

    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = if (listening || busy) 1.09f else 1.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                if (listening || busy) 650 else 2200,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eye-pulse"
    )

    val eyeColor by animateColorAsState(
        targetValue = when {
            busy -> NightPurple
            listening -> NightCyan
            else -> NightBlue
        },
        animationSpec = tween(700),
        label = "eye-color"
    )

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = NightCyan,
            background = NightBlack,
            surface = Color(0xFF101820)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(NightBlack)
                .systemBarsPadding()
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(controlsVisible) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = NightCyan
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Animated AI Eye
            Box(
                modifier = Modifier
                    .size(270.dp)
                    .scale(pulse)
                    .clickable {
                        controlsVisible = !controlsVisible
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(260.dp)
                        .graphicsLayer { rotationZ = rotation }
                        .border(3.dp, eyeColor, CircleShape)
                        .padding(12.dp)
                        .border(1.dp, NightCyan.copy(alpha = 0.7f), CircleShape)
                )

                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .graphicsLayer { rotationZ = innerRotation }
                        .border(2.dp, NightPurple.copy(alpha = 0.8f), CircleShape)
                )

                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    eyeColor.copy(alpha = 0.9f),
                                    eyeColor.copy(alpha = 0.25f),
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        )
                        .border(2.dp, eyeColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color.White, eyeColor, Color(0xFF06131D))
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "N",
                            color = Color(0xFF031018),
                            style = MaterialTheme.typography.displayMedium
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                statusText,
                color = eyeColor,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                if (controlsVisible) "Voice और Chat विकल्प खुले हैं"
                else "शुरू करने के लिए AI Eye पर टैप करें",
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )

            AnimatedVisibility(controlsVisible) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { toggleVoice() }) {
                            Icon(
                                if (listening) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(if (listening) "Voice बंद" else "Voice शुरू")
                        }

                        OutlinedButton(onClick = { chatOpen = !chatOpen }) {
                            Text(if (chatOpen) "Chat बंद" else "Chat खोलें")
                        }
                    }

                    AnimatedVisibility(chatOpen) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                items(messages) { line ->
                                    Surface(
                                        color = if (line.role == "user")
                                            Color(0xFF123344)
                                        else Color(0xFF17212A),
                                        shape = RoundedCornerShape(13.dp)
                                    ) {
                                        Text(
                                            line.text,
                                            color = Color.White,
                                            modifier = Modifier.padding(11.dp)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = input,
                                onValueChange = { input = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text("NIGHT से बात करें...")
                                },
                                maxLines = 3
                            )

                            Button(
                                onClick = { sendMessage() },
                                enabled = input.isNotBlank() && !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null)
                                Spacer(Modifier.width(7.dp))
                                Text("Send")
                            }

                            if (busy) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                "NIGHT AI",
                color = Color(0xFF52616C),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        if (showSettings) {
            SettingsDialog(context) { showSettings = false }
        }
    }
}
