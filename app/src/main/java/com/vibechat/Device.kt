package com.vibechat

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.*
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.View
import android.view.WindowManager
import kotlinx.coroutines.*
import java.time.*

private val zone: ZoneId get() = ZoneId.systemDefault()

fun channel(c: Context) {
    val nm = c.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("reminders", "Reminders", NotificationManager.IMPORTANCE_HIGH))
    nm.createNotificationChannel(NotificationChannel("filter", "Eye comfort", NotificationManager.IMPORTANCE_LOW))
}

private fun openApp(c: Context) =
    PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

object Alarms {
    const val HYDRATION = -1L
    const val FILTER_ON = -2L
    const val FILTER_OFF = -3L

    private fun pending(c: Context, id: Long) = PendingIntent.getBroadcast(
        c, id.toInt(), Intent(c, AlarmReceiver::class.java).putExtra("id", id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun set(c: Context, id: Long, at: Long) {
        val am = c.getSystemService(AlarmManager::class.java)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(c, id))
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(c, id))
    }

    fun cancel(c: Context, id: Long) = c.getSystemService(AlarmManager::class.java).cancel(pending(c, id))

    /** Next occurrence of a time of day, given as minutes after midnight. */
    private fun next(minute: Int): Long {
        var t = LocalDate.now().atTime(minute / 60, minute % 60).atZone(zone)
        if (t.toInstant().toEpochMilli() <= System.currentTimeMillis()) t = t.plusDays(1)
        return t.toInstant().toEpochMilli()
    }

    fun schedule(c: Context, r: Reminder) {
        cancel(c, r.id)
        if (!r.enabled) return
        if (r.daily) {
            val t = Instant.ofEpochMilli(r.time).atZone(zone)
            set(c, r.id, next(t.hour * 60 + t.minute))
        } else if (r.time > System.currentTimeMillis() && r.doneDate.isEmpty()) set(c, r.id, r.time)
    }

    fun hydration(c: Context, keep: Boolean = false) {
        cancel(c, HYDRATION)
        val p = Prefs(c)
        if (!p.bool("waterOn")) return
        val every = p.int("waterEvery", 90).coerceAtLeast(15)
        val wake = p.int("wake", 8 * 60)
        val sleep = p.int("sleep", 22 * 60)
        val saved = p.str("waterNext").toLongOrNull() ?: 0L
        if (keep && saved > System.currentTimeMillis()) return set(c, HYDRATION, saved)
        var t = LocalDateTime.now().plusMinutes(every.toLong())
        val m = t.hour * 60 + t.minute
        // Waking hours may cross midnight.
        val awake = if (wake <= sleep) m in wake..sleep else m >= wake || m <= sleep
        val at = if (awake) t.atZone(zone).toInstant().toEpochMilli() else next(wake)
        p.put("waterNext", at.toString())
        set(c, HYDRATION, at)
    }

    fun filter(c: Context) {
        cancel(c, FILTER_ON)
        cancel(c, FILTER_OFF)
        val p = Prefs(c)
        if (!p.bool("filterAuto")) return
        set(c, FILTER_ON, next(p.int("filterStart", 20 * 60)))
        set(c, FILTER_OFF, next(p.int("filterEnd", 6 * 60)))
    }
}

fun notify(c: Context, id: Int, title: String, text: String) {
    channel(c)
    val n = Notification.Builder(c, "reminders")
        .setSmallIcon(R.drawable.ic_orb)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(openApp(c))
        .setAutoCancel(true)
        .build()
    c.getSystemService(NotificationManager::class.java).notify(id, n)
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        when (val id = intent.getLongExtra("id", 0)) {
            Alarms.HYDRATION -> {
                notify(c, -1, "Stay hydrated", "Time for some water")
                Alarms.hydration(c)
            }
            Alarms.FILTER_ON -> { EyeFilterService.start(c); Alarms.filter(c) }
            Alarms.FILTER_OFF -> { EyeFilterService.stop(c); Alarms.filter(c) }
            else -> {
                val result = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val r = VibeDb.get(c).reminder(id)
                        if (r != null && r.enabled) {
                            notify(c, id.toInt(), r.title, if (r.kind == "meal") "Meal time" else "Reminder")
                            if (r.daily) Alarms.schedule(c, r)
                        }
                    } finally {
                        result.finish()
                    }
                }
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                VibeDb.get(c).allReminders().forEach { Alarms.schedule(c, it) }
                Alarms.hydration(c, keep = true)
                Alarms.filter(c)
            } finally {
                result.finish()
            }
        }
    }
}

class EyeFilterService : Service() {
    private var view: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        channel(this)
        val n = Notification.Builder(this, "filter")
            .setSmallIcon(R.drawable.ic_orb)
            .setContentTitle("Eye comfort is on")
            .setContentText("Tap to adjust or turn off")
            .setContentIntent(openApp(this))
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(7, n)

        if (!Settings.canDrawOverlays(this) || intent?.action == "stop") {
            stopSelf()
            return START_NOT_STICKY
        }
        val wm = getSystemService(WindowManager::class.java)
        val strength = Prefs(this).int("filterStrength", 40) // percent
        val v = view ?: View(this).also {
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            // Android 12+ blocks touches through overlays more opaque than 0.8.
            lp.alpha = 0.8f
            wm.addView(it, lp)
            view = it
        }
        v.setBackgroundColor(Color.argb(strength.coerceIn(5, 80) * 255 / 100, 255, 120, 0))
        running = true
        return START_STICKY
    }

    override fun onDestroy() {
        view?.let { getSystemService(WindowManager::class.java).removeView(it) }
        view = null
        running = false
        super.onDestroy()
    }

    companion object {
        var running = false
            private set

        fun start(c: Context) {
            if (!Settings.canDrawOverlays(c)) return
            runCatching { c.startForegroundService(Intent(c, EyeFilterService::class.java)) }
                .onFailure { notify(c, -2, "Eye comfort", "Android blocked auto-start. Open VibeChat to turn it on.") }
        }

        fun stop(c: Context) {
            c.stopService(Intent(c, EyeFilterService::class.java))
            running = false
        }
    }
}

/** Speech recognition and text-to-speech. Create and use on the main thread. */
class Voice(private val c: Context) {
    private var recognizer: SpeechRecognizer? = null
    private var ready = false
    private var onSpoken: () -> Unit = {}
    private val main = Handler(Looper.getMainLooper())
    private val tts: TextToSpeech = TextToSpeech(c.applicationContext) { ready = it == TextToSpeech.SUCCESS }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { main.post { onSpoken() } }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { main.post { onSpoken() } }
        })
    }

    fun listen(onPartial: (String) -> Unit, onResult: (String) -> Unit, onError: (String) -> Unit) {
        stopListening()
        if (!SpeechRecognizer.isRecognitionAvailable(c)) return onError("Speech recognition is not available on this phone.")
        fun first(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
        val fail = onError
        recognizer = SpeechRecognizer.createSpeechRecognizer(c).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) = onResult(first(results))
                override fun onPartialResults(partial: Bundle?) = onPartial(first(partial))
                override fun onError(error: Int) {
                    fail(when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech needs a network connection."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
                        else -> "Microphone error $error"
                    })
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            )
        }
    }

    fun stopListening() {
        recognizer?.destroy()
        recognizer = null
    }

    fun speak(text: String, done: () -> Unit = {}) {
        onSpoken = done
        if (!ready || tts.speak(text.take(3900), TextToSpeech.QUEUE_FLUSH, null, "vibe") != TextToSpeech.SUCCESS) done()
    }

    fun stopSpeaking() {
        onSpoken = {}
        tts.stop()
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts.shutdown()
    }
}
