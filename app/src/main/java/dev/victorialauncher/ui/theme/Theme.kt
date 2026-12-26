// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import java.io.File
import dev.victorialauncher.data.AppFont

fun AppFont.toFontFamily(): FontFamily = when (this) {
    AppFont.SYSTEM -> FontFamily.Default
    AppFont.SANS_SERIF -> FontFamily.SansSerif
    AppFont.SERIF -> FontFamily.Serif
    AppFont.MONOSPACE -> FontFamily.Monospace
    // Without the file this cannot be resolved here; callers that have it use fontFamilyOf.
    AppFont.CUSTOM -> FontFamily.Default
}

/**
 * The typeface to draw with, including one the user supplied.
 *
 * The file is loaded once per path rather than per text: Typeface.createFromFile parses the
 * whole font, and the app list asks for this on every row. A file that will not parse falls
 * back to the default rather than failing — a font picked months ago may since have gone.
 */
fun fontFamilyOf(font: AppFont, fontFile: String?): FontFamily {
    if (font != AppFont.CUSTOM) return font.toFontFamily()
    val path = fontFile ?: return FontFamily.Default
    return customFontCache.getOrPut(path) {
        runCatching { FontFamily(Typeface.createFromFile(File(path))) }.getOrDefault(FontFamily.Default)
    }
}

private val customFontCache = mutableMapOf<String, FontFamily>()

/** The same choice as a platform typeface, for the views a widget is drawn with. */
fun widgetTypeface(font: AppFont, fontFile: String?): Typeface = when (font) {
    AppFont.SYSTEM -> Typeface.DEFAULT
    AppFont.SANS_SERIF -> Typeface.SANS_SERIF
    AppFont.SERIF -> Typeface.SERIF
    AppFont.MONOSPACE -> Typeface.MONOSPACE
    AppFont.CUSTOM -> fontFile?.let { path ->
        customTypefaceCache.getOrPut(path) {
            runCatching { Typeface.createFromFile(File(path)) }.getOrDefault(Typeface.DEFAULT)
        }
    } ?: Typeface.DEFAULT
}

private val customTypefaceCache = mutableMapOf<String, Typeface>()

enum class ThemePreset { SYSTEM, OCEAN, FOREST, SUNSET, LAVENDER, MONOCHROME, AMOLED }

private fun presetColors(preset: ThemePreset, dark: Boolean): ColorScheme? = when (preset) {
    ThemePreset.SYSTEM -> null
    ThemePreset.OCEAN -> if (dark) darkColorScheme(
        primary = Color(0xFF7FD1E0), onPrimary = Color(0xFF00363F),
        primaryContainer = Color(0xFF164E63), onPrimaryContainer = Color(0xFFC7F3FF),
        secondary = Color(0xFF80CBC4), surface = Color(0xFF102A33), surfaceVariant = Color(0xFF1D3A44),
        onSurface = Color(0xFFE0F4F7), onSurfaceVariant = Color(0xFFB8D8DF),
    ) else lightColorScheme(
        primary = Color(0xFF00677F), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB8EAFF), onPrimaryContainer = Color(0xFF001F28),
        secondary = Color(0xFF4A626B), surface = Color(0xFFF0F8FA), surfaceVariant = Color(0xFFD5E6EB),
        onSurface = Color(0xFF17242A), onSurfaceVariant = Color(0xFF3F4F55),
    )
    ThemePreset.FOREST -> if (dark) darkColorScheme(
        primary = Color(0xFF9CD67F), onPrimary = Color(0xFF103600),
        primaryContainer = Color(0xFF2E4F1E), onPrimaryContainer = Color(0xFFD7F7C3),
        secondary = Color(0xFFB5CC9F), surface = Color(0xFF171E13), surfaceVariant = Color(0xFF2A3324),
        onSurface = Color(0xFFE2EBD8), onSurfaceVariant = Color(0xFFC2CDB6),
    ) else lightColorScheme(
        primary = Color(0xFF3B6E20), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFBCF09B), onPrimaryContainer = Color(0xFF0A2000),
        secondary = Color(0xFF55624B), surface = Color(0xFFF5FAEF), surfaceVariant = Color(0xFFDDE8D2),
        onSurface = Color(0xFF1A1F16), onSurfaceVariant = Color(0xFF43493D),
    )
    ThemePreset.SUNSET -> if (dark) darkColorScheme(
        primary = Color(0xFFFFB59B), onPrimary = Color(0xFF5A1B00),
        primaryContainer = Color(0xFF7A2F12), onPrimaryContainer = Color(0xFFFFDBCF),
        secondary = Color(0xFFE7BDB0), surface = Color(0xFF221510), surfaceVariant = Color(0xFF3A2720),
        onSurface = Color(0xFFFCE8E0), onSurfaceVariant = Color(0xFFE0C4B8),
    ) else lightColorScheme(
        primary = Color(0xFF9A4526), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDBCF), onPrimaryContainer = Color(0xFF3A0B00),
        secondary = Color(0xFF77574C), surface = Color(0xFFFFF8F6), surfaceVariant = Color(0xFFF5DED5),
        onSurface = Color(0xFF231915), onSurfaceVariant = Color(0xFF52433D),
    )
    ThemePreset.LAVENDER -> if (dark) darkColorScheme(
        primary = Color(0xFFD0BCFF), onPrimary = Color(0xFF381E72),
        primaryContainer = Color(0xFF4F378B), onPrimaryContainer = Color(0xFFEADDFF),
        secondary = Color(0xFFCCC2DC), surface = Color(0xFF1C1B20), surfaceVariant = Color(0xFF31303A),
        onSurface = Color(0xFFE8E1EC), onSurfaceVariant = Color(0xFFCBC4D0),
    ) else lightColorScheme(
        primary = Color(0xFF6750A4), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFEADDFF), onPrimaryContainer = Color(0xFF21005D),
        secondary = Color(0xFF625B71), surface = Color(0xFFFDF7FF), surfaceVariant = Color(0xFFE7E0EC),
        onSurface = Color(0xFF1D1B20), onSurfaceVariant = Color(0xFF49454F),
    )
    ThemePreset.MONOCHROME -> if (dark) darkColorScheme(
        primary = Color(0xFFD0D0D0), onPrimary = Color(0xFF1F1F1F),
        primaryContainer = Color(0xFF3A3A3A), onPrimaryContainer = Color(0xFFE8E8E8),
        secondary = Color(0xFFB8B8B8), surface = Color(0xFF181818), surfaceVariant = Color(0xFF2C2C2C),
        onSurface = Color(0xFFEAEAEA), onSurfaceVariant = Color(0xFFC5C5C5),
    ) else lightColorScheme(
        primary = Color(0xFF4A4A4A), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE2E2E2), onPrimaryContainer = Color(0xFF111111),
        secondary = Color(0xFF666666), surface = Color(0xFFF7F7F7), surfaceVariant = Color(0xFFE3E3E3),
        onSurface = Color(0xFF1B1B1B), onSurfaceVariant = Color(0xFF4B4B4B),
    )
    ThemePreset.AMOLED -> if (dark) darkColorScheme(
        primary = Color(0xFF9FD8FF), onPrimary = Color(0xFF00344F),
        primaryContainer = Color(0xFF0E3A55), onPrimaryContainer = Color(0xFFCFEBFF),
        secondary = Color(0xFF9CC7DF), surface = Color(0xFF000000), surfaceVariant = Color(0xFF121212),
        onSurface = Color(0xFFF2F2F2), onSurfaceVariant = Color(0xFFBDBDBD),
    ) else lightColorScheme(
        primary = Color(0xFF0061A4), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD0E4FF), onPrimaryContainer = Color(0xFF001D36),
        secondary = Color(0xFF535F70), surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFE7EEF5),
        onSurface = Color(0xFF171C1F), onSurfaceVariant = Color(0xFF41484D),
    )
}

/**
 * Menus and dialogs are drawn with the container roles, which a preset would otherwise leave at
 * Material's own purple-grays. They are stepped from surface to surfaceVariant; [flat] keeps
 * them on the surface itself, so that on AMOLED they are black too. The secondary container
 * (a slider's inactive track, a selected chip) is tinted with the preset's secondary colour, and
 * the outlines (switches, dividers, text fields) are stepped from its own text color.
 */
private fun ColorScheme.withContainers(flat: Boolean): ColorScheme {
    fun step(fraction: Float) = if (flat) surface else lerp(surface, surfaceVariant, fraction)
    return copy(
        surfaceContainerLowest = surface,
        surfaceContainerLow = step(0.25f),
        surfaceContainer = step(0.5f),
        surfaceContainerHigh = step(0.75f),
        surfaceContainerHighest = surfaceVariant,
        surfaceTint = if (flat) surface else surfaceTint,
        secondaryContainer = lerp(if (flat) surface else surfaceVariant, secondary, 0.35f),
        onSecondaryContainer = onSurface,
        outline = lerp(surface, onSurfaceVariant, 0.65f),
        outlineVariant = lerp(surface, onSurfaceVariant, 0.3f),
    )
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD1E0),
    onPrimary = Color(0xFF00363F),
    background = Color.Transparent,
    surface = Color(0xFF1B2733),
    onSurface = Color(0xFFE3E8EC),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF10707F),
    background = Color.Transparent,
    surface = Color(0xFFF3F6F8),
    onSurface = Color(0xFF1B2733),
)

/**
 * Corners, so a menu is as round as the things it opens over.
 *
 * Material gives a menu its extraSmall shape, which is 4dp — against rows and cards drawn here
 * at 18 to 22dp it read as a different app's menu. Everything the app draws by hand sits in
 * that range, so the scale is set to meet it rather than each menu being told separately.
 */
private val VictoriaShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(20.dp),
)

@Composable
fun VictoriaTheme(
    font: AppFont = AppFont.SYSTEM,
    fontFile: String? = null,
    preset: ThemePreset = ThemePreset.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = isSystemInDarkTheme()
    val context = LocalContext.current
    // On Android 12+, use the system's Material You palette (derived from the user's
    // wallpaper) so Settings/dialogs feel like stock Android instead of a bespoke skin;
    // background stays transparent regardless, since the home screen relies on it to let
    // the real wallpaper show through.
    val presetScheme = presetColors(preset, darkTheme)
        ?.withContainers(flat = preset == ThemePreset.AMOLED && darkTheme)
    val baseColors = presetScheme ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) DarkColors else LightColors
    }
    val colors = baseColors.copy(background = Color.Transparent)
    val baseTypography = MaterialTheme.typography
    val fontFamily = fontFamilyOf(font, fontFile)
    val typography = baseTypography.copy(
        bodyLarge = baseTypography.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = baseTypography.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = baseTypography.bodySmall.copy(fontFamily = fontFamily),
        titleLarge = baseTypography.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = baseTypography.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = baseTypography.titleSmall.copy(fontFamily = fontFamily),
        labelLarge = baseTypography.labelLarge.copy(fontFamily = fontFamily),
    )
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = VictoriaShapes,
        content = content,
    )
}

/**
 * The shadow to put behind the launcher's own text, or null for none.
 *
 * Only behind light text: a shadow under dark text on a pale wallpaper muddies the letters
 * instead of separating them. The setting asks for contrast, and this is where it is decided
 * whether a shadow would actually gain any.
 */
@Composable
internal fun launcherTextShadow(enabled: Boolean, textColor: Color, strength: Int = DEFAULT_SHADOW_STRENGTH): Shadow? {
    if (!enabled) return null
    if (textColor.luminance() < 0.5f) return null
    // One number moving darkness and spread together. Five is what it always was, so the
    // default reads exactly as before; either side of it is darker and wider, or lighter and
    // tighter, which is the one thing anyone adjusting it is after.
    val k = strength.coerceIn(SHADOW_STRENGTH_RANGE) / DEFAULT_SHADOW_STRENGTH.toFloat()
    return Shadow(
        color = Color.Black.copy(alpha = (0.55f * k).coerceIn(0.1f, 0.95f)),
        offset = Offset(0f, 1f),
        blurRadius = 4f * k,
    )
}

const val DEFAULT_SHADOW_STRENGTH = 5
val SHADOW_STRENGTH_RANGE = 1..10
