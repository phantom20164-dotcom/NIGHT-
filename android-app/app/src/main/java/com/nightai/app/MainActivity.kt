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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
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
        setContent {
            NightHome()
        }
    }
}

private data class ChatLine(
    val role: String,
    val text: String
)

private val Gold = Color(0xFFE0B94F)
private val Dark = Color(0xFF05070C)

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
    var showSettings by remember { mutableStateOf(false) }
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
                if (Config.isReady(context)) {

                    val serviceIntent = Intent(
                        context,
                        NightVoiceService::class.java
                    ).setAction(
                        NightVoiceService.ACTION_START
                    )

                    ContextCompat.startForegroundService(
                        context,
                        serviceIntent
                    )

                    listening = true

                } else {
                    showSettings = true
                }
            }
        }

    fun toggleVoice() {

        chatOpen = true

        if (listening) {

            context.stopService(
                Intent(context, NightVoiceService::class.java)
            )

            listening = false
            return
        }

        if (!Config.isReady(context)) {
            showSettings = true
            return
        }

        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
            return
        }

        try {
            val serviceIntent = Intent(
                context,
                NightVoiceService::class.java
            ).setAction(
                NightVoiceService.ACTION_START
            )

            ContextCompat.startForegroundService(
                context,
                serviceIntent
            )

            listening = true

        } catch (e: Exception) {
            listening = false
        }
    }

    fun sendMessage() {

        val message = input.trim()

        if (message.isEmpty() || busy) return

        if (!Config.isReady(context)) {
            showSettings = true
            return
        }

        messages.add(
            ChatLine("user", message)
        )

        input = ""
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

            } catch (e: Exception) {

                messages.add(
                    ChatLine(
                        "assistant",
                        "कनेक्शन में दिक्कत है। कृपया दोबारा कोशिश करें।"
                    )
                )

            } finally {
                busy = false
            }
        }
    }

    // ROBOTIC ORB COLORS

    val orbTargetColor = when {
        busy -> Color(0xFFB34DFF)
        listening -> Color(0xFF00E5FF)
        else -> Color(0xFF167BFF)
    }

    val orbColor by animateColorAsState(
        targetValue = orbTargetColor,
        animationSpec = tween(1000),
        label = "night-orb-color"
    )

    // ROBOTIC PULSE ANIMATION

    val transition = rememberInfiniteTransition(
        label = "night-orb-animation"
    )

    val orbScale by transition.animateFloat(
        initialValue = 0.97f,
        targetValue = if (listening || busy) 1.12f else 1.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (listening || busy) 700 else 2400,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "night-orb-scale"
    )

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold,
            background = Dark,
            surface = Color(0xFF171B25),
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

            // HIDDEN TOP OPTIONS

            AnimatedVisibility(
                visible = chatOpen
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {

                    IconButton(
                        onClick = {
                            showSettings = true
                        }
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = orbColor
                        )
                    }

                    IconButton(
                        onClick = {
                            chatOpen = false
                        }
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(
                Modifier.weight(1f)
            )

            // MAIN ROBOTIC ENERGY CIRCLE

            Box(
                modifier = Modifier
                    .size(270.dp)
                    .scale(orbScale)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                orbColor.copy(alpha = 0.80f),
                                orbColor.copy(alpha = 0.30f),
                                Color.Transparent
                            )
                        ),
                        CircleShape
                    )
                    .clickable {
                        toggleVoice()
                    },
                contentAlignment = Alignment.Center
            ) {

                Box(
                    modifier = Modifier
                        .size(205.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.95f),
                                    orbColor.copy(alpha = 0.90f),
                                    Color(0xFF06101E),
                                    Dark
                                )
                            ),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {

                    Box(
                        modifier = Modifier
                            .size(150.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        orbColor.copy(alpha = 0.85f),
                                        Color(0xFF07101B)
                                    )
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        Icon(
                            imageVector = if (listening) {
                                Icons.Default.Stop
                            } else {
                                Icons.Default.Mic
                            },
                            contentDescription = "NIGHT Voice",
                            tint = Color.White,
                            modifier = Modifier.size(65.dp)
                        )
                    }
                }
            }

            Spacer(
                Modifier.height(30.dp)
            )

            Text(
                text = when {
                    busy -> "सोच रहा हूँ…"
                    listening -> "सुन रहा हूँ…"
                    else -> "NIGHT AI"
                },
                color = orbColor,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )

            Spacer(
                Modifier.height(12.dp)
            )

            Text(
                text = if (chatOpen) {
                    "बातचीत के विकल्प खुले हैं"
                } else {
                    "शुरू करने के लिए Circle पर टैप करें"
                },
                color = Color.LightGray,
                textAlign = TextAlign.Center
            )

            // CHAT OPTIONS ONLY AFTER CIRCLE TAP

            AnimatedVisibility(
                visible = chatOpen
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 190.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        items(messages) { line ->

                            Surface(
                                color = if (line.role == "user") {
                                    Color(0xFF15354B)
                                } else {
                                    Color(0xFF1B1B1B)
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {

                                Text(
                                    text = line.text,
                                    color = Color.White,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = input,
                        onValueChange = {
                            input = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("यहाँ लिखें…")
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp)
                    )

                    AnimatedVisibility(
                        visible = input.isNotBlank()
                    ) {

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {

                            OutlinedButton(
                                onClick = {
                                    filePicker.launch("*/*")
                                },
                                modifier = Modifier.weight(1f)
                            ) {

                                Icon(
                                    Icons.Default.AttachFile,
                                    contentDescription = null
                                )

                                Spacer(
                                    Modifier.width(5.dp)
                                )

                                Text("File")
                            }

                            Button(
                                onClick = {
                                    sendMessage()
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            ) {

                                Icon(
                                    Icons.Default.Send,
                                    contentDescription = null
                                )

                                Spacer(
                                    Modifier.width(5.dp)
                                )

                                Text("Send")
                            }
                        }
                    }

                    selectedFile?.let {
                        Text(
                            "File चुनी गई",
                            color = orbColor
                        )
                    }

                    if (busy) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = orbColor
                        )
                    }
                }
            }

            Spacer(
                Modifier.weight(1f)
            )

            Text(
                "NIGHT AI",
                color = Color.DarkGray,
                modifier = Modifier.padding(bottom = 14.dp)
            )
        }

        // SETTINGS DIALOG

        if (showSettings) {

            var url by remember {
                mutableStateOf(
                    Config.serverUrl(context)
                )
            }

            var token by remember {
                mutableStateOf(
                    Config.token(context)
                )
            }

            AlertDialog(
                onDismissRequest = {
                    showSettings = false
                },
                title = {
                    Text("Server Settings")
                },
                text = {

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        OutlinedTextField(
                            value = url,
                            onValueChange = {
                                url = it
                            },
                            label = {
                                Text("Server URL")
                            },
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = token,
                            onValueChange = {
                                token = it
                            },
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
                            Config.save(
                                context,
                                url,
                                token
                            )

                            showSettings = false
                        }
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showSettings = false
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
