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
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

class MainActivity : ComponentActivity() {

    private var active by mutableStateOf(false)
    private var screen by mutableStateOf(0) // 0 home, 1 baatcheet, 2 data, 3 setting
    private var chatTick by mutableStateOf(0)
    private var dataMsg by mutableStateOf("")
    private var settingsMsg by mutableStateOf("")

    private val reqExport = 901
    private val reqImport = 902

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NightData.init(this)
        NightBus.onLine = { chatTick++ }
        setContent { Root() }
    }

    override fun onResume() {
        super.onResume()
        active = NightVoiceService.isRunning
    }

    override fun onDestroy() {
        NightBus.onLine = null
        super.onDestroy()
    }

    private fun hasMic(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    // ---------------- data download / upload ----------------

    private fun startExport() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "application/json"
        i.putExtra(Intent.EXTRA_TITLE, "NIGHT-AI-data.json")
        startActivityForResult(i, reqExport)
    }

    private fun startImport() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        startActivityForResult(i, reqImport)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        try {
            if (requestCode == reqExport) {
                contentResolver.openOutputStream(uri)?.use { it.write(NightData.exportJson().toByteArray()) }
                dataMsg = "डेटा फाइल में सेव हो गया।"
            } else if (requestCode == reqImport) {
                val text = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                dataMsg = if (NightData.importJson(text)) "डेटा लोड हो गया।" else "यह फाइल सही नहीं है।"
                chatTick++
            }
        } catch (e: Exception) {
            dataMsg = "कुछ गड़बड़ हुई, दोबारा कोशिश करो।"
        }
    }

    // ---------------- screens ----------------

    @Composable
    private fun Root() {
        when (screen) {
            1 -> ChatScreen()
            2 -> DataScreen()
            3 -> SettingsScreen()
            else -> HomeScreen()
        }
    }

    @Composable
    private fun HomeScreen() {
        var menuOpen by remember { mutableStateOf(false) }

        val permLauncher = rememberLauncherForActivityResult(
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
                if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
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

        val infinite = rememberInfiniteTransition(label = "night")
        val angle by infinite.animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
            label = "angle"
        )
        val hue by infinite.animateFloat(
            initialValue = 170f, targetValue = 290f,
            animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Reverse),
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
                            if (menuOpen) menuOpen = false else beginListening()
                        },
                        onDoubleTap = { menuOpen = !menuOpen }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val main = if (active) Color.hsv(hue, 0.85f, 1f) else Color(0xFF3A4A66)
            val second = if (active) Color.hsv((hue + 60f) % 360f, 0.8f, 1f) else Color(0xFF2A3550)

            Canvas(Modifier.size(300.dp)) {
                val r = size.minDimension / 2f
                rotate(spin) {
                    drawCircle(
                        main, radius = r * 0.95f,
                        style = Stroke(6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(60f, 24f)))
                    )
                }
                rotate(-spin * 1.6f) {
                    drawCircle(
                        second, radius = r * 0.75f,
                        style = Stroke(4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(140f, 70f)))
                    )
                }
                rotate(spin * 2.2f) {
                    drawCircle(
                        main.copy(alpha = 0.8f), radius = r * 0.55f,
                        style = Stroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 18f)))
                    )
                }
                drawCircle(main.copy(alpha = 0.22f), radius = r * 0.30f)
                drawCircle(main, radius = r * 0.10f)
            }

            if (menuOpen) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    IconBtn(0) { screen = 1; menuOpen = false }
                    IconBtn(1) { screen = 2; menuOpen = false }
                    IconBtn(2) { screen = 3; menuOpen = false }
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

    @Composable
    private fun ChatScreen() {
        BackHandler { screen = 0 }
        val tick = chatTick
        val log = remember(tick) { NightData.getLog(150) }
        val scroll = rememberScrollState()
        LaunchedEffect(log.size) { scroll.scrollTo(Int.MAX_VALUE) }
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF05070F))
                .statusBarsPadding()
                .padding(20.dp)
        ) {
            Title("बातचीत")
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                log.forEach { (who, text) ->
                    when (who) {
                        "u" -> BasicText("तुम: $text", style = TextStyle(color = Color(0xFFB7C4E0), fontSize = 15.sp))
                        "n" -> BasicText("नाइट: $text", style = TextStyle(color = Color(0xFF00E5FF), fontSize = 15.sp))
                        else -> BasicText("• $text", style = TextStyle(color = Color(0xFF6B7690), fontSize = 12.sp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Btn("वापस") { screen = 0 }
        }
    }

    @Composable
    private fun DataScreen() {
        BackHandler { screen = 0 }
        val tick = chatTick
        val pairs = remember(tick, dataMsg) { NightData.pairCount() }
        val lines = remember(tick, dataMsg) { NightData.logCount() }
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF05070F))
                .statusBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Title("डेटा सेव / लोड")
            Info("सीखे हुए जवाब: $pairs   |   बातचीत की लाइनें: $lines")
            Btn("डेटा डाउनलोड करो (फाइल में सेव)") { startExport() }
            Btn("डेटा अपलोड करो (फाइल से लोड)") { startImport() }
            if (dataMsg.isNotEmpty()) Info(dataMsg)
            Info("डाउनलोड की गई फाइल को किसी भी फोन या ऐप वर्जन में अपलोड करोगे तो नाइट सब कुछ याद कर लेगा।")
            Btn("वापस") { screen = 0 }
        }
    }

    @Composable
    private fun SettingsScreen() {
        BackHandler { screen = 0 }
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF05070F))
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Title("सेटिंग")
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(color = Color.Transparent, contentColor = Color.White) {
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
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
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
            if (settingsMsg.isNotEmpty()) Info(settingsMsg)
            Btn("वापस") { screen = 0 }
        }
    }

    // ---------------- chhote hisse ----------------

    @Composable
    private fun Title(text: String) {
        BasicText(text, style = TextStyle(color = Color.White, fontSize = 22.sp))
    }

    @Composable
    private fun Info(text: String) {
        BasicText(text, style = TextStyle(color = Color(0xFFB7C4E0), fontSize = 14.sp))
    }

    @Composable
    private fun Btn(label: String, onClick: () -> Unit) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B1A33))
                .clickable { onClick() }
                .padding(16.dp)
        ) {
            BasicText(label, style = TextStyle(color = Color(0xFF00E5FF), fontSize = 17.sp))
        }
    }

    @Composable
    private fun IconBtn(kind: Int, onClick: () -> Unit) {
        Box(
            Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(Color(0x2200E5FF))
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(26.dp)) { drawNightIcon(kind) }
        }
    }

    private fun DrawScope.drawNightIcon(kind: Int) {
        val c = Color(0xFF00E5FF)
        val w = size.minDimension
        val sw = w * 0.09f
        when (kind) {
            0 -> { // बातचीत
                drawRoundRect(
                    c,
                    topLeft = Offset(w * 0.08f, w * 0.12f),
                    size = Size(w * 0.84f, w * 0.6f),
                    cornerRadius = CornerRadius(w * 0.14f),
                    style = Stroke(sw)
                )
                drawLine(c, Offset(w * 0.3f, w * 0.72f), Offset(w * 0.22f, w * 0.92f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.22f, w * 0.92f), Offset(w * 0.5f, w * 0.72f), sw, StrokeCap.Round)
            }
            1 -> { // डेटा
                drawLine(c, Offset(w * 0.5f, w * 0.08f), Offset(w * 0.5f, w * 0.62f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.28f, w * 0.42f), Offset(w * 0.5f, w * 0.64f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.72f, w * 0.42f), Offset(w * 0.5f, w * 0.64f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.12f, w * 0.9f), Offset(w * 0.88f, w * 0.9f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.12f, w * 0.72f), Offset(w * 0.12f, w * 0.9f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.88f, w * 0.72f), Offset(w * 0.88f, w * 0.9f), sw, StrokeCap.Round)
            }
            2 -> { // सेटिंग
                drawCircle(c, radius = w * 0.26f, style = Stroke(sw))
                drawCircle(c, radius = w * 0.09f)
                for (i in 0 until 8) {
                    rotate(i * 45f) {
                        drawLine(c, Offset(w * 0.5f, w * 0.04f), Offset(w * 0.5f, w * 0.17f), sw, StrokeCap.Round)
                    }
                }
            }
            else -> { // बंद करो
                drawRoundRect(
                    Color(0xFFFF4D6D),
                    topLeft = Offset(w * 0.2f, w * 0.2f),
                    size = Size(w * 0.6f, w * 0.6f),
                    cornerRadius = CornerRadius(w * 0.1f)
                )
            }
        }
    }
}
