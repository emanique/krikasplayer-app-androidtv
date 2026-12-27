package com.stremio.mobile.core.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

data class AppThemeColors(
    val id: String,
    val name: String,
    val accent: Color,
    val background: Color,
    val backgroundSecondary: Color,
    val card: Color,
    val border: Color,
    val text: Color,
) {
    val isLight: Boolean get() = background.luminance() > 0.4f
}

/**
 * Theme list shared with the Windows app and the web player: same ids, names, order and colours.
 * An id that is no longer in the list gives the first one.
 * The choice is kept on this device, outside the session preferences that a logout clears.
 */
object AppThemes {
    val ALL = listOf(
        AppThemeColors("krikas", "KriKas", Color(0xFFFF801A), Color(0xFF17121C), Color(0xFF3A201E), Color(0xFF261D27), Color(0xFF40353B), Color(0xFFFFF4E6)),
        AppThemeColors("blueberry", "Blue Hour", Color(0xFF7AA8FF), Color(0xFF101626), Color(0xFF1F2F54), Color(0xFF182138), Color(0xFF2C3650), Color(0xFFECF2FF)),
        AppThemeColors("night", "Harbour Night", Color(0xFFE2B268), Color(0xFF111316), Color(0xFF262A30), Color(0xFF1C1F24), Color(0xFF34373D), Color(0xFFEEF0F2)),
        AppThemeColors("ocean", "Open Sea", Color(0xFF54D6C8), Color(0xFF061C24), Color(0xFF0A4854), Color(0xFF0A2C36), Color(0xFF1E444C), Color(0xFFE6F8F8)),
        AppThemeColors("lime", "Seaweed", Color(0xFFBCDE5C), Color(0xFF111910), Color(0xFF2C421E), Color(0xFF1B2718), Color(0xFF32402B), Color(0xFFF1F7E6)),
        AppThemeColors("vulcano", "Ember", Color(0xFFFF6842), Color(0xFF1C0C0C), Color(0xFF581814), Color(0xFF2E1413), Color(0xFF472A27), Color(0xFFFFEEE6)),
        AppThemeColors("paper", "Dry Sand", Color(0xFFCE5212), Color(0xFFFAF3E8), Color(0xFFF0E0C8), Color(0xFFFFFBF4), Color(0xFFEBE4DA), Color(0xFF30221C)),
        AppThemeColors("dracula", "Dracula Dark", Color(0xFFBD93F9), Color(0xFF282A36), Color(0xFF44475A), Color(0xFF21222C), Color(0xFF3B3C44), Color(0xFFF8F8F2)),
        AppThemeColors("nord", "Nordic Frost (Nord)", Color(0xFF88C0D0), Color(0xFF2E3440), Color(0xFF3B4252), Color(0xFF434C5E), Color(0xFF576070), Color(0xFFECEFF4)),
        AppThemeColors("catppuccin", "Catppuccin Mocha", Color(0xFFCBA6F7), Color(0xFF1E1E2E), Color(0xFF181825), Color(0xFF313244), Color(0xFF444659), Color(0xFFCDD6F4)),
        AppThemeColors("tokyo-night", "Tokyo Night", Color(0xFF7AA2F7), Color(0xFF1A1B26), Color(0xFF24283B), Color(0xFF1F2335), Color(0xFF32374C), Color(0xFFC0CAF5)),
        AppThemeColors("cyberpunk", "Cyberpunk Neon", Color(0xFFFF007F), Color(0xFF0D0221), Color(0xFF02010A), Color(0xFF190A38), Color(0xFF16264B), Color(0xFF00F5D4)),
        AppThemeColors("rose-pine", "Rose Pine Moon", Color(0xFFEA9A97), Color(0xFF232136), Color(0xFF2A273F), Color(0xFF393552), Color(0xFF4D4965), Color(0xFFE0DEF4)),
        AppThemeColors("gruvbox", "Gruvbox Dark", Color(0xFFFE8019), Color(0xFF1D2021), Color(0xFF282828), Color(0xFF3C3836), Color(0xFF514C45), Color(0xFFEBDBB2)),
        AppThemeColors("midnight-blue", "Midnight Blue Studio", Color(0xFF3B82F6), Color(0xFF0B132B), Color(0xFF1C2541), Color(0xFF111B36), Color(0xFF2E364E), Color(0xFFFFFFFF)),
        AppThemeColors("emerald", "Emerald Cyber", Color(0xFF10B981), Color(0xFF064E3B), Color(0xFF047857), Color(0xFF065F46), Color(0xFF24725C), Color(0xFFFFFFFF)),
        AppThemeColors("sunset-crimson", "Sunset Crimson", Color(0xFFF43F5E), Color(0xFF4C0519), Color(0xFF881337), Color(0xFF9F1239), Color(0xFFAB2E51), Color(0xFFFFFFFF)),
        AppThemeColors("snow", "Snow Light Mode", Color(0xFF6366F1), Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFFFFFFF), Color(0xFFE2E3E5), Color(0xFF0F172A)),
        AppThemeColors("cream-coral", "Cream & Coral Warm", Color(0xFFF97316), Color(0xFFFAFAF9), Color(0xFFF5F5F4), Color(0xFFFFFFFF), Color(0xFFE4E3E3), Color(0xFF1C1917)),
        AppThemeColors("oled", "OLED Pitch Black", Color(0xFFA855F7), Color(0xFF000000), Color(0xFF121212), Color(0xFF181818), Color(0xFF343434), Color(0xFFFFFFFF)),
    )

    private const val PREFERENCES = "interface_theme"
    private const val KEY = "id"

    /** Read by the colours in Colors.kt, so a change recomposes everything that uses them. */
    var current: AppThemeColors by mutableStateOf(ALL.first())
        private set

    fun byId(id: String?): AppThemeColors = ALL.firstOrNull { it.id == id } ?: ALL.first()

    fun load(context: Context) {
        current = byId(preferences(context).getString(KEY, null))
    }

    fun select(context: Context, id: String) {
        current = byId(id)
        preferences(context).edit().putString(KEY, current.id).apply()
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
}
