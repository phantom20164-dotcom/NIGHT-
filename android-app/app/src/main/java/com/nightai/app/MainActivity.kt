package com.nightai.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    internal var active by mutableStateOf(false)
    internal var screen by mutableStateOf(0)
    internal var chatTick by mutableStateOf(0)
    internal var dataMsg by mutableStateOf("")
    internal var settingsMsg by mutableStateOf("")

    private lateinit var modelPicker: NightModelPicker

    internal val reqExport = 901
    internal val reqImport = 902

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        modelPicker = NightModelPicker(this) { message ->
            settingsMsg = message
        }

        NightData.init(this)
        NightBus.onLine = { chatTick++ }

        setContent {
            Root()
        }
    }

    override fun onResume() {
        super.onResume()
        active = NightVoiceService.isRunning
    }

    override fun onDestroy() {
        NightBus.onLine = null
        super.onDestroy()
    }

    internal fun hasMic(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED

    // DATA EXPORT

    internal fun startExport() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "application/json"
        i.putExtra(Intent.EXTRA_TITLE, "NIGHT-AI-data.json")
        startActivityForResult(i, reqExport)
    }

    // DATA IMPORT

    internal fun startImport() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        startActivityForResult(i, reqImport)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        val uri = data?.data

        if (resultCode != RESULT_OK || uri == null) return

        try {
            if (requestCode == reqExport) {

                contentResolver.openOutputStream(uri)?.use {
                    it.write(NightData.exportJson().toByteArray())
                }

                dataMsg = "डेटा फाइल में सेव हो गया।"

            } else if (requestCode == reqImport) {

                val text = contentResolver.openInputStream(uri)
                    ?.use {
                        it.readBytes().toString(Charsets.UTF_8)
                    } ?: ""

                dataMsg = if (NightData.importJson(text)) {
                    "डेटा लोड हो गया।"
                } else {
                    "यह फाइल सही नहीं है।"
                }

                chatTick++
            }

        } catch (e: Exception) {
            dataMsg = "कुछ गड़बड़ हुई, दोबारा कोशिश करो।"
        }
    }

    // MAIN SCREENS

    @Composable
    private fun Root() {
        when (screen) {
            1 -> ChatScreen()
            2 -> DataScreen()
            3 -> SettingsScreen()
            else -> HomeScreen()
        }
    }

    // HOME SCREEN

    @Composable
    private fun HomeScreen() {

        var menuOpen by remember {
            mutableStateOf(false)
        }

        val permLauncher =
            rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                if (hasMic()) {
                    NightVoiceService.start(this@MainActivity)
                    active = true
                }
            }

        fun beginListening() {

            if (active) return

            if (hasMic()) {

                NightVoiceService.start(this@MainActivity)
                active = true

            } else {

                val perms = mutableListOf(
                    Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.CALL_PHONE
                )

                if (Build.VERSION.SDK_INT >= 33) {
                    perms.add(
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                }

                permLauncher.launch(perms.toTypedArray())
            }
        }

        BackHandler {

            if (menuOpen) {

                menuOpen = false

            } else {

                if (active) {
                    NightVoiceService.stop(this@MainActivity)
                    active = false
                }

                finish()
            }
        }

        val infinite = rememberInfiniteTransition(
            label = "night"
        )

        val angle by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                tween(9000, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "angle"
        )

        val hue by infinite.animateFloat(
            initialValue = 170f,
            targetValue = 290f,
            animationSpec = infiniteRepeatable(
                tween(6000, easing = LinearEasing),
                RepeatMode.Reverse
            ),
            label = "hue"
        )

        val spin = if (active) angle else 0f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF05070F))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (menuOpen) {
                                menuOpen = false
                            } else {
                                beginListening()
                            }
                        },
                        onDoubleTap = {
                            menuOpen = !menuOpen
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {

            val main = if (active) {
                Color.hsv(hue, 0.85f, 1f)
            } else {
                Color(0xFF3A4A66)
            }

            val second = if (active) {
                Color.hsv((hue + 60f) % 360f, 0.8f, 1f)
            } else {
                Color(0xFF2A3550)
            }

            Canvas(Modifier.size(300.dp)) {

                val r = size.minDimension / 2f

                rotate(spin) {
                    drawCircle(
                        main,
                        radius = r * 0.95f,
                        style = Stroke(
                            6f,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(60f, 24f)
                            )
                        )
                    )
                }

                rotate(-spin * 1.6f) {
                    drawCircle(
                        second,
                        radius = r * 0.75f,
                        style = Stroke(
                            4f,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(140f, 70f)
                            )
                        )
                    )
                }

                rotate(spin * 2.2f) {
                    drawCircle(
                        main.copy(alpha = 0.8f),
                        radius = r * 0.55f,
                        style = Stroke(
                            3f,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(18f, 18f)
                            )
                        )
                    )
                }
                                    )
                }

                drawCircle(
                    main.copy(alpha = 0.22f),
                    radius = r * 0.30f
                )

                drawCircle(
                    main,
                    radius = r * 0.10f
                )
            }

            // DOUBLE TAP OPTIONS

            if (menuOpen) {

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 110.dp),
                    horizontalArrangement =
                        Arrangement.spacedBy(20.dp)
                ) {

                    IconBtn(0) {
                        if (NightVoiceService.isRunning) {
                            NightVoiceService.stop(this@MainActivity)
                            active = false
                        }
                        screen = 1
                        menuOpen = false
                    }

                    IconBtn(1) {
                        screen = 2
                        menuOpen = false
                    }

                    IconBtn(2) {
                        screen = 3
                        menuOpen = false
                    }

                    if (active) {
                        IconBtn(3) {
                            NightVoiceService.stop(this@MainActivity)
                            active = false
                            menuOpen = false
                        }
                    }
                }
            }
        }
    }

    // CHAT SCREEN

    @Composable
    private fun ChatScreen() {

        BackHandler {
            screen = 0
        }

        var draft by remember {
            mutableStateOf("")
        }
        var loading by remember {
            mutableStateOf(false)
        }

        val scope = rememberCoroutineScope()
        val coordinator = remember {
            NightChatCoordinator(applicationContext)
        }

        val tick = chatTick
        val log = remember(tick) {
            NightData.getLog(150)
        }
        val scroll = rememberScrollState()

        fun sendMessage() {
            val message = draft.trim()
            if (message.isBlank() || loading) return

            if (NightVoiceService.isRunning) {
                NightVoiceService.stop(this@MainActivity)
                active = false
            }

            NightData.addLog("u", message)
            draft = ""
            loading = true
            chatTick++

            scope.launch {
                try {
                    val result = coordinator.sendMessage(message)
                    NightData.addLog("n", result.message)
                } catch (_: Exception) {
                    NightData.addLog(
                        "n",
                        "माफ़ कीजिए, अभी जवाब तैयार नहीं हो पाया। फिर कोशिश करें।"
                    )
                } finally {
                    loading = false
                    chatTick++
                }
            }
        }

        LaunchedEffect(log.size, tick, loading) {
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

            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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

                if (loading) {
                    Text(
                        "NIGHT जवाब तैयार कर रहा है...",
                        color = Color(0xFF00E5FF)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("NIGHT से बात करें…") },
                singleLine = false,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Send
                )
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { sendMessage() },
                    modifier = Modifier.weight(1f),
                    enabled = draft.isNotBlank() && !loading
                ) {
                    Text(if (loading) "रुकें..." else "भेजें")
                }

                Button(
                    onClick = { screen = 0 },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("वापस")
                }
            }

            Spacer(Modifier.height(4.dp))
            Info(
                "Online उपलब्ध न होने पर Offline AI से जवाब मिलेगा। Chat खोलने पर Voice Mic रोक दिया जाता है।"
            )
        }
    }

    // DATA SCREEN

    @Composable
    private fun DataScreen() {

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

    // SETTINGS SCREEN

    @Composable
    private fun SettingsScreen() {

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

            Btn("Offline AI Model Import") {
                modelPicker.open()
            }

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
                    NightVoiceService.stop(this@MainActivity)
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
}
