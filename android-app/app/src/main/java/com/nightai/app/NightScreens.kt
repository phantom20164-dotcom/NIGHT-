package com.nightai.app

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun MainActivity.ChatScreen() {

    val act = this

    BackHandler {
        screen = 0
    }

    var draft by remember {
        mutableStateOf("")
    }

    val tick = chatTick

    val log = remember(tick) {
        NightData.getLog(150)
    }

    val scroll = rememberScrollState()

    val assistant = remember {
        OfflineAssistant(applicationContext)
    }

    fun sendMessage() {

        val message = draft.trim()

        if (message.isBlank()) return

        // STOP MICROPHONE DURING CHAT

        if (NightVoiceService.isRunning) {

            NightVoiceService.stop(act)
            active = false
        }

        // SAVE USER MESSAGE

        NightData.addLog("u", message)

        draft = ""

        // OFFLINE AI REPLY

        val answer = try {

            assistant.reply(message)

        } catch (_: Exception) {

            "माफ़ कीजिए, अभी जवाब तैयार नहीं हो पाया। फिर कोशिश करें।"
        }

        // SAVE NIGHT REPLY

        NightData.addLog("n", answer)

        chatTick++
    }

    LaunchedEffect(log.size, tick) {
        scroll.animateScrollTo(Int.MAX_VALUE)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF05070F))
            .statusBarsPadding()
            .padding(16.dp)
    ) {

        Title("बातचीत")

        Spacer(Modifier.height(12.dp))

        // CHAT HISTORY

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll),

            verticalArrangement =
                Arrangement.spacedBy(10.dp)
        ) {

            log.forEach { (who, text) ->

                when (who) {

                    "u" -> BasicText(
                        "तुम: $text",
                        style = TextStyle(
                            color = Color(0xFFB7C4E0),
                            fontSize = 15.sp
                        )
                    )

                    "n" -> BasicText(
                        "NIGHT: $text",
                        style = TextStyle(
                            color = Color(0xFF00E5FF),
                            fontSize = 15.sp
                        )
                    )

                    else -> BasicText(
                        "• $text",
                        style = TextStyle(
                            color = Color(0xFF6B7690),
                            fontSize = 12.sp
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // MESSAGE INPUT

        OutlinedTextField(
            value = draft,

            onValueChange = {
                draft = it
            },

            modifier = Modifier.fillMaxWidth(),

            label = {
                Text("NIGHT से बात करें…")
            },

            singleLine = false,

            maxLines = 4,

            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Send
            )
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),

            horizontalArrangement =
                Arrangement.spacedBy(10.dp),

            verticalAlignment =
                Alignment.CenterVertically
        ) {

            // SEND BUTTON

            Button(
                onClick = {
                    sendMessage()
                },

                modifier = Modifier.weight(1f),

                enabled = draft.isNotBlank()
            ) {
                Text("भेजें")
            }

            // BACK BUTTON

            Button(
                onClick = {
                    screen = 0
                },

                modifier = Modifier.weight(1f)
            ) {
                Text("वापस")
            }
        }

        Spacer(Modifier.height(4.dp))

        Info(
            "Text Chat Offline Brain से काम करता है। Chat खोलने पर Voice Mic रोक दिया जाता है।"
        )
    }
}

@Composable
internal fun MainActivity.DataScreen() {

    BackHandler {
        screen = 0
    }

    val tick = chatTick

    val pairs = remember(tick, dataMsg) {
        NightData.pairCount()
    }

    val lines = remember(tick, dataMsg) {
        NightData.logCount()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF05070F))
            .statusBarsPadding()
            .padding(20.dp),

        verticalArrangement =
            Arrangement.spacedBy(14.dp)
    ) {

        Title("डेटा सेव / लोड")

        Info(
            "सीखे हुए जवाब: $pairs   |   बातचीत की लाइनें: $lines"
        )

        Btn("डेटा डाउनलोड करो (फाइल में सेव)") {
            startExport()
        }

        Btn("डेटा अपलोड करो (फाइल से लोड)") {
            startImport()
        }

        if (dataMsg.isNotEmpty()) {
            Info(dataMsg)
        }

        Info(
            "डाउनलोड की गई फाइल को किसी भी फोन या ऐप वर्जन में अपलोड करोगे तो नाइट सब कुछ याद कर लेगा।"
        )

        Btn("वापस") {
            screen = 0
        }
    }
}

@Composable
internal fun MainActivity.SettingsScreen() {

    val act = this

    BackHandler {
        screen = 0
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF05070F))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),

        verticalArrangement =
            Arrangement.spacedBy(14.dp)
    ) {

        Title("सेटिंग")

        MaterialTheme(
            colorScheme = darkColorScheme()
        ) {
            Surface(
                color = Color.Transparent,
                contentColor = Color.White
            ) {
                ServerSettingsSection()
            }
        }

        Btn("लड़के की आवाज़") {

            NightData.setFact("voice", "boy")

            settingsMsg = "लड़के की आवाज़ चुनी गई।"
        }

        Btn("लड़की की आवाज़") {

            NightData.setFact("voice", "girl")

            settingsMsg = "लड़की की आवाज़ चुनी गई।"
        }

        Btn("बाकी ऐप के ऊपर खुलने की अनुमति दो") {

            try {

                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )

            } catch (e: Exception) {

                settingsMsg = "यह सेटिंग नहीं खुल पाई।"
            }
        }

        if (active) {

            Btn("सुनना बंद करो") {

                NightVoiceService.stop(act)

                active = false

                settingsMsg = "सुनना बंद हो गया।"
            }
        }

        if (settingsMsg.isNotEmpty()) {
            Info(settingsMsg)
        }

        Btn("वापस") {
            screen = 0
        }
    }
}
