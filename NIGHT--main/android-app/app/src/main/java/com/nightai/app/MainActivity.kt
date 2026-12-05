
package com.nightai.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.dark(
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {
            NightHome()
        }
    }
}

private data class ChatLine(
    val role: String,
    val text: String
)

private val NightBlack = Color(0xFF000000)
private val NightBlue = Color(0xFF1E90FF)
private val NightCyan = Color(0xFF62E8FF)
private val NightPurple = Color(0xFF9B70FF)

private fun ringColor(phase: Float): Color {
    val t = (sin(phase * 0.7f) + 1f) / 2f
    val u = (sin(phase * 0.4f + 1.5f) + 1f) / 2f * 0.55f

    return lerp(
        lerp(NightBlue, NightCyan, t),
        NightPurple,
        u
    )
}

@Composable
private fun NightHome() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val api = remember {
        NightApi(context)
    }

    // Local memory system
    val memory = remember {
        NightMemoryController(context)
    }

    val messages = remember {
        mutableStateListOf<ChatLine>()
    }

    val listState = rememberLazyListState()

    var input by remember {
        mutableStateOf("")
    }

    var busy by remember {
        mutableStateOf(false)
    }

    var chatOpen by remember {
        mutableStateOf(false)
    }

    var controlsVisible by remember {
        mutableStateOf(false)
    }

    var showSettings by remember {
        mutableStateOf(false)
    }

    var hint by remember {
        mutableStateOf<String?>(null)
    }

    val running by NightVoiceService.state.collectAsState()

    var angle by remember {
        mutableFloatStateOf(0f)
    }

    var phase by remember {
        mutableFloatStateOf(0f)
    }

    val speed by rememberUpdatedState(
        if (busy) 220f else 70f
    )

    // Voice animation
    LaunchedEffect(running) {

        if (running) {

            var last = withFrameNanos { it }

            while (true) {

                val now = withFrameNanos { it }

                val dt = (now - last) / 1_000_000_000f

                last = now

                angle = (angle + dt * speed) % 360f

                phase += dt
            }
        }
    }

    LaunchedEffect(hint) {

        if (hint != null) {
            delay(3500)
            hint = null
        }
    }

    LaunchedEffect(messages.size) {

        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(
                messages.lastIndex
            )
        }
    }

    // Start voice service
    fun startVoice() {

        try {

            val intent = Intent(
                context,
                NightVoiceService::class.java
            ).apply {
                action = NightVoiceService.ACTION_START
            }

            ContextCompat.startForegroundService(
                context,
                intent
            )

        } catch (_: Exception) {

            hint = "Voice शुरू नहीं हो पाया"
        }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {

            if (
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            ) {

                startVoice()

            } else {

                hint = "Voice के लिए Microphone permission जरूरी है"
            }
        }

    // Voice ON/OFF
    fun toggleVoice() {

        if (running) {

            context.stopService(
                Intent(
                    context,
                    NightVoiceService::class.java
                )
            )

        } else if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {

            startVoice()

        } else {

            val perms = buildList {

                add(Manifest.permission.RECORD_AUDIO)

                add(Manifest.permission.READ_CONTACTS)

                add(Manifest.permission.CALL_PHONE)

                if (Build.VERSION.SDK_INT >= 33) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }

            }.toTypedArray()

            permissionLauncher.launch(perms)
        }
    }

    // MAIN MESSAGE SYSTEM
    fun sendMessage() {

        val message = input.trim()

        if (message.isBlank() || busy) return

        messages.add(
            ChatLine("user", message)
        )

        input = ""

        val lowerMessage = message.lowercase()

        // Remember commands
        val rememberPrefixes = listOf(
            "याद रखो",
            "याद रखना",
            "remember that",
            "remember"
        )

        val rememberPrefix = rememberPrefixes.firstOrNull {
            lowerMessage.startsWith(it)
        }

        if (rememberPrefix != null) {

            val content = message
                .substring(rememberPrefix.length)
                .trim()

            val saved = content.isNotBlank() &&
                memory.saveMemory(
                    title = content.take(60),
                    content = content,
                    category = "personal"
                )

            messages.add(
                ChatLine(
                    "assistant",
                    if (saved) {
                        "यह जानकारी NIGHT AI की लोकल Memory में सेव हो गई।"
                    } else {
                        "कृपया बताएं कि मुझे क्या याद रखना है।"
                    }
                )
            )

            return
        }

        // Recall commands
        val recallPrefixes = listOf(
            "याद दिलाओ",
            "मेरी यादें खोजो",
            "recall"
        )

        val recallPrefix = recallPrefixes.firstOrNull {
            lowerMessage.startsWith(it)
        }

        if (recallPrefix != null) {

            val query = message
                .substring(recallPrefix.length)
                .trim()

            val found = if (query.isBlank()) {
                memory.getMemories()
            } else {
                memory.findMemory(query)
            }

            val answer = if (found.isEmpty()) {

                "इस विषय की कोई सेव की हुई याद नहीं मिली।"

            } else {

                found.joinToString("\n\n") { item ->

                    "• ${item.optString("title")}\n" +
                    item.optString("content")
                }
            }

            messages.add(
                ChatLine("assistant", answer)
            )

            return
        }

        // Existing offline phone system
        val offline = try {

            PhoneBrain.handle(
                context,
                message
            )

        } catch (_: Exception) {

            null
        }

        if (offline != null) {

            messages.add(
                ChatLine("assistant", offline)
            )

            return
        }

        // Online server only when configured
        if (!Config.isReady(context)) {

            messages.add(
                ChatLine(
                    "assistant",
                    PhoneBrain.fallback()
                )
            )

            return
        }

        busy = true

        scope.launch {

            try {

                val history = messages
                    .dropLast(1)
                    .map {
                        it.role to it.text
                    }

                val result = api.chat(
                    message,
                    history
                )

                messages.add(
                    ChatLine(
                        "assistant",
                        result.reply
                    )
                )

                result.actions.forEach { action ->

                    messages.add(
                        ChatLine(
                            "assistant",
                            "इस काम के लिए पुष्टि आवश्यक है: ${action.name}"
                        )
                    )
                }

            } catch (_: Exception) {

                messages.add(
                    ChatLine(
                        "assistant",
                        "अभी सर्वर से जवाब नहीं मिल पाया। थोड़ी देर बाद कोशिश करें।"
                    )
                )

            } finally {

                busy = false
            }
        }
    }

    val ringSize by animateDpAsState(
        targetValue = if (chatOpen) 170.dp else 300.dp,
        animationSpec = tween(400),
        label = "ring-size"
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
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {

            // Settings area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.CenterEnd
            ) {

                if (controlsVisible) {

                    IconButton(
                        onClick = {
                            showSettings = true
                        }
                    ) {

                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = NightCyan
                        )
                    }
                }
            }

            // Main animated circle
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {

                Box(
                    modifier = Modifier
                        .size(ringSize)
                        .pointerInput(Unit) {

                            detectTapGestures(

                                onTap = {
                                    toggleVoice()
                                },

                                onDoubleTap = {

                                    controlsVisible =
                                        !controlsVisible

                                    if (!controlsVisible) {
                                        chatOpen = false
                                    }
                                }
                            )
                        }
                ) {

                    Canvas(
                        modifier = Modifier.fillMaxSize()
                    ) {

                        val c = center

                        val pulse = if (running) {
                            1f + 0.015f * sin(phase * 2.2f)
                        } else {
                            1f
                        }

                        val radius =
                            size.minDimension / 2f * 0.80f * pulse

                        val col = if (running) {
                            ringColor(phase)
                        } else {
                            NightBlue
                        }

                        // Outer glow
                        for (i in 1..6) {

                            drawCircle(
                                color = col.copy(alpha = 0.06f),
                                radius = radius,
                                center = c,
                                style = Stroke(
                                    width = (6 + i * 9).dp.toPx()
                                )
                            )
                        }

                        // Inner glow
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    col.copy(alpha = 0.16f)
                                ),
                                center = c,
                                radius = radius
                            ),
                            radius = radius,
                            center = c
                        )

                        // Main ring
                        rotate(
                            degrees = angle,
                            pivot = c
                        ) {

                            drawCircle(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        col.copy(alpha = 0.05f),
                                        col,
                                        Color.White,
                                        col,
                                        col.copy(alpha = 0.05f)
                                    ),
                                    center = c
                                ),
                                radius = radius,
                                center = c,
                                style = Stroke(
                                    width = 7.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            )
                        }

                        // Inner rotating ring
                        rotate(
                            degrees = -angle * 0.6f,
                            pivot = c
                        ) {

                            drawCircle(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        col.copy(alpha = 0.8f),
                                        Color.Transparent
                                    ),
                                    center = c
                                ),
                                radius = radius * 0.92f,
                                center = c,
                                style = Stroke(
                                    width = 2.dp.toPx()
                                )
                            )
                        }
                    }
                }

                hint?.let {

                    Text(
                        it,
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(
                            Alignment.BottomCenter
                        )
                    )
                }
            }

            // Chat and phone controls
            AnimatedVisibility(controlsVisible) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    if (chatOpen) {

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {

                            items(messages) { line ->

                                Surface(
                                    color = if (line.role == "user") {
                                        Color(0xFF123344)
                                    } else {
                                        Color(0xFF17212A)
                                    },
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            OutlinedTextField(
                                value = input,
                                onValueChange = {
                                    input = it
                                },
                                modifier = Modifier.weight(1f),
                                placeholder = {
                                    Text("NIGHT से बात करें...")
                                },
                                maxLines = 3
                            )

                            IconButton(
                                onClick = {
                                    sendMessage()
                                },
                                enabled = input.isNotBlank() && !busy
                            ) {

                                Icon(
                                    Icons.Default.Send,
                                    contentDescription = "Send",
                                    tint = NightCyan
                            
