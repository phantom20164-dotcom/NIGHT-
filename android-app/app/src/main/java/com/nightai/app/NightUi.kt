package com.nightai.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun Title(text: String) {
    BasicText(
        text,
        style = TextStyle(
            color = Color(0xFF00E5FF),
            fontSize = 24.sp
        )
    )
}

@Composable
internal fun Info(text: String) {
    BasicText(
        text,
        style = TextStyle(
            color = Color(0xFFB7C4E0),
            fontSize = 15.sp
        )
    )
}

@Composable
internal fun Btn(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label)
    }
}

// 0 = chat, 1 = data, 2 = settings, 3 = stop
@Composable
internal fun IconBtn(kind: Int, onClick: () -> Unit) {

    val icon = Color(0xFF00E5FF)

    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(Color(0xFF111A2E))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {

        Canvas(Modifier.size(28.dp)) {

            val w = size.width
            val h = size.height

            when (kind) {

                0 -> {
                    drawRoundRect(
                        icon,
                        topLeft = Offset(0f, h * 0.1f),
                        size = Size(w, h * 0.65f),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(3f)
                    )
                }

                1 -> {
                    for (i in 0..2) {
                        drawLine(
                            icon,
                            Offset(0f, h * (0.2f + 0.3f * i)),
                            Offset(w, h * (0.2f + 0.3f * i)),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                2 -> {
                    drawCircle(
                        icon,
                        radius = w * 0.45f,
                        style = Stroke(3f)
                    )
                    drawCircle(
                        icon,
                        radius = w * 0.15f
                    )
                }

                else -> {
                    drawRoundRect(
                        icon,
                        topLeft = Offset(w * 0.15f, h * 0.15f),
                        size = Size(w * 0.7f, h * 0.7f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }
    }
}
