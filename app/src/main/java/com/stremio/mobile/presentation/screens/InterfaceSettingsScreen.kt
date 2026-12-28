package com.stremio.mobile.presentation.screens

import com.stremio.mobile.core.AppLanguage
import com.stremio.mobile.core.tr
import androidx.compose.runtime.remember
import com.stremio.mobile.core.isTelevision
import com.stremio.mobile.data.model.GlobalUiStyle
import androidx.compose.ui.platform.LocalContext
import com.stremio.mobile.core.theme.AppThemes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stremio.mobile.core.theme.AppFont
import com.stremio.mobile.core.theme.MutedText

@Composable
fun InterfaceSettingsScreen(
    settings: com.stremio.core.types.profile.Profile.Settings?,
    globalUiStyle: String,
    glassEffectsMode: String,
    globalGlassAlpha: Float,
    adaptiveGlassContrast: Boolean,
    glassHapticsEnabled: Boolean,
    hapticsIntensity: String,
    selectedFont: AppFont,
    onUpdateSettings: (com.stremio.core.types.profile.Profile.Settings) -> Unit,
    onSetGlobalUiStyle: (String) -> Unit,
    onSetGlassEffectsMode: (String) -> Unit,
    onSetGlobalGlassAlpha: (Float) -> Unit,
    onSetAdaptiveGlassContrastEnabled: (Boolean) -> Unit,
    onSetGlassHapticsEnabled: (Boolean) -> Unit,
    onSetHapticsIntensity: (String) -> Unit,
    onSetSelectedFont: (AppFont) -> Unit,
    onNavigateToLiquidGlassLab: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val context = LocalContext.current
        SettingsHeader(title = tr("Interface Settings"), onBack = onBack)


        if (settings != null) {
            val languages = listOf(
                "eng" to tr("English"),
                "spa" to tr("Spanish"),
                "fre" to tr("French"),
                "ger" to tr("German"),
                "ita" to tr("Italian"),
                "por" to tr("Portuguese"),
                "rus" to tr("Russian"),
                "zho" to tr("Chinese")
            )
            val isTelevision = remember(context) { context.isTelevision() }
            val uiStyles = remember(isTelevision) { GlobalUiStyle.options(isTelevision) }.map { (style, label) -> style to tr(label) }
            val glassEffects = listOf(
                "balanced" to tr("Balanced"),
                "full" to tr("Full Blur"),
                "static" to tr("Performance"),
            )
            val intensities = listOf(
                "Light" to tr("Light"),
                "Medium" to tr("Medium"),
                "Heavy" to tr("Heavy"),
            )

            Text(
                text = tr("APPEARANCE"),
                color = MutedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )

            SettingsDropdownRow(
                title = tr("Theme"),
                selectedValue = AppThemes.current.id,
                options = AppThemes.ALL.map { it.id to it.name },
                onSelect = { AppThemes.select(context, it) },
                description = tr("The same themes as the web player and the Windows app")
            )

            SettingsDropdownRow(
                title = tr("Global UI Style"),
                selectedValue = globalUiStyle,
                options = uiStyles,
                onSelect = onSetGlobalUiStyle,
                description = if (isTelevision) tr("Large focus and every screen within reach of the remote control") else null,
            )

            val fonts = AppFont.entries.map { it to it.displayName }
            SettingsDropdownRow(
                title = tr("App Typography"),
                selectedValue = selectedFont,
                options = fonts,
                onSelect = onSetSelectedFont,
                description = tr("Choose the default system font for the application")
            )

            SettingsDropdownRow(
                title = tr("Glass Effects"),
                selectedValue = glassEffectsMode,
                options = glassEffects,
                onSelect = onSetGlassEffectsMode,
                description = tr("Controls Liquid Glass performance and blur usage")
            )

            SettingsSliderRow(
                title = tr("Glass Transparency"),
                value = globalGlassAlpha,
                onValueChange = onSetGlobalGlassAlpha,
                valueRange = 0f..0.6f,
                description = tr("Adjust opacity of Liquid Glass surfaces")
            )

            SettingsToggleRow(
                title = tr("Adaptive Glass Contrast"),
                checked = adaptiveGlassContrast,
                onCheckedChange = onSetAdaptiveGlassContrastEnabled,
                description = tr("Boosts tint, borders, and shadows over bright or busy content")
            )

            SettingsToggleRow(
                title = tr("Haptic Feedback"),
                checked = glassHapticsEnabled,
                onCheckedChange = onSetGlassHapticsEnabled,
                description = tr("Enable tactile ticks on interactions")
            )

            if (glassHapticsEnabled) {
                SettingsDropdownRow(
                    title = tr("Haptic Intensity"),
                    selectedValue = hapticsIntensity,
                    options = intensities,
                    onSelect = onSetHapticsIntensity
                )
            }

            SettingsClickRow(
                title = tr("Liquid Glass Lab"),
                onClick = onNavigateToLiquidGlassLab,
                description = tr("Fine-tune blur, refraction, highlights, and custom values")
            )

            Text(
                text = tr("INTERFACE"),
                color = MutedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )

            SettingsDropdownRow(
                title = tr("Interface Language"),
                selectedValue = AppLanguage.current,
                options = languages,
                onSelect = {
                    AppLanguage.choose(context, it)
                    onUpdateSettings(settings.copy(interfaceLanguage = it))
                },
                description = tr("Choose language for menus and catalogs")
            )

            SettingsToggleRow(
                title = tr("Hide Spoilers"),
                checked = settings.hideSpoilers,
                onCheckedChange = { onUpdateSettings(settings.copy(hideSpoilers = it)) },
                description = tr("Blur unwatched movies and series episode posters")
            )

            SettingsToggleRow(
                title = tr("Gamepad Support"),
                checked = settings.gamepadSupport,
                onCheckedChange = { onUpdateSettings(settings.copy(gamepadSupport = it)) },
                description = tr("Enable remote control and gamepad navigation support")
            )
        }
    }
}
