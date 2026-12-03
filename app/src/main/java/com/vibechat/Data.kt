package com.vibechat

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.security.KeyStore
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Entity
data class Conversation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val persona: String,
    val preview: String = "",
    val updated: Long = System.currentTimeMillis()
)

@Entity(
    foreignKeys = [ForeignKey(entity = Conversation::class, parentColumns = ["id"], childColumns = ["chatId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("chatId")]
)
data class Message(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chatId: Long,
    val fromUser: Boolean,
    val text: String,
    val time: Long = System.currentTimeMillis()
)

/** kind: "reminder" or "meal". For daily items only the clock time of [time] is used. */
@Entity
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val kind: String,
    val time: Long,
    val daily: Boolean,
    val enabled: Boolean = true,
    val doneDate: String = ""
) {
    fun isDone() = if (daily) doneDate == LocalDate.now().toString() else doneDate.isNotEmpty()
}

@Entity
data class Memory(@PrimaryKey(autoGenerate = true) val id: Long = 0, val text: String)

@Entity
data class Water(@PrimaryKey(autoGenerate = true) val id: Long = 0, val ml: Int, val date: String)

@Dao
interface VibeDao {
    @Query("SELECT * FROM Conversation ORDER BY updated DESC") fun conversations(): Flow<List<Conversation>>
    @Query("SELECT * FROM Conversation WHERE id = :id") suspend fun conversation(id: Long): Conversation?
    @Insert suspend fun addConversation(c: Conversation): Long
    @Update suspend fun updateConversation(c: Conversation)
    @Query("DELETE FROM Conversation WHERE id = :id") suspend fun deleteConversation(id: Long)
    @Query("DELETE FROM Conversation") suspend fun clearConversations()

    @Query("SELECT * FROM Message WHERE chatId = :chatId ORDER BY id") fun messages(chatId: Long): Flow<List<Message>>
    @Query("SELECT * FROM Message WHERE chatId = :chatId ORDER BY id DESC LIMIT 20") suspend fun recent(chatId: Long): List<Message>
    @Insert suspend fun addMessage(m: Message)

    @Query("SELECT * FROM Reminder ORDER BY time") fun reminders(): Flow<List<Reminder>>
    @Query("SELECT * FROM Reminder") suspend fun allReminders(): List<Reminder>
    @Query("SELECT * FROM Reminder WHERE id = :id") suspend fun reminder(id: Long): Reminder?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveReminder(r: Reminder): Long
    @Delete suspend fun deleteReminder(r: Reminder)

    @Query("SELECT * FROM Memory ORDER BY id DESC") fun memories(): Flow<List<Memory>>
    @Query("SELECT * FROM Memory") suspend fun allMemories(): List<Memory>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveMemory(m: Memory)
    @Delete suspend fun deleteMemory(m: Memory)

    @Query("SELECT COALESCE(SUM(ml), 0) FROM Water WHERE date = :date") fun waterOn(date: String): Flow<Int>
    @Insert suspend fun addWater(w: Water)
    @Query("DELETE FROM Water WHERE id = (SELECT MAX(id) FROM Water)") suspend fun undoWater()
}

@Database(entities = [Conversation::class, Message::class, Reminder::class, Memory::class, Water::class], version = 1, exportSchema = false)
abstract class VibeDb : RoomDatabase() {
    abstract fun dao(): VibeDao

    companion object {
        @Volatile private var db: VibeDb? = null
        fun get(c: Context): VibeDao = (db ?: synchronized(this) {
            db ?: Room.databaseBuilder(c.applicationContext, VibeDb::class.java, "vibe.db").build().also { db = it }
        }).dao()
    }
}

/** User settings. The backend access token is encrypted with an Android Keystore key. */
class Prefs(c: Context) {
    private val p = c.applicationContext.getSharedPreferences("vibe", Context.MODE_PRIVATE)

    fun str(k: String, d: String = "") = p.getString(k, d) ?: d
    fun int(k: String, d: Int) = p.getInt(k, d)
    fun bool(k: String, d: Boolean = false) = p.getBoolean(k, d)
    fun put(k: String, v: Any) {
        val e = p.edit()
        when (v) {
            is String -> e.putString(k, v)
            is Int -> e.putInt(k, v)
            is Boolean -> e.putBoolean(k, v)
        }
        e.apply()
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("vibe", null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder("vibe", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }

    var token: String
        get() = runCatching {
            val (iv, data) = str("token").split(":").map { Base64.decode(it, Base64.NO_WRAP) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data))
        }.getOrDefault("")
        set(value) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val data = cipher.doFinal(value.toByteArray())
            put("token", Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP))
        }
}
