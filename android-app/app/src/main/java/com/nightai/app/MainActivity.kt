package com.nightai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {

    private var active by mutableStateOf(false)
    private val lines = mutableStateListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NightBus.onLine = { line ->
            lines.add(line)
            while (lines.size > 40) lines.removeAt(0)
        }
        setContent { NightScreen() }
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

    @Composable
    private fun NightScreen() {
        var menuOpen by remember { mutableStateOf(false) }

        val permLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            if (hasMic()) {
                NightVoiceService.start(this@MainActivity)
                active = true
            }
        }

        fun toggle() {
            if (active) {
                NightVoiceService.stop(this@MainActivity)
                active = false
            } else if (hasMic()) {
                NightVoiceService.start(this@MainActivity)
                active = true
            } else {
                val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
                permLauncher.launch(perms.toTypedArray())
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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF05070F))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { if (!menuOpen) toggle() },
                        onDoubleTap = { menuOpen = !menuOpen }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val main = if (active) Color.hsv(hue, 0.85f, 1f) else Color(0xFF3A4A66)
            val second = if (active) Color.hsv((hue + 60f) % 360f, 0.8f, 1f) else Color(0xFF2A3550)

            Canvas(Modifier.size(300.dp)) {
                val r = size.minDimension / 2f
                rotate(angle) {
                    drawCircle(
                        main, radius = r * 0.95f,
                        style = Stroke(6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(60f, 24f)))
                    )
                }
                rotate(-angle * 1.6f) {
                    drawCircle(
                        second, radius = r * 0.75f,
                        style = Stroke(4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(140f, 70f)))
                    )
                }
                rotate(angle * 2.2f) {
                    drawCircle(
                        main.copy(alpha = 0.8f), radius = r * 0.55f,
                        style = Stroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 18f)))
                    )
                }
                drawCircle(main.copy(alpha = 0.22f), radius = r * 0.30f)
                drawCircle(main, radius = r * 0.10f)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                lines.takeLast(4).forEach {
                    BasicText(it, style = TextStyle(color = Color(0xFFB7C4E0), fontSize = 14.sp))
                }
            }

            if (menuOpen) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color(0xEE0B1020))
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    MenuItem(if (active) "सुनना बंद करो" else "सुनना शुरू करो") {
                        toggle(); menuOpen = false
                    }
                    MenuItem("बातचीत साफ़ करो") {
                        lines.clear(); menuOpen = false
                    }
                    MenuItem("मेनू बंद करो") { menuOpen = false }
                }
            }
        }
    }

    @Composable
    private fun MenuItem(label: String, onClick: () -> Unit) {
        BasicText(
            label,
            modifier = Modifier.clickable { onClick() },
            style = TextStyle(color = Color(0xFF00E5FF), fontSize = 18.sp)
        )
    }
}
