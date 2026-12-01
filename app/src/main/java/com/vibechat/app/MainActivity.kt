package com.vibechat.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Background = Color(0xFF0B0814)
private val Purple = Color(0xFF9B6DFF)
private val Muted = Color(0xFFAAA2BB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VibeChatApp()
        }
    }
}

@Composable
fun VibeChatApp() {
    var message by remember { mutableStateOf("") }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Background,
            surface = Color(0xFF191326),
            primary = Purple
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("VibeChat", color = Color.White,
                        fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("YOUR AI COMPANION", color = Muted, fontSize = 10.sp)
                }
                Text("☰", color = Color.White, fontSize = 26.sp)
            }

            Spacer(Modifier.height(48.dp))

            Box(
                modifier = Modifier.fillMaxWidth().height(210.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(175.dp).background(
                        Brush.radialGradient(
                            listOf(
                                Color(0xFFBDA0FF),
                                Color(0xFF783BDA),
                                Color(0xFF24133F)
                            )
                        ),
                        CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✦", color = Color.White, fontSize = 64.sp)
                }
            }

            Text("Hey, I'm Vibe.", color = Color.White,
                fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Your day, your goals, your companion.",
                color = Muted, fontSize = 14.sp)

            Spacer(Modifier.height(25.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureCard("📚", "Study Buddy", Modifier.weight(1f))
                FeatureCard("💧", "Hydration", Modifier.weight(1f))
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureCard("🔋", "Battery", Modifier.weight(1f))
                FeatureCard("🌙", "Eye Comfort", Modifier.weight(1f))
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(Color(0xFF211A30), RoundedCornerShape(28.dp))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = message,
                    onValueChange = { message = it },
                    placeholder = { Text("Talk to Vibe...", color = Muted) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    )
                )
                Text("🎙️", fontSize = 25.sp)
            }

            Spacer(Modifier.height(12.dp))
            Text("Your personal space. Always in your control.",
                color = Muted, fontSize = 11.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
fun FeatureCard(icon: String, title: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.background(
            Color(0xFF191326), RoundedCornerShape(18.dp)
        ).padding(15.dp)
    ) {
        Text(icon, fontSize = 25.sp)
        Spacer(Modifier.height(9.dp))
        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}
