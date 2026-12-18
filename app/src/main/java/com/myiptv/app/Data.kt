package com.myiptv.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Item(val name: String, val url: String, val logo: String, val group: String)

enum class Kind(val key: String, val title: String) {
    LIVE("live", "Live"), MOVIE("movies", "Movies"), SERIES("series", "Series")
}

class Pal(val name: String, bg: Long, bg2: Long, card: Long, accent: Long, text: Long) {
    val bg = Color(0xFF000000 or bg); val bg2 = Color(0xFF000000 or bg2)
    val card = Color(0xFF000000 or card); val accent = Color(0xFF000000 or accent)
    val text = Color(0xFF000000 or text)
}

// name, background top, background bottom, card, accent, text
val Pals = listOf(
    Pal("Star Red", 0x0A0612, 0x2A0A22, 0x7A1020, 0xE50914, 0xFFFFFF),
    Pal("Black", 0x0B0B0F, 0x15151C, 0x1E1E26, 0xFFFFFF, 0xFFFFFF),
    Pal("White", 0xF5F5F7, 0xFFFFFF, 0xFFFFFF, 0x111111, 0x111111),
    Pal("Red", 0x2A0508, 0x5A0A10, 0x7A1018, 0xFF3B30, 0xFFFFFF),
    Pal("Blue", 0x061431, 0x0B2A6B, 0x123A8F, 0x4D8DFF, 0xFFFFFF),
    Pal("Sky Blue", 0x0A3A5C, 0x1B8FD6, 0x2AA6EE, 0xFFFFFF, 0xFFFFFF),
    Pal("Black & White", 0x000000, 0xFFFFFF, 0x2B2B2B, 0xFFFFFF, 0xFFFFFF),
    Pal("Red & Black", 0x000000, 0x8B0000, 0x1A1A1A, 0xFF1E1E, 0xFFFFFF),
    Pal("Blue & White", 0x0D47A1, 0xFFFFFF, 0x1565C0, 0xFFFFFF, 0xFFFFFF),
    Pal("Black & Gold", 0x000000, 0x2B2100, 0x1C1700, 0xFFC107, 0xFFF3C4),
    Pal("Sky & Navy", 0x03122F, 0x29B6F6, 0x0B2559, 0x81D4FA, 0xFFFFFF),
    Pal("Purple & Pink", 0x2B0A4A, 0xE91E8C, 0x4A1580, 0xFF80D0, 0xFFFFFF),
    Pal("Green & Black", 0x000000, 0x0B5D1E, 0x0F1F13, 0x2ECC71, 0xFFFFFF),
    Pal("Orange & Black", 0x000000, 0x8A3B00, 0x1C1208, 0xFF9800, 0xFFFFFF),
)

object Store {
    private lateinit var ctx: Context
    private lateinit var sp: SharedPreferences
    fun init(c: Context) { ctx = c; sp = c.getSharedPreferences("prefs", 0) }
    private fun f(k: Kind) = File(ctx.filesDir, k.key + ".json")

    fun load(k: Kind): List<Item> {
        val file = f(k); if (!file.exists()) return emptyList()
        return try {
            val a = JSONArray(file.readText())
            List(a.length()) {
                val o = a.getJSONObject(it)
                Item(o.getString("n"), o.getString("u"), o.optString("l"), o.optString("g"))
            }
        } catch (e: Exception) { emptyList() }
    }

    fun add(k: Kind, items: List<Item>) {
        val a = JSONArray()
        (load(k) + items).forEach {
            a.put(JSONObject().put("n", it.name).put("u", it.url).put("l", it.logo).put("g", it.group))
        }
        f(k).writeText(a.toString())
    }

    fun clear(k: Kind) { f(k).delete() }

    var theme: Int
        get() = sp.getInt("theme", 0)
        set(v) { sp.edit().putInt("theme", v).apply() }
    var fit: Int // 0 = crop, 1 = fit (logos/posters)
        get() = sp.getInt("fit", 1)
        set(v) { sp.edit().putInt("fit", v).apply() }
    var exts: Set<String>
        get() = sp.getStringSet("exts", setOf("mp4", "mkv", "avi", "ts", "m3u8", "mov", "webm"))!!
        set(v) { sp.edit().putStringSet("exts", v).apply() }
}

private fun attr(l: String, k: String) = Regex("$k=\"([^\"]*)\"").find(l)?.groupValues?.get(1) ?: ""

fun parseM3u(text: String): List<Item> {
    val out = ArrayList<Item>()
    var name = ""; var logo = ""; var grp = ""
    for (raw in text.lineSequence()) {
        val l = raw.trim()
        if (l.startsWith("#EXTINF")) {
            name = l.substringAfterLast(",").trim()
            logo = attr(l, "tvg-logo"); grp = attr(l, "group-title")
        } else if (l.isNotEmpty() && !l.startsWith("#")) {
            out.add(Item(name.ifEmpty { l }, l, logo, grp)); name = ""; logo = ""; grp = ""
        }
    }
    return out
}

private val sportsRules = listOf(
    "beIN Sports" to listOf("bein"),
    "Arab Sports" to listOf("ssc ", "ssc|", "alkass", "al kass", "ad sport", "abu dhabi sport", "arryadia", "oman sport", "dubai sport", "sharjah sport", "الرياضية", "الكاس"),
    "Sports" to listOf("sport", "espn", "dazn", "eurosport", "nba", "nfl", "football")
)
private val langRules = listOf(
    "French" to listOf("fr|", "fr:", "fr -", "french", "france", "français", "francais"),
    "German" to listOf("de|", "de:", "de -", "german", "deutsch", "germany"),
    "Arabic" to listOf("ar|", "ar:", "ar -", "arab", "عرب", "mbc", "maghreb", "algeria", "tunisia", "morocc", "egypt", "saudi"),
    "English" to listOf("uk|", "us|", "en|", "english", "usa", "united kingdom"),
    "Spanish" to listOf("es|", "spanish", "espa"),
    "Turkish" to listOf("tr|", "turk"),
    "Italian" to listOf("it|", "italian", "italia"),
    "Kids" to listOf("kids", "cartoon", "enfant"),
    "News" to listOf("news", "info", "أخبار")
)
val CatOrder = listOf("beIN Sports", "Arab Sports", "Sports", "Arabic", "French", "German", "English", "Spanish", "Turkish", "Italian", "Kids", "News")

fun classify(k: Kind, i: Item): String {
    if (i.group == "Local") return "Local / Storage"
    if (k == Kind.LIVE) {
        val a = (i.group + " " + i.name).lowercase()
        sportsRules.forEach { (n, ks) -> if (ks.any { a.contains(it) }) return n }
    }
    val g = i.group.lowercase()
    langRules.forEach { (n, ks) -> if (ks.any { g.contains(it) }) return n }
    return i.group.ifBlank { "Other" }
}

val Flags = mapOf("French" to "🇫🇷", "German" to "🇩🇪", "English" to "🇬🇧", "Arabic" to "🌍", "Spanish" to "🇪🇸", "Turkish" to "🇹🇷",
    "Italian" to "🇮🇹", "beIN Sports" to "⚽", "Arab Sports" to "⚽", "Sports" to "🏆", "Kids" to "🧸", "News" to "📰", "Local / Storage" to "➕")
