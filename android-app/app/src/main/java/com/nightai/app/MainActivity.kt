package com.nightai.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

private val Gold = Color(0xFFD4AF37)
private val Dark = Color(0xFF101010)
private val Panel = Color(0xFF1B1B1B)

data class ChatLine(
    val role: String,
    val text: String
)

class MainActivity : ComponentActivity() {

    private val permissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val permissions = mutableListOf(
            Manifest.permission.RECORD_AUDIO
        )

        if (Build.VERSION.SDK_INT >= 33) {
            permissions.add(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(
                this, it
            ) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }

        setContent {
            NightHomeScreen()
        }
    }
}

@Composable
private fun NightHomeScreen() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { NightApi(context) }

    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var backgroundRunning by remember { mutableStateOf(false) }
    var showSettings by remember {
        mutableStateOf(!Config.isReady(context))
    }

    val lines = remember {
        mutableStateListOf(
            ChatLine(
                "assistant",
                "नमस्ते! मैं NIGHT हूँ। बोलिए, मैं आपकी क्या मदद कर सकता हूँ?"
            )
        )
    }

    val history = remember {
        mutableStateListOf<Pair<String, String>>()
    }

    val queue = remember {
        mutableStateListOf<PendingAction>()
    }

    val listState = rememberLazyListState()

    fun addMessage(role: String, message: String) {
        lines.add(ChatLine(role, message))

        scope.launch {
            listState.animateScrollToItem(
                lines.lastIndex
            )
        }
    }

    fun sendMessage() {
        val message = input.trim()

        if (message.isBlank() || busy) return

        input = ""
        addMessage("user", message)
        history.add("user" to message)
        busy = true

        scope.launch {
            try {
                val result = api.chat(
                    message,
                    history.toList()
                )

                addMessage("assistant", result.reply)
                history.add("assistant" to result.reply)

                queue.addAll(result.actions)

            } catch (e: Exception) {
                addMessage(
                    "assistant",
                    e.message ?: "Server से संपर्क नहीं हो पाया।"
                )
            } finally {
                busy = false
            }
        }
    }

    fun startBackgroundVoice() {

        if (!Config.isReady(context)) {
            showSettings = true
            return
        }

        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            addMessage(
                "assistant",
                "पहले Microphone permission दें।"
            )
            return
        }

        val intent = Intent(
            context,
            NightVoiceService::class.java
        )

        ContextCompat.startForegroundService(
            context,
            intent
        )

        backgroundRunning = true
    }

    fun stopBackgroundVoice() {

        val intent = Intent(
            context,
            NightVoiceService::class.java
        )

        context.stopService(intent)
        backgroundRunning = false
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold,
            background = Dark,
            surface = Panel
        )
    ) {

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Dark
        ) {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                // TOP BAR

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        "NIGHT AI",
                        color = Gold,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = {
                            showSettings = true
                        }
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Gold
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // MAIN VOICE CIRCLE

                Box(
                    modifier = Modifier
                        .size(190.dp)
                        .background(
                            Color(0xFF292315),
                            CircleShape
                        )
                        .clickable {
                            if (backgroundRunning) {
                                stopBackgroundVoice()
                            } else {
                                startBackgroundVoice()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {

                    Box(
                        modifier = Modifier
                            .size(145.dp)
                            .background(
                                Color(0xFF3A3018),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        Icon(
                            imageVector =
                                if (backgroundRunning)
                                    Icons.Default.Stop
                                else
                                    Icons.Default.Mic,

                            contentDescription = "Voice",

                            tint = Gold,

                            modifier = Modifier.size(64.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    if (backgroundRunning)
                        "NIGHT VOICE ACTIVE"
                    else
                        "TAP TO START VOICE",

                    color = Gold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "आप बोलकर NIGHT से बात कर सकते हैं",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(18.dp))

                // BACKGROUND STATUS

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Panel,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        if (backgroundRunning)
                            "Background Voice चालू है"
                        else
                            "Background Voice बंद है",

                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )

                    TextButton(
                        onClick = {
                            if (backgroundRunning) {
                                stopBackgroundVoice()
                            } else {
                                startBackgroundVoice()
                            }
                        }
                    ) {
                        Text(
                            if (backgroundRunning)
                                "STOP"
                            else
                                "START",
                            color = Gold
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // CHAT HISTORY

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    state = listState,
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    items(lines) { line ->

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = if (line.role == "user")
                                Color(0xFF292315)
                            else
                                Panel,
                            shape = RoundedCornerShape(14.dp)
                        ) {

                            Column(
                                modifier = Modifier.padding(12.dp)
                            ) {

                                Text(
                                    if (line.role == "user")
                                        "YOU"
                                    else
                                        "NIGHT",

                                    color = Gold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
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
                        color = Gold
                    )
                }

                Spacer(Modifier.height(8.dp))

                // TYPING BOX

                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("NIGHT को कुछ लिखकर बताएं...")
                    },
                    maxLines = 3,
                    shape = RoundedCornerShape(18.dp)
                )

                // OPTIONS APPEAR AFTER TYPING

                AnimatedVisibility(
                    visible = input.isNotBlank()
                ) {

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        Button(
                            onClick = {
                                sendMessage()
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Gold
                            ),
                            modifier = Modifier.weight(1f)
                        ) {

                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Chat"
                            )

                            Spacer(Modifier.width(6.dp))

                            Text(
                                "CHAT",
                                color = Color.Black
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                input = ""
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "CLEAR",
                                color = Gold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    "NIGHT AI • Voice Assistant",
                    color = Color.Gray,
                    fontSize = 11.sp
                )
            }

            // ACTION CONFIRMATION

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

                                scope.launch {
                                    try {
                                        val result =
                                            if (current.where == "server") {
                                                api.executeServerAction(current)
                                            } else {
                                                DeviceActions.run(
                                                    context,
                                                    current.name,
                                                    current.args
                                                )
                                            }

                                        addMessage(
                                            "assistant",
                                            result
                                        )

                                    } catch (e: Exception) {
                                        addMessage(
                                            "assistant",
                                            e.message ?: "काम पूरा नहीं हुआ।"
                                        )
                                    }
                                }
                            }
                        ) {
                            Text("हाँ, करो")
                        }
                    },

                    dismissButton = {
                        TextButton(
                            onClick = {
                                queue.removeAt(0)
                                addMessage(
                                    "assistant",
                                    "ठीक है, रद्द कर दिया।"
                                )
                            }
                        ) {
                            Text("नहीं")
                        }
                    }
                )
            }

            // SETTINGS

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
                        if (Config.isReady(context)) {
                            showSettings = false
                        }
                    },

                    title = {
                        Text("NIGHT Server Settings")
                    },

                    text = {
                        Column(
                            verticalArrangement =
                                Arrangement.spacedBy(8.dp)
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

                                if (Config.isReady(context)) {
                                    showSettings = false
                                }
                            }
                        ) {
                            Text("SAVE")
                        }
                    }
                )
            }
        }
    }
}
