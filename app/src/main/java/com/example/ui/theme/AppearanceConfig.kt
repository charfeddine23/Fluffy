package com.example.ui.theme

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ThemeModeOption(val id: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light"),
    AMOLED("amoled");

    companion object {
        fun fromId(id: String?): ThemeModeOption =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class GlassIntensity(
    val id: String,
    val darkSurfaceAlpha: Float,
    val lightSurfaceAlpha: Float,
    val solidSurfaceAlphaDark: Float,
    val solidSurfaceAlphaLight: Float,
    val borderAlphaMultiplier: Float,
    val highlightAlphaMultiplier: Float
) {
    SUBTLE(
        id = "subtle",
        darkSurfaceAlpha = 0.36f,
        lightSurfaceAlpha = 0.62f,
        solidSurfaceAlphaDark = 0.72f,
        solidSurfaceAlphaLight = 0.82f,
        borderAlphaMultiplier = 0.70f,
        highlightAlphaMultiplier = 0.65f
    ),
    BALANCED(
        id = "balanced",
        darkSurfaceAlpha = 0.56f,
        lightSurfaceAlpha = 0.80f,
        solidSurfaceAlphaDark = 0.88f,
        solidSurfaceAlphaLight = 0.94f,
        borderAlphaMultiplier = 1.0f,
        highlightAlphaMultiplier = 1.0f
    ),
    RICH(
        id = "rich",
        darkSurfaceAlpha = 0.78f,
        lightSurfaceAlpha = 0.92f,
        solidSurfaceAlphaDark = 0.96f,
        solidSurfaceAlphaLight = 0.98f,
        borderAlphaMultiplier = 1.20f,
        highlightAlphaMultiplier = 1.22f
    ),
    CLEAR(
        id = "clear",
        darkSurfaceAlpha = 0.20f,
        lightSurfaceAlpha = 0.42f,
        solidSurfaceAlphaDark = 0.46f,
        solidSurfaceAlphaLight = 0.60f,
        borderAlphaMultiplier = 1.15f,
        highlightAlphaMultiplier = 1.30f
    );

    companion object {
        fun fromId(id: String?): GlassIntensity =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class CardCornerStyle(
    val id: String,
    val cardRadiusDp: Float,
    val compactRadiusDp: Float,
    val innerMediaRadiusDp: Float
) {
    SHARP("sharp", 12f, 10f, 8f),
    BALANCED("balanced", 22f, 16f, 14f),
    SOFT("soft", 30f, 22f, 20f);

    val cardRadius: Dp get() = cardRadiusDp.dp
    val compactRadius: Dp get() = compactRadiusDp.dp
    val innerMediaRadius: Dp get() = innerMediaRadiusDp.dp

    companion object {
        fun fromId(id: String?): CardCornerStyle =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class BackdropOrbMode(val id: String) {
    STATIC("static"),
    BREATHING("breathing"),
    HIDDEN("hidden");

    companion object {
        fun fromId(id: String?): BackdropOrbMode =
            entries.firstOrNull { it.id == id } ?: STATIC
    }
}

enum class CardPreviewDensity(
    val id: String,
    val maxBodyLines: Int
) {
    TITLE_ONLY("title_only", 0),
    COMPACT("compact", 2),
    STANDARD("standard", 5),
    EXPANDED("expanded", 8);

    companion object {
        fun fromId(id: String?): CardPreviewDensity =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

@Immutable
data class LiquidGlassLabConfig(
    val enabled: Boolean = false,
    val cornerRadiusDp: Float = 24f,
    val blurIntensity: Float = 20f,
    val refractionStrength: Float = 0.24f,
    val specularRim: Float = 0.45f,
    val tintScrim: Float = 0.16f,
    val accentGlow: Float = 0.22f,
    val edgeFalloff: Float = 0.28f,
    val lensZoom: Float = 1.04f,
    val refractionCurve: Float = 2.2f,
    val chromaticDispersion: Float = 0.08f
)

@Immutable
data class AppearanceConfig(
    val themeMode: ThemeModeOption = ThemeModeOption.DARK,
    val appFontScale: Float = 1.0f,
    val lineHeightMultiplier: Float = 1.0f,
    val glassIntensity: GlassIntensity = GlassIntensity.BALANCED,
    val cardCornerStyle: CardCornerStyle = CardCornerStyle.BALANCED,
    val backdropOrbMode: BackdropOrbMode = BackdropOrbMode.STATIC,
    val customWallpaperPath: String = "",
    val wallpaperDimAlpha: Float = 0.45f,
    val wallpaperBlurEnabled: Boolean = true,
    val cardPreviewDensity: CardPreviewDensity = CardPreviewDensity.STANDARD,
    val cardShowImagePreview: Boolean = true,
    val cardShowChecklistPreview: Boolean = true,
    val cardShowDateFooter: Boolean = true,
    val useDynamicColor: Boolean = false,
    val customAccentArgb: Long = 0L,
    val reduceMotionEnabled: Boolean = false,
    val liquidGlassLab: LiquidGlassLabConfig = LiquidGlassLabConfig()
)

val LocalAppearanceConfig = staticCompositionLocalOf { AppearanceConfig() }

data class CuratedAccentSwatch(
    val argb: Long,
    val labelAr: String,
    val labelEn: String
)

object AppearanceCatalog {
    val accentSwatches: List<CuratedAccentSwatch> = listOf(
        CuratedAccentSwatch(0xFF38BDF8L, "سماوي", "Sky"),
        CuratedAccentSwatch(0xFF6366F1L, "نيلي", "Indigo"),
        CuratedAccentSwatch(0xFFA855F7L, "أرجواني", "Violet"),
        CuratedAccentSwatch(0xFFEC4899L, "وردي", "Rose"),
        CuratedAccentSwatch(0xFF10B981L, "زمردي", "Emerald"),
        CuratedAccentSwatch(0xFFF59E0BL, "كهرماني", "Amber"),
        CuratedAccentSwatch(0xFFEF4444L, "مرجاني", "Coral"),
        CuratedAccentSwatch(0xFF14B8A6L, "فيروزي", "Teal")
    )

    fun resolveEffectiveTheme(
        context: Context,
        selectedThemeId: String,
        themeMode: ThemeModeOption,
        systemDark: Boolean,
        useDynamicColor: Boolean,
        customAccentArgb: Long
    ): AppThemePreset {
        val effectiveDark = when (themeMode) {
            ThemeModeOption.SYSTEM -> systemDark
            ThemeModeOption.DARK, ThemeModeOption.AMOLED -> true
            ThemeModeOption.LIGHT -> false
        }

        val currentStored = AppThemeRegistry.findById(selectedThemeId)
        val basePreset = when {
            currentStored != null && currentStored.isDark == effectiveDark -> currentStored
            currentStored != null && currentStored.pairedThemeId != null ->
                AppThemeRegistry.findById(currentStored.pairedThemeId)
                    ?: if (effectiveDark) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight
            else -> if (effectiveDark) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight
        }

        val dynamicApplied = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = if (effectiveDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            basePreset.copy(
                primary = scheme.primary,
                secondary = scheme.secondary,
                tertiary = scheme.tertiary,
                background = if (effectiveDark) {
                    lerp(basePreset.background, scheme.background, 0.55f)
                } else {
                    lerp(basePreset.background, scheme.background, 0.65f)
                },
                surface = if (effectiveDark) {
                    lerp(basePreset.surface, scheme.surface, 0.55f)
                } else {
                    lerp(basePreset.surface, scheme.surface, 0.65f)
                },
                surfaceVariant = lerp(basePreset.surfaceVariant, scheme.surfaceVariant, 0.55f),
                orb1 = scheme.primary.copy(alpha = basePreset.orb1.alpha),
                orb2 = scheme.secondary.copy(alpha = basePreset.orb2.alpha),
                orb3 = scheme.tertiary.copy(alpha = basePreset.orb3.alpha)
            )
        } else {
            basePreset
        }

        val amoledApplied = if (themeMode == ThemeModeOption.AMOLED) {
            dynamicApplied.copy(
                isDark = true,
                background = Color(0xFF000000),
                surface = Color(0xFF0A0A10),
                surfaceVariant = Color(0xFF14141E),
                orb1 = dynamicApplied.orb1.copy(alpha = (dynamicApplied.orb1.alpha * 0.58f).coerceAtLeast(0.08f)),
                orb2 = dynamicApplied.orb2.copy(alpha = (dynamicApplied.orb2.alpha * 0.52f).coerceAtLeast(0.07f)),
                orb3 = dynamicApplied.orb3.copy(alpha = (dynamicApplied.orb3.alpha * 0.45f).coerceAtLeast(0.06f))
            )
        } else {
            dynamicApplied
        }

        return if (customAccentArgb != 0L) {
            val accent = Color(customAccentArgb.toInt())
            val secondaryMix = lerp(accent, amoledApplied.secondary, 0.35f)
            amoledApplied.copy(
                primary = accent,
                secondary = secondaryMix,
                orb1 = accent.copy(alpha = amoledApplied.orb1.alpha)
            )
        } else {
            amoledApplied
        }
    }

    fun supportsDynamicColor(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun colorToArgbLong(color: Color): Long = color.toArgb().toLong() and 0xFFFFFFFFL
}

object AppWallpaperStorageManager {
    private const val WALLPAPER_DIR = "fluffy_persistent_store/wallpaper"
    private const val WALLPAPER_FILENAME = "custom_backdrop.jpg"

    fun wallpaperFile(context: Context): File {
        val dir = File(context.applicationContext.filesDir, WALLPAPER_DIR).apply {
            if (!exists()) mkdirs()
        }
        return File(dir, WALLPAPER_FILENAME)
    }

    suspend fun saveWallpaperFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val destFile = wallpaperFile(appContext)
        val partFile = File(destFile.parentFile, "$WALLPAPER_FILENAME.part")
        try {
            val bytesCopied = appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        total += read
                    }
                    output.fd.sync()
                    total
                }
            } ?: 0L
            if (bytesCopied <= 0L || !partFile.exists()) {
                partFile.delete()
                return@withContext null
            }
            if (!partFile.renameTo(destFile)) {
                partFile.copyTo(destFile, overwrite = true)
                partFile.delete()
            }
            destFile.absolutePath.takeIf { destFile.exists() && destFile.length() > 0L }
        } catch (_: Exception) {
            partFile.delete()
            null
        }
    }

    fun clearWallpaper(context: Context) {
        runCatching {
            val file = wallpaperFile(context)
            if (file.exists()) file.delete()
        }
    }
}
