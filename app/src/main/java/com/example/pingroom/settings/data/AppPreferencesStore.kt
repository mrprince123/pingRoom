package com.example.pingroom.settings.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class ThemePresetId(val displayName: String, val accentHex: Long, val outBubbleHex: Long, val outBubbleEndHex: Long, val inBubbleHex: Long, val bgHex: Long) {
    OCEAN_TEAL("Ocean Teal", 0xFF84D0F2, 0xFF0B6E8C, 0xFF00546D, 0xFF272A2D, 0xFF101416),
    VELVET_ROSE("Velvet Rose", 0xFFF472B6, 0xFF9D174D, 0xFF701A75, 0xFF2B2129, 0xFF150E14),
    MIDNIGHT_STARS("Midnight Stars", 0xFF818CF8, 0xFF3730A3, 0xFF1E1B4B, 0xFF232538, 0xFF0B0D18),
    FOREST_NIGHT("Forest Night", 0xFF34D399, 0xFF065F46, 0xFF064E3B, 0xFF1F2B26, 0xFF0C1411),
    BLACK_GOLD("Black Gold", 0xFFFBBF24, 0xFFB45309, 0xFF78350F, 0xFF27241D, 0xFF0E0D0A),
    MINT_LATTE("Mint Latte", 0xFF2DD4BF, 0xFF0F766E, 0xFF115E59, 0xFF222A2A, 0xFF0F1616),
    DESERT_DUNES("Desert Dunes", 0xFFFB923C, 0xFFC2410C, 0xFF9A3412, 0xFF2D2420, 0xFF17110E)
}

enum class ChatFontOption(val label: String) {
    DEFAULT("System Default"),
    ROUNDED("Rounded Sans"),
    SERIF("Classic Serif"),
    MONOSPACE("Monospace Code")
}

enum class ChatPatternOption(val label: String) {
    NONE("None"),
    DOTS("Subtle Dots"),
    WAVES("Gentle Waves"),
    STARS("Night Stars"),
    GRID("Minimal Grid")
}

enum class AppIconStyle(val label: String, val aliasClass: String) {
    DEFAULT("PingRoom Default", "com.example.pingroom.MainActivity"),
    ROSE("Velvet Rose", "com.example.pingroom.LauncherRose"),
    MIDNIGHT("Midnight Indigo", "com.example.pingroom.LauncherMidnight")
}

data class AppearanceState(
    val isDark: Boolean = true,
    val preset: ThemePresetId = ThemePresetId.OCEAN_TEAL,
    val customAccentHex: Long = ThemePresetId.OCEAN_TEAL.accentHex,
    val gradientBubbles: Boolean = true,
    val bubbleCornerDp: Int = 18,
    val chatFont: ChatFontOption = ChatFontOption.DEFAULT,
    val textScale: Float = 1.0f,
    val chatPattern: ChatPatternOption = ChatPatternOption.NONE,
    val appIcon: AppIconStyle = AppIconStyle.DEFAULT
) {
    fun toLookCode(): String {
        val raw = "${preset.name}|$customAccentHex|$gradientBubbles|$bubbleCornerDp|${chatFont.name}|$textScale|${chatPattern.name}"
        return "PRL-" + encodeBase64Url(raw.toByteArray(Charsets.UTF_8))
    }

    companion object {
        private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

        private fun encodeBase64Url(bytes: ByteArray): String {
            val out = StringBuilder((bytes.size * 4 + 2) / 3)
            var i = 0
            while (i < bytes.size) {
                val b0 = bytes[i].toInt() and 0xFF
                val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
                val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
                out.append(B64_ALPHABET[b0 shr 2])
                out.append(B64_ALPHABET[((b0 and 0x03) shl 4) or (b1 shr 4)])
                if (i + 1 < bytes.size) out.append(B64_ALPHABET[((b1 and 0x0F) shl 2) or (b2 shr 6)])
                if (i + 2 < bytes.size) out.append(B64_ALPHABET[b2 and 0x3F])
                i += 3
            }
            return out.toString()
        }

        private fun decodeBase64Url(str: String): ByteArray {
            val clean = str.trimEnd('=')
            val out = ArrayList<Byte>((clean.length * 3) / 4)
            var buf = 0
            var bits = 0
            for (ch in clean) {
                val valIdx = B64_ALPHABET.indexOf(ch)
                if (valIdx < 0) continue
                buf = (buf shl 6) or valIdx
                bits += 6
                if (bits >= 8) {
                    bits -= 8
                    out.add(((buf shr bits) and 0xFF).toByte())
                }
            }
            return out.toByteArray()
        }

        fun fromLookCode(code: String): AppearanceState? {
            return try {
                val cleaned = code.trim().removePrefix("PRL-")
                val decoded = String(decodeBase64Url(cleaned), Charsets.UTF_8)
                val parts = decoded.split("|")
                if (parts.size < 7) return null
                AppearanceState(
                    preset = ThemePresetId.valueOf(parts[0]),
                    customAccentHex = parts[1].toLong(),
                    gradientBubbles = parts[2].toBoolean(),
                    bubbleCornerDp = parts[3].toInt().coerceIn(8, 28),
                    chatFont = ChatFontOption.valueOf(parts[4]),
                    textScale = parts[5].toFloat().coerceIn(0.85f, 1.3f),
                    chatPattern = ChatPatternOption.valueOf(parts[6])
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class SecuritySettingsState(
    val appLockEnabled: Boolean = false,
    val appLockTimeoutSec: Int = 0, // 0 = Immediately, 60 = 1m, 300 = 5m
    val blockScreenshots: Boolean = false,
    val hiddenChatsPin: String = "",
    val lastUnlockedAtMs: Long = 0L
)

data class ScheduledMessageItem(
    val id: String,
    val chatId: String,
    val chatTitle: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val scheduledAt: Long
)

class AppPreferencesStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("pingroom_app_prefs", Context.MODE_PRIVATE)

    private val _appearance = MutableStateFlow(loadAppearance())
    val appearance: StateFlow<AppearanceState> = _appearance.asStateFlow()

    private val _security = MutableStateFlow(loadSecurity())
    val security: StateFlow<SecuritySettingsState> = _security.asStateFlow()

    private val _drafts = MutableStateFlow(loadDrafts())
    val drafts: StateFlow<Map<String, String>> = _drafts.asStateFlow()

    private val _scheduledMessages = MutableStateFlow(loadScheduled())
    val scheduledMessages: StateFlow<List<ScheduledMessageItem>> = _scheduledMessages.asStateFlow()

    private fun loadAppearance(): AppearanceState {
        val presetName = prefs.getString("theme_preset", ThemePresetId.OCEAN_TEAL.name)
        val preset = runCatching { ThemePresetId.valueOf(presetName ?: "") }
            .getOrDefault(ThemePresetId.OCEAN_TEAL)
        val font = runCatching { ChatFontOption.valueOf(prefs.getString("chat_font", "") ?: "") }
            .getOrDefault(ChatFontOption.DEFAULT)
        val pattern = runCatching { ChatPatternOption.valueOf(prefs.getString("chat_pattern", "") ?: "") }
            .getOrDefault(ChatPatternOption.NONE)
        val icon = runCatching { AppIconStyle.valueOf(prefs.getString("app_icon", "") ?: "") }
            .getOrDefault(AppIconStyle.DEFAULT)
        return AppearanceState(
            isDark = prefs.getBoolean("is_dark", true),
            preset = preset,
            customAccentHex = prefs.getLong("custom_accent_hex", preset.accentHex),
            gradientBubbles = prefs.getBoolean("gradient_bubbles", true),
            bubbleCornerDp = prefs.getInt("bubble_corner_dp", 18),
            chatFont = font,
            textScale = prefs.getFloat("text_scale", 1.0f),
            chatPattern = pattern,
            appIcon = icon
        )
    }

    fun updateAppearance(transform: (AppearanceState) -> AppearanceState) {
        val next = transform(_appearance.value)
        _appearance.value = next
        prefs.edit()
            .putBoolean("is_dark", next.isDark)
            .putString("theme_preset", next.preset.name)
            .putLong("custom_accent_hex", next.customAccentHex)
            .putBoolean("gradient_bubbles", next.gradientBubbles)
            .putInt("bubble_corner_dp", next.bubbleCornerDp)
            .putString("chat_font", next.chatFont.name)
            .putFloat("text_scale", next.textScale)
            .putString("chat_pattern", next.chatPattern.name)
            .putString("app_icon", next.appIcon.name)
            .apply()
    }

    private fun loadSecurity(): SecuritySettingsState {
        return SecuritySettingsState(
            appLockEnabled = prefs.getBoolean("app_lock_enabled", false),
            appLockTimeoutSec = prefs.getInt("app_lock_timeout_sec", 0),
            blockScreenshots = prefs.getBoolean("block_screenshots", false),
            hiddenChatsPin = prefs.getString("hidden_chats_pin", "") ?: ""
        )
    }

    fun updateSecurity(transform: (SecuritySettingsState) -> SecuritySettingsState) {
        val next = transform(_security.value)
        _security.value = next
        prefs.edit()
            .putBoolean("app_lock_enabled", next.appLockEnabled)
            .putInt("app_lock_timeout_sec", next.appLockTimeoutSec)
            .putBoolean("block_screenshots", next.blockScreenshots)
            .putString("hidden_chats_pin", next.hiddenChatsPin)
            .apply()
    }

    private fun loadDrafts(): Map<String, String> {
        val raw = prefs.getString("chat_drafts_json", "{}") ?: "{}"
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { k ->
                val v = obj.optString(k, "")
                if (v.isNotBlank()) map[k] = v
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveDraft(chatId: String, text: String) {
        val current = _drafts.value.toMutableMap()
        if (text.isBlank()) {
            current.remove(chatId)
        } else {
            current[chatId] = text
        }
        _drafts.value = current
        val obj = JSONObject()
        current.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("chat_drafts_json", obj.toString()).apply()
    }

    private fun loadScheduled(): List<ScheduledMessageItem> {
        val raw = prefs.getString("scheduled_messages_json", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                ScheduledMessageItem(
                    id = o.getString("id"),
                    chatId = o.getString("chatId"),
                    chatTitle = o.optString("chatTitle", "Chat"),
                    senderId = o.getString("senderId"),
                    senderName = o.optString("senderName"),
                    text = o.getString("text"),
                    scheduledAt = o.getLong("scheduledAt")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addScheduledMessage(item: ScheduledMessageItem) {
        val next = (_scheduledMessages.value + item).sortedBy { it.scheduledAt }
        saveScheduledList(next)
    }

    fun removeScheduledMessage(id: String) {
        val next = _scheduledMessages.value.filterNot { it.id == id }
        saveScheduledList(next)
    }

    private fun saveScheduledList(list: List<ScheduledMessageItem>) {
        _scheduledMessages.value = list
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("chatId", item.chatId)
                    put("chatTitle", item.chatTitle)
                    put("senderId", item.senderId)
                    put("senderName", item.senderName)
                    put("text", item.text)
                    put("scheduledAt", item.scheduledAt)
                }
            )
        }
        prefs.edit().putString("scheduled_messages_json", arr.toString()).apply()
    }

    companion object {
        @Volatile
        private var instance: AppPreferencesStore? = null

        fun get(context: Context): AppPreferencesStore {
            return instance ?: synchronized(this) {
                instance ?: AppPreferencesStore(context).also { instance = it }
            }
        }
    }
}
