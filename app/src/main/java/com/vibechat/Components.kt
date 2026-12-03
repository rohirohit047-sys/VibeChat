package com.vibechat

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.sin

val Night = Color(0xFF07031A)
val CardBg = Color(0xFF150C33)
val Violet = Color(0xFF8B2CF5)
val Magenta = Color(0xFFD44CFF)
val Lavender = Color(0xFFBBA6E8)

@Composable
fun VibeTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Magenta, onPrimary = Color.White, secondary = Violet, secondaryContainer = Violet,
        background = Night, onBackground = Color.White, surface = Night, onSurface = Color.White,
        surfaceVariant = CardBg, onSurfaceVariant = Lavender, surfaceContainer = CardBg,
        surfaceContainerHigh = CardBg, outline = Color(0xFF4B3A7A)
    ),
    content = content
)

/** Glowing animated orb with happy eyes, drawn in code. */
@Composable
fun Orb(state: OrbState, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "orb")
    val speed = when (state) { OrbState.IDLE -> 2400; OrbState.THINKING -> 900; OrbState.LISTENING -> 700; OrbState.SPEAKING -> 450 }
    val pulse by key(state) {
        t.animateFloat(0.94f, 1.04f, infiniteRepeatable(tween(speed), RepeatMode.Reverse), label = "pulse")
    }
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin")
    Canvas(modifier) {
        val r = size.minDimension * 0.32f * pulse
        drawCircle(Brush.radialGradient(listOf(Magenta.copy(alpha = 0.55f), Color.Transparent), center, r * 1.55f), r * 1.55f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFF05010F), Color(0xFF1B0750), Violet, Magenta), center, r), r)
        drawCircle(Color.White.copy(alpha = 0.8f), r, style = Stroke(2.dp.toPx()))
        listOf(-22f, 28f, 75f).forEachIndexed { i, angle ->
            rotate(angle + if (i == 2) spin else spin / 12f) {
                drawOval(
                    Brush.sweepGradient(listOf(Color.Transparent, Magenta, Color.White, Violet, Color.Transparent), center),
                    Offset(center.x - r * 1.4f, center.y - r * 0.38f), Size(r * 2.8f, r * 0.76f),
                    style = Stroke(1.5.dp.toPx())
                )
            }
        }
        val w = r * 0.26f
        listOf(-0.4f, 0.4f).forEach { x ->
            val left = center.x + r * x - w / 2
            if (state == OrbState.LISTENING)
                drawOval(Color.White, Offset(left + w * 0.2f, center.y - w * 0.6f), Size(w * 0.6f, w))
            else
                drawArc(Color.White, 200f, 140f, false, Offset(left, center.y - w / 3), Size(w, w), style = Stroke(r * 0.07f, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun Wave(active: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(900, easing = LinearEasing)), label = "phase")
    Canvas(modifier) {
        val n = 48
        for (i in 0 until n) {
            val envelope = sin(PI * i / (n - 1)).toFloat()
            val v = if (active) kotlin.math.abs(sin(i * 0.7f + phase)) else 0.12f
            val h = size.height * envelope * v + 3f
            val x = size.width * (i + 0.5f) / n
            drawLine(Magenta, Offset(x, center.y - h / 2), Offset(x, center.y + h / 2), 3.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** Night sky with moon, mountains and water behind the home orb. */
@Composable
fun Landscape(modifier: Modifier = Modifier) = Canvas(modifier) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Night, Color(0xFF2A0D66), Color(0xFF6A22B8), Color(0xFF1A0842), Night)))
    for (i in 0 until 60) drawCircle(Color.White.copy(alpha = 0.5f), 1.5f, Offset((i * 137 % 997) / 997f * w, (i * 71 % 389) / 389f * h * 0.45f))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFD9B8FF), Color(0xFF7B4BD6)), Offset(w * 0.82f, h * 0.14f), w * 0.08f), w * 0.07f, Offset(w * 0.82f, h * 0.14f))
    val ridge = Path().apply {
        moveTo(0f, h * 0.62f); lineTo(w * 0.2f, h * 0.52f); lineTo(w * 0.38f, h * 0.68f)
        lineTo(w * 0.62f, h * 0.66f); lineTo(w * 0.8f, h * 0.5f); lineTo(w, h * 0.62f)
        lineTo(w, h * 0.74f); lineTo(0f, h * 0.74f); close()
    }
    drawPath(ridge, Color(0xFF12052E))
    for (i in 0 until 10) {
        val y = h * (0.76f + i * 0.022f)
        val half = w * (0.28f - i * 0.022f)
        drawLine(Magenta.copy(alpha = 0.45f - i * 0.04f), Offset(w / 2 - half, y), Offset(w / 2 + half, y), 3f)
    }
}

@Composable
fun VCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF1B0F40), Color(0xFF110928))))
            .border(1.dp, Violet.copy(alpha = 0.35f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        content = content
    )
}

@Composable
fun IconBubble(icon: ImageVector) = Box(
    Modifier.size(42.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Violet, Color(0xFF3A137A)))),
    contentAlignment = Alignment.Center
) { Icon(icon, null, tint = Color.White) }

@Composable
fun Item(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit, trailing: @Composable () -> Unit = {
    Icon(Icons.Default.ChevronRight, null, tint = Lavender)
}) = VCard(Modifier.fillMaxWidth(), onClick) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconBubble(icon)
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Lavender, fontSize = 12.sp, maxLines = 2)
        }
        trailing()
    }
}

@Composable
fun Header(title: String, subtitle: String) = Column(Modifier.padding(vertical = 8.dp)) {
    Text(title, color = Magenta, fontSize = 28.sp, fontWeight = FontWeight.Bold)
    Text(subtitle, color = Lavender, fontSize = 13.sp)
}

@Composable
fun Confirm(title: String, text: String, onNo: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onNo,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton(onClick = { onYes(); onNo() }) { Text("Confirm") } },
    dismissButton = { TextButton(onClick = onNo) { Text("Cancel") } }
)

/** Returns a function that runs [action] after the microphone permission is granted. */
@Composable
fun withMic(onDenied: () -> Unit, action: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val current by rememberUpdatedState(action)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) current() else onDenied()
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) current()
        else launcher.launch(Manifest.permission.RECORD_AUDIO)
    }
}

fun clock(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)

@Composable
fun TimeButton(label: String, minutes: Int, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        TimePickerDialog(context, { _, h, m -> onPick(h * 60 + m) }, minutes / 60, minutes % 60, false).show()
    }) { Text("$label ${clock(minutes)}") }
}
