package com.stremio.mobile.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import org.json.JSONObject

/**
 * The language of the screens. The texts are in the code in English, and `assets/i18n/<language>.json`
 * has what each one is in another language. Without a translation the English text stays.
 */
object AppLanguage {
    const val ENGLISH = "eng"

    /** The ones with a file, by the code that the settings use, with the language and region of dates. */
    private val locales = mapOf(
        ENGLISH to Locale.ENGLISH,
        "spa" to Locale("es"),
        "fre" to Locale.FRENCH,
        "ger" to Locale.GERMAN,
        "ita" to Locale.ITALIAN,
        "por" to Locale("pt", "PT"),
        "rus" to Locale("ru"),
        "zho" to Locale.SIMPLIFIED_CHINESE,
    )
    private const val CHOSEN = "language"

    var current by mutableStateOf(ENGLISH)
        private set

    // Read by whoever draws a text, so that a change shows at once.
    private var texts by mutableStateOf(emptyMap<String, String>())
    private var isChosen = false

    val locale: Locale get() = locales.getValue(current)

    private fun preferences(context: Context) = context.getSharedPreferences("interface", Context.MODE_PRIVATE)

    /** What was chosen on this device, or else the language of the device. */
    fun load(context: Context) {
        val chosen = preferences(context).getString(CHOSEN, null)
        isChosen = chosen != null
        use(context, chosen ?: ofDevice(Locale.getDefault().language))
    }

    fun choose(context: Context, language: String) {
        preferences(context).edit().putString(CHOSEN, language).apply()
        isChosen = true
        use(context, language)
    }

    /** The setting of the account, from before this choice was kept on the device. English was what it had by itself. */
    fun fromSettings(context: Context, language: String?) {
        if (!isChosen && language != null && language != ENGLISH && language in locales) choose(context, language)
    }

    internal fun ofDevice(language: String) =
        locales.entries.firstOrNull { it.value.language == language }?.key ?: ENGLISH

    private fun use(context: Context, language: String) {
        val known = language.takeIf { it in locales } ?: ENGLISH
        texts = if (known == ENGLISH) emptyMap() else runCatching {
            context.assets.open("i18n/$known.json").use { parse(it.reader().readText()) }
        }.getOrDefault(emptyMap())
        current = known
    }

    internal fun parse(json: String): Map<String, String> =
        JSONObject(json).let { all -> all.keys().asSequence().associateWith(all::getString) }

    internal fun of(english: String) = texts[english] ?: english
}

/** [english] in the language of the interface, with each `%s` replaced by the next of [values]. */
fun tr(english: String, vararg values: Any?): String = fill(AppLanguage.of(english), values)

internal fun fill(text: String, values: Array<out Any?>): String {
    if (values.isEmpty()) return text
    val parts = text.split("%s")
    return buildString {
        parts.forEachIndexed { index, part ->
            append(part)
            if (index < parts.lastIndex) append(values.getOrNull(index))
        }
    }
}
