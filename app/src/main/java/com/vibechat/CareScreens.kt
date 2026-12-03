package com.vibechat

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*

private data class Battery(
    val level: Int, val status: String, val plugged: Boolean, val temp: Float,
    val volts: Float, val health: String, val currentMa: Int?, val fullIn: Long?
)

private fun readBattery(c: Context): Battery {
    val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val bm = c.getSystemService(BatteryManager::class.java)
    fun x(name: String) = i?.getIntExtra(name, -1) ?: -1
    val status = when (x(BatteryManager.EXTRA_STATUS)) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
        else -> "Unknown"
    }
    val health = when (x(BatteryManager.EXTRA_HEALTH)) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
        else -> "Unavailable"
    }
    val current = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    val remaining = if (Build.VERSION.SDK_INT >= 28) bm.computeChargeTimeRemaining() else -1L
    return Battery(
        level = x(BatteryManager.EXTRA_LEVEL) * 100 / x(BatteryManager.EXTRA_SCALE).coerceAtLeast(1),
        status = status,
        plugged = x(BatteryManager.EXTRA_PLUGGED) > 0,
        temp = x(BatteryManager.EXTRA_TEMPERATURE) / 10f,
        volts = x(BatteryManager.EXTRA_VOLTAGE) / 1000f,
        health = health,
        // Units are microamps by spec; some phones differ.
        currentMa = if (current == Int.MIN_VALUE || current == 0) null else current / 1000,
        fullIn = if (remaining > 0) remaining / 60000 else null
    )
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) = VCard(modifier) {
    Text(label, color = Lavender, fontSize = 12.sp)
    Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun CareScreen(vm: VibeViewModel, go: (String) -> Unit) {
    val context = LocalContext.current
    var b by remember { mutableStateOf(readBattery(context)) }
    val history = remember { mutableStateListOf<Int>() }
    var sessionStart by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            b = readBattery(context)
            history.add(b.currentMa?.let { kotlin.math.abs(it) } ?: b.level)
            if (history.size > 60) history.removeAt(0)
            if (!b.plugged) sessionStart = null
            else if (sessionStart == null) sessionStart = System.currentTimeMillis() to b.level
            delay(2000)
        }
    }
    fun open(action: String) = runCatching { context.startActivity(Intent(action)) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Header("Phone Care", "Keep your device healthy")
        Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(170.dp)) {
                drawArc(CardBg, 0f, 360f, false, style = Stroke(12.dp.toPx()))
                drawArc(Brush.sweepGradient(listOf(Color.Cyan, Violet, Magenta, Color.Cyan)), -90f, b.level * 3.6f, false,
                    style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${b.level}%", fontSize = 36.sp, fontWeight = FontWeight.Bold)
                Text("Battery", color = Lavender)
            }
        }
        Text(b.status + (b.fullIn?.let { " • about ${it / 60}h ${it % 60}m until full (estimate)" } ?: ""),
            Modifier.align(Alignment.CenterHorizontally), color = Lavender)
        sessionStart?.let { (time, level) ->
            Text("Session seen on this screen: +${b.level - level}% in ${(System.currentTimeMillis() - time) / 60000} min",
                color = Lavender, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Temperature", "%.1f °C".format(b.temp), Modifier.weight(1f))
            Stat("Current", b.currentMa?.let { "$it mA" } ?: "Unavailable", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Voltage", "%.2f V".format(b.volts), Modifier.weight(1f))
            Stat("Health", b.health, Modifier.weight(1f))
        }
        VCard(Modifier.fillMaxWidth()) {
            val title = if (b.currentMa != null) "Live current (mA, size only)" else "Live battery level (%)"
            Text(title, color = Lavender, fontSize = 12.sp)
            Canvas(Modifier.fillMaxWidth().height(80.dp)) {
                val top = (history.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
                history.zipWithNext().forEachIndexed { i, (a, z) ->
                    drawLine(Magenta, Offset(size.width * i / 59f, size.height * (1 - a / top)),
                        Offset(size.width * (i + 1) / 59f, size.height * (1 - z / top)), 2.dp.toPx())
                }
            }
        }
        Item(Icons.Default.RemoveRedEye, "Eye Comfort", "Reduce blue light, ease your eyes", { go("eye") })
        Item(Icons.Default.Schedule, "Screen Time & Battery Usage", "Opens your phone's usage screen", { open(Intent.ACTION_POWER_USAGE_SUMMARY) })
        Item(Icons.Default.BatterySaver, "Battery Saver", "Extend battery life", { open(Settings.ACTION_BATTERY_SAVER_SETTINGS) })
        Item(Icons.Default.Folder, "My Files", "Open, find or delete files you choose", { go("files") })
    }
}

@Composable
fun EyeScreen(vm: VibeViewModel, back: () -> Unit) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(EyeFilterService.running) }
    var strength by remember { mutableIntStateOf(vm.prefs.int("filterStrength", 40)) }
    var auto by remember { mutableStateOf(vm.prefs.bool("filterAuto")) }
    var start by remember { mutableIntStateOf(vm.prefs.int("filterStart", 1200)) }
    var end by remember { mutableIntStateOf(vm.prefs.int("filterEnd", 360)) }
    var explain by remember { mutableStateOf(false) }
    fun allowed() = Settings.canDrawOverlays(context).also { if (!it) explain = true }
    fun save(k: String, v: Any) {
        vm.prefs.put(k, v)
        Alarms.filter(context)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Header("Eye Comfort", "A warm tint over your screen")
        Item(Icons.Default.NightsStay, "Warm filter", if (on) "On" else "Off", {
            if (on) { EyeFilterService.stop(context); on = false }
            else if (allowed()) { EyeFilterService.start(context); on = true }
        }) {
            Switch(on, {
                if (!it) { EyeFilterService.stop(context); on = false }
                else if (allowed()) { EyeFilterService.start(context); on = true }
            })
        }
        VCard(Modifier.fillMaxWidth()) {
            Text("Intensity $strength%")
            Slider(strength.toFloat(), { strength = it.toInt() }, valueRange = 5f..80f, onValueChangeFinished = {
                vm.prefs.put("filterStrength", strength)
                if (on) EyeFilterService.start(context)
            })
        }
        VCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Automatic night schedule", Modifier.weight(1f))
                Switch(auto, { if (!it || allowed()) { auto = it; save("filterAuto", it) } })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeButton("From", start) { start = it; save("filterStart", it) }
                TimeButton("To", end) { end = it; save("filterEnd", it) }
            }
        }
    }
    if (explain) Confirm(
        "Permission needed",
        "To tint the screen, VibeChat needs \"Display over other apps\". It only draws a color and reads nothing. Enable it, then switch the filter on again.",
        { explain = false }
    ) { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) }
}

private data class Doc(val name: String, val uri: Uri, val mime: String)

/** Searches only inside the folder the user picked. */
private fun findFiles(c: Context, tree: Uri, query: String): List<Doc> {
    val found = mutableListOf<Doc>()
    val queue = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(tree)))
    var seen = 0
    val columns = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE
    )
    while (queue.isNotEmpty() && found.size < 50 && seen < 5000) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, queue.removeFirst())
        c.contentResolver.query(children, columns, null, null, null)?.use {
            while (it.moveToNext()) {
                seen++
                val id = it.getString(0)
                val name = it.getString(1) ?: continue
                val mime = it.getString(2) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) queue.add(id)
                else if (name.contains(query, true)) found.add(Doc(name, DocumentsContract.buildDocumentUriUsingTree(tree, id), mime))
            }
        }
    }
    return found
}

@Composable
fun FilesScreen(back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var folder by remember { mutableStateOf<Uri?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(listOf<Doc>()) }
    var message by remember { mutableStateOf("Choose a file or a folder. VibeChat sees only what you pick.") }
    var deleting by remember { mutableStateOf<Doc?>(null) }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) results = listOf(Doc(it.getString(0), uri, context.contentResolver.getType(uri) ?: "*/*"))
            }
        }
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        folder = it
        if (it != null) message = "Folder selected. Type a name and search."
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Header("My Files", "Permission-based file help")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { pickFile.launch(arrayOf("*/*")) }) { Text("Pick file") }
            Button(onClick = { pickFolder.launch(null) }) { Text("Pick folder") }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("File name") }, singleLine = true)
        Button(enabled = folder != null && query.isNotBlank(), onClick = {
            val tree = folder ?: return@Button
            message = "Searching..."
            scope.launch {
                results = withContext(Dispatchers.IO) { runCatching { findFiles(context, tree, query) }.getOrDefault(emptyList()) }
                message = if (results.isEmpty()) "No matching files found." else "${results.size} found"
            }
        }) { Text("Search folder") }
        Text(message, color = Lavender, fontSize = 12.sp)
        results.forEach { doc ->
            Item(Icons.Default.Description, doc.name, "Tap to open", {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(doc.uri, doc.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                }.onFailure { message = "No app can open this file." }
            }) {
                IconButton(onClick = { deleting = doc }) { Icon(Icons.Default.Delete, "Delete") }
            }
        }
    }
    deleting?.let { doc ->
        Confirm("Delete permanently?", "${doc.name} cannot be recovered.", { deleting = null }) {
            val ok = runCatching { DocumentsContract.deleteDocument(context.contentResolver, doc.uri) }.getOrDefault(false)
            if (ok) results = results - doc
            message = if (ok) "Deleted." else "Couldn't delete: Android or the file's app didn't allow it."
        }
    }
}

@Composable
fun MoreScreen(vm: VibeViewModel, go: (String) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Header("More", "Your VibeChat settings")
        Item(Icons.Default.Person, vm.prefs.str("name").ifBlank { "Set your name" }, "Profile and AI server", { go("settings") })
        Item(Icons.Default.Memory, "Memory", "What Vibe remembers about you", { go("memory") })
        Item(Icons.Default.School, "Study Assistant", "Lessons, practice and quizzes", { go("study") })
        Item(Icons.Default.RecordVoiceOver, "Voice Assistant", "Talk hands-free", { go("voice") })
        Item(Icons.Default.Language, "Voice & Language", "Phone text-to-speech settings", {
            runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
        })
        Item(Icons.Default.Security, "Permissions", "Control what Vibe can access", {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
        })
        Text("VibeChat v1.0.0 • Vibe is an AI and can make mistakes.", color = Lavender, fontSize = 12.sp)
    }
}

@Composable
fun MemoryScreen(vm: VibeViewModel, back: () -> Unit) {
    val items by vm.memories.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Memory?>(null) }
    var deleting by remember { mutableStateOf<Memory?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Header("Memory", "Stored on this phone. Sent to your AI server with each chat.")
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("e.g. I like short explanations") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = text.isNotBlank(), onClick = {
                vm.saveMemory(Memory(id = editing?.id ?: 0, text = text.trim()))
                text = ""
                editing = null
            }) { Text(if (editing == null) "Remember this" else "Save change") }
            if (editing != null) TextButton(onClick = { editing = null; text = "" }) { Text("Cancel") }
        }
        items.forEach { m ->
            Item(Icons.Default.Memory, m.text, "Tap to edit", { editing = m; text = m.text }) {
                IconButton(onClick = { deleting = m }) { Icon(Icons.Default.Delete, "Delete") }
            }
        }
    }
    deleting?.let { m -> Confirm("Forget this?", m.text, { deleting = null }) { vm.deleteMemory(m) } }
}

@Composable
fun SettingsScreen(vm: VibeViewModel, back: () -> Unit) {
    var name by remember { mutableStateOf(vm.prefs.str("name")) }
    var url by remember { mutableStateOf(vm.prefs.str("url")) }
    var token by remember { mutableStateOf(vm.prefs.token) }
    var speak by remember { mutableStateOf(vm.prefs.bool("autoSpeak")) }
    var saved by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Header("Settings", "Profile and AI connection")
        OutlinedTextField(name, { name = it; saved = "" }, Modifier.fillMaxWidth(), label = { Text("Your name") }, singleLine = true)
        OutlinedTextField(url, { url = it; saved = "" }, Modifier.fillMaxWidth(), label = { Text("Backend URL (https://...)") }, singleLine = true)
        OutlinedTextField(token, { token = it; saved = "" }, Modifier.fillMaxWidth(), label = { Text("App access token (APP_TOKEN)") },
            singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Read chat replies aloud", Modifier.weight(1f))
            Switch(speak, { speak = it; vm.prefs.put("autoSpeak", it) })
        }
        Button(onClick = {
            vm.prefs.put("name", name.trim())
            vm.prefs.put("url", url.trim())
            vm.prefs.token = token.trim()
            saved = "Saved."
        }, Modifier.fillMaxWidth()) { Text("Save") }
        Text(saved, color = Magenta)
    }
}
