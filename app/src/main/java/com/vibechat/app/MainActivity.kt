package com.vibechat.app

import android.app.Activity
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF09060F)
private val Panel = Color(0xFF191222)
private val Panel2 = Color(0xFF24172F)
private val Purple = Color(0xFFB45CFF)
private val Lavender = Color(0xFFD7A5FF)
private val Muted = Color(0xFFB7A9C5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VibeChatApp() }
    }
}

@Composable
fun VibeChatApp() {
    var page by remember { mutableStateOf("Home") }
    var message by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf<String>()) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Bg,
            surface = Panel,
            primary = Purple
        )
    ) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                if (page != "Chat") {
                    NavigationBar(containerColor = Color(0xFF100B18)) {
                        val tabs = listOf(
                            Triple("Home", "⌂", "Home"),
                            Triple("Routine", "▦", "Routine"),
                            Triple("Phone Care", "◈", "Phone Care"),
                            Triple("More", "•••", "More")
                        )
                        tabs.forEach { (name, symbol, label) ->
                            NavigationBarItem(
                                selected = page == name,
                                onClick = { page = name },
                                icon = { Text(symbol, fontSize = 20.sp) },
                                label = { Text(label, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Lavender,
                                    selectedTextColor = Lavender,
                                    indicatorColor = Panel2,
                                    unselectedIconColor = Muted,
                                    unselectedTextColor = Muted
                                )
                            )
                        }
                    }
                }
            }
        ) { padding ->
            when (page) {
                "Home" -> HomeScreen(
                    padding = padding,
                    onChat = { page = "Chat" },
                    onRoutine = { page = "Routine" },
                    onPhoneCare = { page = "Phone Care" }
                )
                "Chat" -> ChatScreen(
                    padding = padding,
                    message = message,
                    onMessageChange = { message = it },
                    messages = messages,
                    onSend = {
                        if (message.isNotBlank()) {
                            messages = messages + message.trim()
                            message = ""
                        }
                    },
                    onBack = { page = "Home" }
                )
                "Routine" -> RoutineScreen(padding)
                "Phone Care" -> PhoneCareScreen(padding)
                else -> MoreScreen(padding)
            }
        }
    }
}

@Composable
fun AppHeader() {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("✦", color = Purple, fontSize = 25.sp)
                Spacer(Modifier.width(8.dp))
                Text("VibeChat", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
            Text("YOUR AI COMPANION", color = Muted, fontSize = 9.sp, letterSpacing = 2.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("🛡 Privacy", color = Color(0xFF72E6A0), fontSize = 11.sp)
            Text("Protected", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
fun ScreenColumn(padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp),
        content = content
    )
}

@Composable
fun HomeScreen(
    padding: PaddingValues,
    onChat: () -> Unit,
    onRoutine: () -> Unit,
    onPhoneCare: () -> Unit
) {
    ScreenColumn(padding) {
        AppHeader()
        Spacer(Modifier.height(18.dp))

        Box(
            Modifier.fillMaxWidth().height(205.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(168.dp)
                    .shadow(28.dp, CircleShape, ambientColor = Purple, spotColor = Purple)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFFEFBCFF), Color(0xFF8A32D8), Color(0xFF24103F), Bg)
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("◉", color = Color.White, fontSize = 66.sp)
            }
            Text(")))", color = Lavender, fontSize = 30.sp,
                modifier = Modifier.align(Alignment.CenterStart))
            Text("(((", color = Lavender, fontSize = 30.sp,
                modifier = Modifier.align(Alignment.CenterEnd))
        }

        Text("Hey, I'm Vibe ✨", color = Color.White, fontSize = 25.sp,
            fontWeight = FontWeight.Bold)
        Text("How are you today?", color = Muted, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoCard("🍽", "Next Meal", "Lunch", "At your scheduled time", Modifier.weight(1f), onRoutine)
            InfoCard("💧", "Hydration", "Set your goal", "Manage reminders", Modifier.weight(1f), onRoutine)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoCard("🎓", "Study Goal", "Study Buddy", "Open learning assistant", Modifier.weight(1f), onChat)
            InfoCard("🔋", "Phone Battery", "Battery status", "View phone care", Modifier.weight(1f), onPhoneCare)
        }

        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth()
                .background(Panel2, RoundedCornerShape(28.dp))
                .clickable { onChat() }
                .padding(horizontal = 18.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("✦  Talk to Vibe...", color = Muted, modifier = Modifier.weight(1f))
            Text("🎙", fontSize = 24.sp)
        }
        Spacer(Modifier.height(14.dp))
        Text("Your personal space. Always in your control.",
            color = Muted, fontSize = 11.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun InfoCard(
    icon: String, title: String, value: String, subtitle: String,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    Column(
        modifier.background(Panel, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(14.dp)
    ) {
        Text(icon, fontSize = 23.sp)
        Spacer(Modifier.height(7.dp))
        Text(title, color = Muted, fontSize = 11.sp)
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = Muted, fontSize = 9.sp)
    }
}

@Composable
fun ChatScreen(
    padding: PaddingValues,
    message: String,
    onMessageChange: (String) -> Unit,
    messages: List<String>,
    onSend: () -> Unit,
    onBack: () -> Unit
) {
    ScreenColumn(padding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Lavender, fontSize = 34.sp,
                modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.width(12.dp))
            Column {
                Text("VibeChat", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("AI conversation", color = Muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        ChatBubble("Hey! I'm Vibe. Your AI chat interface is ready. AI service connection will be added in the next stage.", false)
        messages.forEach { ChatBubble(it, true) }
        Spacer(Modifier.weight(1f))
        OutlinedTextField(
            value = message,
            onValueChange = onMessageChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Type a message...") },
            shape = RoundedCornerShape(22.dp),
            trailingIcon = {
                Text("➤", color = Lavender, fontSize = 22.sp,
                    modifier = Modifier.clickable { onSend() }.padding(12.dp))
            }
        )
        Text("Text sending is local for now; AI connection comes next.",
            color = Muted, fontSize = 10.sp, modifier = Modifier.padding(8.dp))
    }
}

@Composable
fun ChatBubble(text: String, isUser: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement =
        if (isUser) Arrangement.End else Arrangement.Start) {
        Text(
            text,
            color = Color.White,
            modifier = Modifier.padding(vertical = 5.dp)
                .background(if (isUser) Color(0xFF63349A) else Panel2, RoundedCornerShape(16.dp))
                .padding(14.dp)
        )
    }
}

@Composable
fun RoutineScreen(padding: PaddingValues) {
    var breakfast by remember { mutableStateOf(true) }
    var lunch by remember { mutableStateOf(true) }
    var dinner by remember { mutableStateOf(true) }
    var hydration by remember { mutableStateOf(true) }
    var interval by remember { mutableFloatStateOf(2f) }

    ScreenColumn(padding) {
        AppHeader()
        Spacer(Modifier.height(22.dp))
        Text("Daily Routine", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Manage your reminders", color = Muted)
        Spacer(Modifier.height(18.dp))
        Text("MEAL SCHEDULE", color = Lavender, fontSize = 12.sp, letterSpacing = 1.5.sp)
        RoutineToggle("☀️", "Breakfast", "08:00 AM", breakfast) { breakfast = it }
        RoutineToggle("🍛", "Lunch", "01:00 PM", lunch) { lunch = it }
        RoutineToggle("🌙", "Dinner", "08:00 PM", dinner) { dinner = it }
        Spacer(Modifier.height(18.dp))
        Text("HYDRATION REMINDER", color = Lavender, fontSize = 12.sp, letterSpacing = 1.5.sp)
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("💧 Hydration reminders", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = hydration, onCheckedChange = { hydration = it })
                }
                Text("Remind me every ${interval.toInt()} hours", color = Muted)
                Slider(value = interval, onValueChange = { interval = it }, valueRange = 1f..4f, steps = 2)
                Text("Reminder interval can be adjusted here. Notification scheduling will be implemented next.",
                    color = Muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("EVENTS", color = Lavender, fontSize = 12.sp, letterSpacing = 1.5.sp)
        Text("Event scheduling will be added in the reminders stage.",
            color = Muted, modifier = Modifier.padding(vertical = 12.dp))
    }
}

@Composable
fun RoutineToggle(icon: String, name: String, time: String, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp)
            .background(Panel, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 22.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = Color.White, fontWeight = FontWeight.Medium)
            Text(time, color = Muted, fontSize = 11.sp)
        }
        Switch(checked = enabled, onCheckedChange = onChange)
    }
}

@Composable
fun PhoneCareScreen(padding: PaddingValues) {
    val context = LocalContext.current
    val batteryManager = context.getSystemService(Activity.BATTERY_SERVICE) as BatteryManager
    val level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    var eyeComfort by remember { mutableStateOf(false) }
    var intensity by remember { mutableFloatStateOf(35f) }

    ScreenColumn(padding) {
        AppHeader()
        Spacer(Modifier.height(22.dp))
        Text("Phone Care", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Your device information", color = Muted)
        Spacer(Modifier.height(18.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("🔋  BATTERY LEVEL", color = Lavender, fontSize = 12.sp)
                Text(if (level in 0..100) "$level%" else "Unavailable",
                    color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                Text("Reported by Android BatteryManager", color = Muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🌙  Eye Comfort", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = eyeComfort, onCheckedChange = { eyeComfort = it })
                }
                Text("Intensity: ${intensity.toInt()}%", color = Muted)
                Slider(value = intensity, onValueChange = { intensity = it })
                Text(
                    if (eyeComfort) "Preference selected. Display filter integration is a later stage."
                    else "Enable to select your preferred eye-comfort setting.",
                    color = Muted, fontSize = 11.sp
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("More device tools will appear here as Android permissions and APIs are integrated.",
            color = Muted)
    }
}

@Composable
fun MoreScreen(padding: PaddingValues) {
    ScreenColumn(padding) {
        AppHeader()
        Spacer(Modifier.height(24.dp))
        Text("More", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Personalize your VibeChat experience", color = Muted)
        Spacer(Modifier.height(18.dp))
        listOf(
            "🧠" to "Memory & Personalization",
            "🎙" to "Voice Assistant",
            "🔐" to "Permissions & Privacy",
            "⚙️" to "Settings",
            "ℹ️" to "About VibeChat"
        ).forEach { (icon, title) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp)
                    .background(Panel, RoundedCornerShape(16.dp))
                    .clickable { }
                    .padding(17.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(icon, fontSize = 22.sp)
                Spacer(Modifier.width(14.dp))
                Text(title, color = Color.White, modifier = Modifier.weight(1f))
                Text("›", color = Lavender, fontSize = 24.sp)
            }
        }
        Text("Permission-based controls will be added with clear explanations and user approval.",
            color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 14.dp))
    }
}
