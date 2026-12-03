package com.vibechat

import android.Manifest
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.time.*
import java.util.Date

private val zone: ZoneId get() = ZoneId.systemDefault()

@Composable
fun RoutineScreen(vm: VibeViewModel, start: String) {
    val context = LocalContext.current
    var tab by remember(start) { mutableStateOf(start) }
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var deleting by remember { mutableStateOf<Reminder?>(null) }
    val all by vm.reminders.collectAsStateWithLifecycle()
    var note by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        note = if (it) "" else "Notifications are off, so reminders can't appear. Enable them in system settings."
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    fun blank(kind: String, title: String = "") =
        Reminder(title = title, kind = kind, time = System.currentTimeMillis() + 3_600_000, daily = kind == "meal")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Header("Routine", "Build better habits")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Meals", "Hydration", "Reminders").forEach { t ->
                FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t) })
            }
        }
        if (note.isNotEmpty()) Text(note, color = Magenta, fontSize = 12.sp)
        if (Build.VERSION.SDK_INT >= 31 && !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) {
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
            }) { Text("Reminders may be late. Allow exact alarms") }
        }

        if (tab == "Hydration") Hydration(vm) else {
            val meals = tab == "Meals"
            val kind = if (meals) "meal" else "reminder"
            val today = LocalDate.now()
            val shown = all.filter { it.kind == kind }
                .sortedBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalTime() }
            val due = shown.filter { it.enabled && (it.daily || Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() == today) }
            Text("Today: ${due.count { it.isDone() }} done, ${due.count { !it.isDone() }} pending", fontWeight = FontWeight.Bold)
            if (shown.isEmpty()) Text("Nothing scheduled yet.", color = Lavender)
            shown.forEach { r ->
                val format = if (r.daily) DateFormat.getTimeInstance(DateFormat.SHORT)
                    else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                val label = (if (r.daily) "Daily at " else "") + format.format(Date(r.time))
                VCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(r.isDone(), { vm.toggleDone(r) })
                        Column(Modifier.weight(1f)) {
                            Text(r.title, fontWeight = FontWeight.SemiBold)
                            Text(label, color = Lavender, fontSize = 12.sp)
                        }
                        Switch(r.enabled, { vm.saveReminder(r.copy(enabled = it)) })
                        IconButton(onClick = { editing = r }) { Icon(Icons.Default.Edit, "Edit") }
                        IconButton(onClick = { deleting = r }) { Icon(Icons.Default.Delete, "Delete") }
                    }
                }
            }
            if (meals) {
                val missing = listOf("Breakfast", "Lunch", "Dinner").filter { n -> shown.none { it.title == n } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    missing.forEach { n -> AssistChip(onClick = { editing = blank("meal", n) }, label = { Text("+ $n") }) }
                }
            }
            Button(onClick = { editing = blank(kind) }, Modifier.fillMaxWidth()) {
                Text(if (meals) "Add meal time" else "Add reminder or routine")
            }
        }
    }
    editing?.let { r -> ReminderEditor(r, { editing = null }) { vm.saveReminder(it) } }
    deleting?.let { r -> Confirm("Delete reminder?", r.title, { deleting = null }) { vm.deleteReminder(r) } }
}

@Composable
private fun ReminderEditor(initial: Reminder, close: () -> Unit, save: (Reminder) -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial.title) }
    var daily by remember { mutableStateOf(initial.daily) }
    var at by remember { mutableStateOf(Instant.ofEpochMilli(initial.time).atZone(zone).toLocalDateTime().withSecond(0).withNano(0)) }
    val millis = at.atZone(zone).toInstant().toEpochMilli()
    val valid = title.isNotBlank() && (daily || millis > System.currentTimeMillis())

    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (initial.id == 0L) "New" else "Edit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                if (initial.kind != "meal") Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(daily, { daily = it })
                    Text("  Repeat daily")
                }
                if (!daily) OutlinedButton(onClick = {
                    DatePickerDialog(context, { _, y, m, d -> at = at.withDayOfMonth(1).withYear(y).withMonth(m + 1).withDayOfMonth(d) },
                        at.year, at.monthValue - 1, at.dayOfMonth).show()
                }) { Text("Date ${at.toLocalDate()}") }
                TimeButton("Time", at.hour * 60 + at.minute) { at = at.withHour(it / 60).withMinute(it % 60) }
                if (!valid) Text("Enter a title and a future time.", color = Lavender, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                save(initial.copy(title = title.trim(), daily = daily, time = millis, enabled = true, doneDate = ""))
                close()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } }
    )
}

@Composable
private fun Hydration(vm: VibeViewModel) {
    val context = LocalContext.current
    val water by vm.water.collectAsStateWithLifecycle()
    var on by remember { mutableStateOf(vm.prefs.bool("waterOn")) }
    var track by remember { mutableStateOf(vm.prefs.bool("waterTrack", true)) }
    var every by remember { mutableIntStateOf(vm.prefs.int("waterEvery", 90)) }
    var wake by remember { mutableIntStateOf(vm.prefs.int("wake", 480)) }
    var sleep by remember { mutableIntStateOf(vm.prefs.int("sleep", 1320)) }
    fun save(key: String, value: Any) {
        vm.prefs.put(key, value)
        Alarms.hydration(context)
    }

    VCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (on) "Reminders running" else "Reminders paused", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Switch(on, { on = it; save("waterOn", it) })
        }
        Text("Every $every minutes")
        Slider(every.toFloat(), { every = (it.toInt() / 15) * 15 }, valueRange = 15f..240f,
            onValueChangeFinished = { save("waterEvery", every) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeButton("Wake", wake) { wake = it; save("wake", it) }
            TimeButton("Sleep", sleep) { sleep = it; save("sleep", it) }
        }
    }
    VCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Track water intake", Modifier.weight(1f))
            Switch(track, { track = it; vm.prefs.put("waterTrack", it) })
        }
        if (track) {
            Text("$water ml today", color = Magenta, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.addWater(250) }) { Text("+250 ml") }
                Button(onClick = { vm.addWater(500) }) { Text("+500 ml") }
                TextButton(onClick = { vm.undoWater() }, enabled = water > 0) { Text("Undo") }
            }
        }
    }
}
