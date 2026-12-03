package com.vibechat

import android.app.Application
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalDate

enum class OrbState { IDLE, LISTENING, THINKING, SPEAKING }

class VibeViewModel(app: Application) : AndroidViewModel(app) {
    private val context: Context get() = getApplication()
    private val dao = VibeDb.get(app)
    val prefs = Prefs(app)
    private val voice = Voice(app)

    private fun <T> Flow<T>.state(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    val conversations = dao.conversations().state(emptyList())
    val reminders = dao.reminders().state(emptyList())
    val memories = dao.memories().state(emptyList())
    val water = dao.waterOn(LocalDate.now().toString()).state(0)
    fun waterToday() = dao.waterOn(LocalDate.now().toString())
    fun messages(id: Long) = dao.messages(id)

    var chatId by mutableLongStateOf(0L); private set
    var chatTitle by mutableStateOf("Vibe"); private set
    var orb by mutableStateOf(OrbState.IDLE); private set
    var error by mutableStateOf<String?>(null)
    var heard by mutableStateOf(""); private set
    var reply by mutableStateOf(""); private set
    var handsFree by mutableStateOf(false)
    private var job: Job? = null

    init {
        // Make sure saved alarms exist even if the system cleared them.
        viewModelScope.launch {
            dao.allReminders().forEach { Alarms.schedule(context, it) }
            Alarms.hydration(context, keep = true)
            Alarms.filter(context)
        }
    }

    fun open(c: Conversation) {
        stop()
        chatId = c.id
        chatTitle = c.title
        error = null
    }

    /** Opens the newest chat for a persona, or a fresh one. */
    fun openPersona(persona: String, fresh: Boolean = false, then: () -> Unit) = viewModelScope.launch {
        val existing = if (fresh) null else dao.conversations().first().firstOrNull { it.persona == persona }
        open(existing ?: newConversation(persona))
        then()
    }

    private suspend fun newConversation(persona: String): Conversation {
        val c = Conversation(title = persona, persona = persona)
        return c.copy(id = dao.addConversation(c))
    }

    fun send(text: String, speak: Boolean = prefs.bool("autoSpeak"), onSpoken: () -> Unit = {}) {
        val clean = text.trim()
        if (clean.isEmpty() || orb == OrbState.THINKING) return
        voice.stopSpeaking()
        error = null
        reply = ""
        orb = OrbState.THINKING
        job = viewModelScope.launch {
            try {
                val chat = dao.conversation(chatId) ?: newConversation("Vibe").also { chatId = it.id; chatTitle = it.title }
                dao.addMessage(Message(chatId = chat.id, fromUser = true, text = clean))
                dao.updateConversation(chat.copy(preview = clean, updated = System.currentTimeMillis()))
                val answer = askAi(
                    prefs.str("url"), prefs.token,
                    systemPrompt(chat.persona, prefs.str("name"), dao.allMemories()),
                    dao.recent(chat.id).reversed()
                )
                dao.addMessage(Message(chatId = chat.id, fromUser = false, text = answer))
                dao.updateConversation(chat.copy(preview = answer.take(80), updated = System.currentTimeMillis()))
                reply = answer
                if (speak) say(answer, onSpoken) else { orb = OrbState.IDLE; onSpoken() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not reach the AI server."
                orb = OrbState.IDLE
            }
        }
    }

    /** Re-sends the last question after a failure. */
    fun retry() = viewModelScope.launch {
        val history = dao.recent(chatId).reversed()
        val chat = dao.conversation(chatId) ?: return@launch
        if (history.lastOrNull()?.fromUser != true) return@launch
        error = null
        orb = OrbState.THINKING
        job = launch {
            try {
                val answer = askAi(prefs.str("url"), prefs.token, systemPrompt(chat.persona, prefs.str("name"), dao.allMemories()), history)
                dao.addMessage(Message(chatId = chat.id, fromUser = false, text = answer))
                orb = OrbState.IDLE
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message
                orb = OrbState.IDLE
            }
        }
    }

    fun say(text: String, done: () -> Unit = {}) {
        orb = OrbState.SPEAKING
        voice.speak(text) { orb = OrbState.IDLE; done() }
    }

    fun stop() {
        handsFree = false
        job?.cancel()
        voice.stopListening()
        voice.stopSpeaking()
        orb = OrbState.IDLE
    }

    fun dictate(onText: (String) -> Unit) {
        stop()
        orb = OrbState.LISTENING
        voice.listen(
            onPartial = { onText(it) },
            onResult = { orb = OrbState.IDLE; onText(it) },
            onError = { orb = OrbState.IDLE; error = it }
        )
    }

    /** Voice screen: listen, run a local command or ask the AI, speak, and repeat when hands-free. */
    fun converse() {
        voice.stopSpeaking()
        error = null
        heard = ""
        orb = OrbState.LISTENING
        voice.listen(
            onPartial = { heard = it },
            onResult = { text ->
                heard = text
                orb = OrbState.IDLE
                val again = { if (handsFree) converse() }
                if (text.isBlank()) return@listen
                if (handsFree && text.lowercase().trim() in listOf("stop", "stop listening", "goodbye")) {
                    handsFree = false
                    reply = "Okay, I've stopped listening."
                    say(reply)
                    return@listen
                }
                val done = command(text)
                if (done != null) { reply = done; say(done, again) } else send(text, speak = true, onSpoken = again)
            },
            onError = { orb = OrbState.IDLE; error = it; handsFree = false }
        )
    }

    /** Commands handled on the phone. Returns null when the text should go to the AI. */
    private fun command(text: String): String? {
        val t = text.lowercase().trim()
        Regex("remind me to (.+) in (\\d+) (minute|hour)s?").find(t)?.let {
            val (what, n, unit) = it.destructured
            val ms = n.toLong() * (if (unit == "hour") 3_600_000L else 60_000L)
            saveReminder(Reminder(title = what, kind = "reminder", time = System.currentTimeMillis() + ms, daily = false))
            if (!context.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled())
                return "Saved, but notifications are off. Open the Routine tab to allow them."
            return "Okay, I'll remind you to $what in $n $unit${if (n == "1") "" else "s"}."
        }
        if (t == "i drank water" || t == "log water") {
            addWater(250)
            return "Logged 250 millilitres."
        }
        val screens = mapOf(
            "open settings" to Settings.ACTION_SETTINGS,
            "open wi-fi settings" to Settings.ACTION_WIFI_SETTINGS,
            "open wifi settings" to Settings.ACTION_WIFI_SETTINGS,
            "open bluetooth settings" to Settings.ACTION_BLUETOOTH_SETTINGS
        )
        screens[t]?.let { return if (launch(Intent(it))) "Opening it now." else "I couldn't open that." }
        if (t.startsWith("open ")) {
            val wanted = t.removePrefix("open ")
            val pm = context.packageManager
            val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            val app = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == wanted }
            val intent = app?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
            return if (intent != null && launch(intent)) "Opening $wanted." else "I couldn't find an app called $wanted."
        }
        return null
    }

    private fun launch(i: Intent) = runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    fun deleteChat(id: Long) = viewModelScope.launch { stop(); dao.deleteConversation(id) }
    fun clearHistory() = viewModelScope.launch { stop(); dao.clearConversations(); chatId = 0 }

    fun saveReminder(r: Reminder) = viewModelScope.launch {
        val id = dao.saveReminder(r)
        Alarms.schedule(context, r.copy(id = id))
    }

    fun toggleDone(r: Reminder) = saveReminder(r.copy(doneDate = if (r.isDone()) "" else LocalDate.now().toString()))

    fun deleteReminder(r: Reminder) = viewModelScope.launch {
        Alarms.cancel(context, r.id)
        dao.deleteReminder(r)
    }

    fun addWater(ml: Int) = viewModelScope.launch { dao.addWater(Water(ml = ml, date = LocalDate.now().toString())) }
    fun undoWater() = viewModelScope.launch { dao.undoWater() }
    fun saveMemory(m: Memory) = viewModelScope.launch { dao.saveMemory(m) }
    fun deleteMemory(m: Memory) = viewModelScope.launch { dao.deleteMemory(m) }

    override fun onCleared() = voice.release()
}
