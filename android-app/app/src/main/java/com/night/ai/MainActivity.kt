package com.night.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private var statusText by mutableStateOf("")
    private var heardText by mutableStateOf("")
    private var started by mutableStateOf(false)

    private lateinit var voiceManager: VoiceManager

    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                voiceManager.startListening()
            } else {
                statusText = "माइक की अनुमति दो"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        voiceManager = VoiceManager(
            context = this,
            onResult = { text -> heardText = text },
            onStatus = { msg -> statusText = msg }
        )

        setContent {
            NightHome(
                started = started,
                status = statusText,
                heard = heardText,
                onSingleTap = { startVoice() },
                onSettings = {
                    Toast.makeText(this, "Settings", Toast.LENGTH_SHORT).show()
                },
                onChat = {
                    Toast.makeText(this, "Chat", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    private fun startVoice() {
        started = true
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            voiceManager.startListening()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    override fun onStop() {
        super.onStop()
        voiceManager.stopListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        voiceManager.stopListening()
    }
}

@Composable
fun NightHome(
    started: Boolean,
    status: String,
    heard: String,
    onSingleTap: () -> Unit,
    onSettings: () -> Unit,
    onChat: () -> Unit
) {
    var showOptions by remember { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "night")

    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val colorShift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(5000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "colorShift"
    )

    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val cyan = Color(0xFF29D3FF)
    val violet = Color(0xFF5B3BF0)
    val ringColor = lerp(cyan, violet, colorShift)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF03050D)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(320.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onSingleTap() },
                        onDoubleTap = { showOptions = !showOptions }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(320.dp)
                    .rotate(if (started) rotation else 0f)
            ) {
                val c = Offset(size.width / 2, size.height / 2)

                drawCircle(
                    color = ringColor,
                    radius = size.minDimension / 2 - 6.dp.toPx(),
                    center = c,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(60f, 30f))
                    )
                )
                drawCircle(
                    color = lerp(violet, cyan, colorShift),
                    radius = size.minDimension / 2 - 45.dp.toPx(),
                    center = c,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(120f, 70f))
                    )
                )
                drawCircle(
                    color = ringColor,
                    radius = size.minDimension / 2 - 85.dp.toPx(),
                    center = c,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 14f))
                    )
                )
            }

            Canvas(modifier = Modifier.size(320.dp)) {
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(
                    color = ringColor.copy(alpha = 0.22f),
                    radius = 62.dp.toPx() * pulse,
                    center = c
                )
                drawCircle(
                    color = ringColor,
                    radius = 21.dp.toPx(),
                    center = c
                )
            }
        }

        if (started && (status.isNotEmpty() || heard.isNotEmpty())) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 90.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (heard.isNotEmpty()) {
                    Text(
                        text = heard,
                        color = Color.White,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    )
                }
                if (status.isNotEmpty()) {
                    Text(
                        text = status,
                        color = Color(0xFF8FA3B8),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }

        if (showOptions) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(onClick = onSettings) { Text("Settings") }
                Button(onClick = onChat) { Text("Chat") }
            }
        }
    }
}
