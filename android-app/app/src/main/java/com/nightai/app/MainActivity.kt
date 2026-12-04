package com.nightai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NightScreen() }
    }
}

private data class ChatLine(val role: String, val text: String)

private val NightRed = Color(0xFFFF1838)
private val NightDark = Color(0xFF050509)

@Composable
private fun NightScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { NightApi(context) }
    val voice = remember { VoiceController(context) }

    val lines = remember {
        mutableStateListOf(
            ChatLine("assistant", "नमस्ते! मैं NIGHT हूँ। बताओ, क्या करना है?")
        )
    }

    val queue = remember { mutableStateListOf<PendingAction>() }
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var speaking by remember { mutableStateOf(false) }
    var handsFree by remember { mutableStateOf(false) }

    var activated by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    val status = when {
        listening -> "LISTENING"
        busy -> "THINKING"
        speaking -> "RESPONDING"
        else -> "SYSTEM READY"
    }

    DisposableEffect(Unit) {
        onDispose { voice.destroy() }
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.size - 1)
        }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {}

    LaunchedEffect(Unit) {
        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE
        )

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(
                context, it
            ) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    fun runAction(action: PendingAction) {
        if (action.where == "server") {
            scope.launch {
                try {
                    val result = api.executeServerAction(action)
                    lines.add(ChatLine("assistant", "✅ $result"))
                } catch (e: Exception) {
                    lines.add(
                        ChatLine(
                            "assistant",
                            "⚠️ ${e.message ?: "कार्रवाई नहीं हो पाई"}"
                        )
                    )
                }
            }
        } else {
            val result = DeviceActions.run(
                context, action.name, action.args
            )

            if (result.isNotBlank()) {
                lines.add(ChatLine("assistant", result))
            }
        }
    }

    fun sendMessage(text: String) {
        val message = text.trim()

        if (message.isEmpty() || busy) return

        if (!Config.isReady(context)) {
            showSettings = true
            return
        }

        val history = lines.drop(1).map {
            it.role to it.text
        }

        lines.add(ChatLine("user", message))
        input = ""
        busy = true
        speaking = false
        activated = true
        showChat = true
        showMenu = false

        scope.launch {
            try {
                val result = api.chat(message, history)

                lines.add(
                    ChatLine("assistant", result.reply)
                )

                speaking = true
                voice.speak(result.reply)

                val estimatedDuration =
                    (result.reply.length * 65L)
                        .coerceIn(1500L, 12000L)

                val (automatic, confirmation) =
                    result.actions.partition {
                        it.where == "device" &&
                            it.name in DeviceActions.AUTO
                    }

                automatic.forEach { runAction(it) }
                queue.addAll(confirmation)

                busy = false

                delay(estimatedDuration)
                speaking = false

            } catch (e: Exception) {
                speaking = false
                lines.add(
                    ChatLine(
                        "assistant",
                        "⚠️ ${e.message ?: "सर्वर से कनेक्शन नहीं हुआ।"}"
                    )
                )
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
            permissionLauncher.launch(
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
            primary = NightRed,
            background = NightDark,
            surface = Color(0xFF12121B),
            onSurface = Color.White
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF16070D),
                            NightDark,
                            Color(0xFF080D18)
                        )
                    )
                )
                .systemBarsPadding()
        ) {
            val eyeSize =
                (maxWidth * 0.78f).coerceIn(220.dp, 310.dp)

            // HEADER
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "NIGHT AI",
                    color = Color.White,
                    fontSize = 27.sp,
                    letterSpacing = 7.sp
                )

                Text(
                    "FUTURE INTELLIGENCE · 3000",
                    color = NightRed,
                    fontSize = 9.sp,
                    letterSpacing = 3.sp
                )
            }

            // MAIN AI EYE
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-20).dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedEye(
                    status = status,
                    eyeSize = eyeSize,
                    onTap = {
                        activated = true
                        showMenu = false
                    },
                    onDoubleTap = {
                        activated = true
                        showMenu = !showMenu
                    }
                )

                Spacer(Modifier.height(24.dp))

                Text(
                    status,
                    color = if (
                        listening || busy || speaking
                    ) NightRed else Color.LightGray,
                    fontSize = 13.sp,
                    letterSpacing = 4.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    when {
                        listening -> "NIGHT IS LISTENING"
                        busy -> "PROCESSING YOUR REQUEST"
                        speaking -> "NIGHT IS RESPONDING"
                        else -> "TAP TO ACTIVATE"
                    },
                    color = Color.Gray,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )
            }

            // DOUBLE TAP OPTIONS
            AnimatedVisibility(
                visible = showMenu && !showChat,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = eyeSize / 2 + 95.dp),
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(10.dp)
                    ) {
                        NightMenuButton("CHAT") {
                            showChat = true
                            showMenu = false
                        }

                        NightMenuButton("SETTINGS") {
                            showSettings = true
                            showMenu = false
                        }
                    }

                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(10.dp)
                    ) {
                        NightMenuButton("VOICE") {
                            handsFree = !handsFree
                            voice.handsFree = handsFree
                            if (handsFree && !listening) {
                                toggleMic()
                            }
                        }

                        NightMenuButton("HISTORY") {
                            showChat = true
                            showMenu = false
                        }
                    }
                }
            }

            // SINGLE TAP ACTIVATION INPUT
            AnimatedVisibility(
                visible = activated && !showChat,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(14.dp),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text("Talk to NIGHT...")
                        },
                        maxLines = 2,
                        shape = RoundedCornerShape(20.dp)
                    )

                    IconButton(onClick = {
                        toggleMic()
                    }) {
                        Icon(
                            if (listening) Icons.Default.Stop
                            else Icons.Default.Mic,
                            contentDescription = "Microphone",
                            tint = NightRed
                        )
                    }

                    IconButton(onClick = {
                        sendMessage(input)
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = NightRed
                        )
                    }
                }
            }

            // CHAT PANEL
            AnimatedVisibility(
                visible = showChat,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 490.dp),
                    color = Color(0xF5101019),
                    shape = RoundedCornerShape(
                        topStart = 26.dp,
                        topEnd = 26.dp
                    ),
                    border = BorderStroke(
                        1.dp,
                        NightRed.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .padding(14.dp)
                            .imePadding()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "NIGHT CHAT",
                                color = NightRed,
                                modifier = Modifier.weight(1f),
                                letterSpacing = 3.sp
                            )

                            TextButton(onClick = {
                                showChat = false
                            }) {
                                Text("CLOSE", color = Color.LightGray)
                            }
                        }

                        HorizontalDivider(
                            color = NightRed.copy(alpha = 0.25f)
                        )

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .heightIn(
                                    min = 100.dp,
                                    max = 285.dp
                                ),
                            state = listState,
                            verticalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {
                            items(lines) { line ->
                                Surface(
                                    color = if (line.role == "user")
                                        Color(0xFF28151C)
                                    else Color(0xFF191923),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            if (line.role == "user")
                                                "YOU" else "NIGHT",
                                            color = NightRed,
                                            fontSize = 10.sp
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
                                modifier = Modifier.fillMaxWidth(),
                                color = NightRed
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = input,
                                onValueChange = { input = it },
                                modifier = Modifier.weight(1f),
                                placeholder = {
                                    Text("Ask NIGHT anything...")
                                },
                                maxLines = 3
                            )

                            IconButton(onClick = {
                                voice.stopSpeaking()
                                toggleMic()
                            }) {
                                Icon(
                                    if (listening) Icons.Default.Stop
                                    else Icons.Default.Mic,
                                    contentDescription = "Mic",
                                    tint = NightRed
                                )
                            }

                            IconButton(onClick = {
                                sendMessage(input)
                            }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = NightRed
                                )
                            }
                        }
                    }
                }
            }

            // SETTINGS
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
                    title = {
                        Text("NIGHT SETTINGS")
                    },
                    text = {
                        Column(
                            verticalArrange
