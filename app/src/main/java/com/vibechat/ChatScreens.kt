package com.vibechat

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.time.LocalTime
import java.util.Date

@Composable
fun HomeScreen(vm: VibeViewModel, go: (String) -> Unit) {
    val hour = LocalTime.now().hour
    val greeting = if (hour in 5..11) "Good morning" else if (hour in 12..16) "Good afternoon" else "Good evening"
    val name = vm.prefs.str("name")
    val water by vm.water.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val pending = reminders.count { it.enabled && !it.isDone() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(540.dp)) {
            Landscape(Modifier.fillMaxSize())
            Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Orb(OrbState.IDLE, Modifier.size(48.dp))
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text("VibeChat", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Your AI Companion", color = Lavender, fontSize = 11.sp)
                    }
                    IconButton(onClick = { go("settings") }) { Icon(Icons.Default.Settings, "Settings", tint = Magenta) }
                }
                Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Text(if (name.isBlank()) "$greeting ✨" else "$greeting,\n$name ✨", fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                    val status = if (vm.prefs.str("url").isBlank()) "Connect my AI server in Settings to start chatting."
                        else "I'm Vibe, your AI companion.\nWhat's on your mind today?"
                    Text(status, Modifier.padding(top = 6.dp), fontSize = 14.sp)
                }
                Orb(vm.orb, Modifier.fillMaxWidth().weight(1f).clickable { go("voice") })
                Button(
                    onClick = { go("voice") },
                    modifier = Modifier.fillMaxWidth(0.75f).height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Violet)
                ) {
                    Icon(Icons.Default.GraphicEq, null)
                    Text("  Talk to Vibe  ›", fontSize = 16.sp)
                }
            }
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Item(Icons.Default.ChatBubble, "AI Chat", "Chat with Vibe", { vm.openPersona("Vibe") { go("chat") } })
            Item(Icons.Default.School, "Study Buddy", "Learn anything, step by step", { go("study") })
            Item(Icons.Default.WaterDrop, "Hydration", "$water ml today", { go("water") })
            Item(Icons.Default.EventNote, "Daily Routine", "$pending pending", { go("routine") })
            Item(Icons.Default.BatteryChargingFull, "Battery & Eye Comfort", "Keep your device healthy", { go("care") })
        }
    }
}

@Composable
fun ChatListScreen(vm: VibeViewModel, go: (String) -> Unit) {
    val chats by vm.conversations.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var clear by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf<Conversation?>(null) }
    var menu by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Header("Chat", "Conversations that understand you") }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.Add, "New conversation", tint = Magenta) }
                    DropdownMenu(menu, { menu = false }) {
                        personas.keys.forEach { p ->
                            DropdownMenuItem(text = { Text(p) }, onClick = { menu = false; vm.openPersona(p, fresh = true) { go("chat") } })
                        }
                    }
                }
                IconButton(onClick = { clear = true }, enabled = chats.isNotEmpty()) { Icon(Icons.Default.DeleteSweep, "Clear history") }
            }
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Search conversations...") },
                leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(16.dp)
            )
        }
        val shown = chats.filter { it.title.contains(query, true) || it.preview.contains(query, true) }
        if (chats.isEmpty()) item { Text("No conversations yet. Tap + to start one.", color = Lavender) }
        else if (shown.isEmpty()) item { Text("Nothing matches your search.", color = Lavender) }
        items(shown, key = { it.id }) { c ->
            Item(Icons.Default.AutoAwesome, c.title, c.preview.ifBlank { "No messages yet" }, { vm.open(c); go("chat") }) {
                IconButton(onClick = { remove = c }) { Icon(Icons.Default.DeleteOutline, "Delete", tint = Lavender) }
            }
        }
    }
    if (clear) Confirm("Clear all history?", "Every conversation will be permanently deleted.", { clear = false }) { vm.clearHistory() }
    remove?.let { c -> Confirm("Delete conversation?", c.title, { remove = null }) { vm.deleteChat(c.id) } }
}

@Composable
fun ChatScreen(vm: VibeViewModel, back: () -> Unit) {
    val flow = remember(vm.chatId) { vm.messages(vm.chatId) }
    val messages by flow.collectAsStateWithLifecycle(emptyList())
    var text by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val mic = withMic({ vm.error = "Microphone permission is needed for voice input." }) { vm.dictate { text = it } }
    val busy = vm.orb != OrbState.IDLE

    LaunchedEffect(messages.size, vm.orb) {
        if (messages.isNotEmpty()) list.animateScrollToItem(messages.size - 1)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Orb(vm.orb, Modifier.size(46.dp))
            Column(Modifier.padding(start = 8.dp)) {
                Text(vm.chatTitle, fontWeight = FontWeight.Bold)
                Text(if (busy) vm.orb.name.lowercase().replaceFirstChar { it.uppercase() } + "..." else "AI companion", color = Lavender, fontSize = 11.sp)
            }
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), state = list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(messages, key = { it.id }) { m ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
                    Column(
                        Modifier.fillMaxWidth(0.82f).clip(RoundedCornerShape(18.dp))
                            .background(if (m.fromUser) Violet else CardBg).padding(12.dp)
                    ) {
                        Text(m.text)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(m.time)), color = Color.White.copy(0.6f), fontSize = 10.sp)
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(m.text))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                            }, Modifier.size(30.dp)) { Icon(Icons.Default.ContentCopy, "Copy", Modifier.size(15.dp)) }
                            if (!m.fromUser) IconButton(onClick = { vm.say(m.text) }, Modifier.size(30.dp)) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, "Read aloud", Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
        if (vm.orb == OrbState.THINKING) LinearProgressIndicator(Modifier.fillMaxWidth())
        vm.error?.let {
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, Modifier.weight(1f), color = Color(0xFFFF8A9A), fontSize = 12.sp)
                if (messages.lastOrNull()?.fromUser == true) TextButton(onClick = { vm.retry() }) { Text("Retry") }
                TextButton(onClick = { vm.error = null }) { Text("Dismiss") }
            }
        }
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("Type a message...") }, maxLines = 4, shape = RoundedCornerShape(24.dp))
            IconButton(onClick = mic) { Icon(Icons.Default.Mic, "Voice input", tint = Magenta) }
            FilledIconButton(onClick = {
                if (busy) vm.stop() else { vm.send(text); text = "" }
            }, enabled = busy || text.isNotBlank()) {
                if (busy) Icon(Icons.Default.Stop, "Stop") else Icon(Icons.AutoMirrored.Filled.Send, "Send")
            }
        }
    }
}

@Composable
fun VoiceScreen(vm: VibeViewModel, back: () -> Unit, go: (String) -> Unit) {
    val mic = withMic({ vm.error = "Microphone permission is needed to talk to Vibe." }) { vm.converse() }
    val title = when (vm.orb) {
        OrbState.IDLE -> "Tap the mic"
        OrbState.LISTENING -> "Listening..."
        OrbState.THINKING -> "Thinking..."
        OrbState.SPEAKING -> "Speaking..."
    }
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = back, Modifier.align(Alignment.Start)) { Icon(Icons.Default.Close, "Close") }
        Text(title, color = Magenta, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Orb(vm.orb, Modifier.fillMaxWidth().weight(1f))
        Column(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            if (vm.heard.isNotBlank()) Text("“${vm.heard}”", color = Lavender, textAlign = TextAlign.Center)
            if (vm.reply.isNotBlank()) Text(vm.reply, textAlign = TextAlign.Center)
            vm.error?.let { Text(it, color = Color(0xFFFF8A9A), textAlign = TextAlign.Center) }
        }
        Wave(vm.orb == OrbState.LISTENING || vm.orb == OrbState.SPEAKING, Modifier.fillMaxWidth().height(60.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hands-free (while open)", color = Lavender, fontSize = 13.sp)
            Switch(vm.handsFree, { on -> if (on) { vm.handsFree = true; mic() } else vm.stop() }, Modifier.padding(start = 8.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.stop(); go("chat") }) { Icon(Icons.Default.Chat, "Show chat") }
            FilledIconButton(onClick = { if (vm.orb == OrbState.IDLE) mic() else vm.stop() }, Modifier.size(80.dp), shape = CircleShape) {
                Icon(if (vm.orb == OrbState.IDLE) Icons.Default.Mic else Icons.Default.Stop, "Microphone", Modifier.size(36.dp))
            }
            IconButton(onClick = { vm.stop(); go("settings") }) { Icon(Icons.Default.Settings, "Settings") }
        }
        Text("Try: \"open camera\" or \"remind me to stretch in 10 minutes\"", color = Lavender, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun StudyScreen(vm: VibeViewModel, back: () -> Unit, go: (String) -> Unit) {
    val levels = listOf("LKG / Primary", "Middle school", "High school", "College", "Engineering", "Medical / Advanced science")
    var level by remember { mutableStateOf(vm.prefs.str("level", "High school")) }
    var topic by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }

    fun start(task: String) {
        vm.openPersona("Study Buddy", fresh = true) {
            vm.send("My level is $level. Topic: $topic. $task")
            go("chat")
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Header("Study Buddy", "From first steps to advanced science")
        Box {
            OutlinedButton(onClick = { menu = true }, Modifier.fillMaxWidth()) { Text("Level: $level ▾") }
            DropdownMenu(menu, { menu = false }) {
                levels.forEach { l -> DropdownMenuItem(text = { Text(l) }, onClick = { level = l; vm.prefs.put("level", l); menu = false }) }
            }
        }
        OutlinedTextField(topic, { topic = it }, Modifier.fillMaxWidth(), label = { Text("Subject, topic or problem") })
        listOf(
            "Teach me" to "First ask me one or two short questions to check what I already know, then teach step by step.",
            "Solve step by step" to "Solve this and explain every step.",
            "Explain simply" to "Explain it in very simple words with real-life examples.",
            "Practice questions" to "Give me five practice questions. Keep answers hidden until I ask.",
            "Quiz me" to "Quiz me one question at a time and mark each answer."
        ).forEach { (label, task) ->
            Button(onClick = { start(task) }, Modifier.fillMaxWidth(), enabled = topic.isNotBlank()) { Text(label) }
        }
        Text("Voice learning: use the mic in the chat, and the speaker icon to hear answers.", color = Lavender, fontSize = 12.sp)
    }
}
