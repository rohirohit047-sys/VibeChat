package com.vibechat

import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

val personas = linkedMapOf(
    "Vibe" to "Be a warm everyday companion.",
    "Study Buddy" to "Be a patient tutor. If the learner's level or prior knowledge is unknown, find it out first, once. Teach step by step with real-life examples. When asked for a quiz, ask one question at a time, wait for the answer, then mark and explain it.",
    "Life Guidance" to "Offer thoughtful, practical, balanced guidance.",
    "Creative Ideas" to "Brainstorm original, concrete ideas.",
    "Relationship & Emotions" to "Listen with empathy. Encourage real human connection and professional help when serious.",
    "General Knowledge" to "Answer factual questions accurately and say when unsure."
)

fun systemPrompt(persona: String, name: String, memories: List<Memory>): String = buildString {
    append("You are Vibe, the AI companion in the VibeChat app. You are friendly, supportive and natural, ")
    append("and always honest that you are an AI. Explain hard things simply. Use the conversation context ")
    append("and never ask again for something already answered. Never claim to have done a phone action. ")
    append("Reply in plain text without markdown. ")
    append(personas[persona] ?: "")
    if (name.isNotBlank()) append("\nThe user's name is $name.")
    if (memories.isNotEmpty()) append("\nThings the user saved for you to remember:\n" + memories.joinToString("\n") { "- " + it.text })
}

/** Talks only to your own backend (backend/worker.js). The provider API key never reaches the phone. */
suspend fun askAi(url: String, token: String, system: String, history: List<Message>): String = coroutineScope {
    require(url.startsWith("https://")) { "Add your https backend URL in More > Settings." }
    val connection = URL(url).openConnection() as HttpURLConnection
    val request = async(Dispatchers.IO) {
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 60000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Authorization", "Bearer $token")
        val messages = JSONArray()
        history.forEach {
            messages.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text))
        }
        val body = JSONObject().put("system", system).put("messages", messages).toString()
        connection.outputStream.use { it.write(body.toByteArray()) }
        val ok = connection.responseCode in 200..299
        val text = (if (ok) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (!ok) error("Server error ${connection.responseCode}: ${text.take(300)}")
        JSONObject(text).getString("reply")
    }
    try {
        request.await()
    } catch (e: CancellationException) {
        // "Stop" pressed: close the socket so the blocking read ends immediately.
        Thread { connection.disconnect() }.start()
        throw e
    }
}
