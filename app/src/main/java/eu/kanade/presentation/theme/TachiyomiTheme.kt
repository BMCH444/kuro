package eu.kanade.presentation.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.ui.model.AppFont
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.colorscheme.BaseColorScheme
import eu.kanade.presentation.theme.colorscheme.CatppuccinColorScheme
import eu.kanade.presentation.theme.colorscheme.CrimsonColorScheme
import eu.kanade.presentation.theme.colorscheme.GreenAppleColorScheme
import eu.kanade.presentation.theme.colorscheme.KuroColorScheme
import eu.kanade.presentation.theme.colorscheme.LavenderColorScheme
import eu.kanade.presentation.theme.colorscheme.MidnightDuskColorScheme
import eu.kanade.presentation.theme.colorscheme.MonetColorScheme
import eu.kanade.presentation.theme.colorscheme.MonetCompatColorScheme
import eu.kanade.presentation.theme.colorscheme.MonochromeColorScheme
import eu.kanade.presentation.theme.colorscheme.NordColorScheme
import eu.kanade.presentation.theme.colorscheme.SakuraColorScheme
import eu.kanade.presentation.theme.colorscheme.StrawberryColorScheme
import eu.kanade.presentation.theme.colorscheme.SumiColorScheme
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import eu.kanade.presentation.theme.colorscheme.TakoColorScheme
import eu.kanade.presentation.theme.colorscheme.TealTurqoiseColorScheme
import eu.kanade.presentation.theme.colorscheme.TidalWaveColorScheme
import eu.kanade.presentation.theme.colorscheme.TokyoNightColorScheme
import eu.kanade.presentation.theme.colorscheme.YinYangColorScheme
import eu.kanade.presentation.theme.colorscheme.YotsubaColorScheme
import mihon.app.di.appGraph
import tachiyomi.presentation.core.util.collectAsState

val LocalKuroCinematicUi = compositionLocalOf { true }
val LocalKuroMotionEnabled = compositionLocalOf { true }

@Composable
fun TachiyomiTheme(
    appTheme: AppTheme? = null,
    amoled: Boolean? = null,
    customSeedColor: Int? = null,
    appFont: AppFont? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val uiPreferences = remember { context.appGraph.uiPreferences }
    val selectedTheme by uiPreferences.appTheme.collectAsState()
    val selectedAmoled by uiPreferences.themeDarkAmoled.collectAsState()
    val selectedCustomColor by uiPreferences.customThemeColor.collectAsState()
    val selectedFont by uiPreferences.appFont.collectAsState()
    val selectedCinematicUi by uiPreferences.kuroCinematicUiEnabled.collectAsState()
    val selectedMotion by uiPreferences.kuroMotionEnabled.collectAsState()
    BaseTachiyomiTheme(
        appTheme = appTheme ?: selectedTheme,
        isAmoled = amoled ?: selectedAmoled,
        customSeedColor = customSeedColor ?: selectedCustomColor,
        appFont = appFont ?: selectedFont,
        kuroCinematicUi = selectedCinematicUi,
        kuroMotion = selectedMotion,
        content = content,
    )
}

@Composable
fun TachiyomiPreviewTheme(
    appTheme: AppTheme = AppTheme.KURO,
    isAmoled: Boolean = false,
    customSeedColor: Int = 0xFFA855F7.toInt(),
    appFont: AppFont = AppFont.DEFAULT,
    kuroCinematicUi: Boolean = true,
    kuroMotion: Boolean = true,
    content: @Composable () -> Unit,
) = BaseTachiyomiTheme(appTheme, isAmoled, customSeedColor, appFont, kuroCinematicUi, kuroMotion, content)

@Composable
private fun BaseTachiyomiTheme(
    appTheme: AppTheme,
    isAmoled: Boolean,
    customSeedColor: Int,
    appFont: AppFont,
    kuroCinematicUi: Boolean,
    kuroMotion: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val colorScheme = remember(appTheme, isDark, isAmoled, customSeedColor) {
        getThemeColorScheme(
            context = context,
            appTheme = appTheme,
            isDark = isDark,
            isAmoled = isAmoled,
            customSeedColor = customSeedColor,
        )
    }
    val typography = remember(appFont) { kuroTypography(appFont) }
    CompositionLocalProvider(
        LocalKuroCinematicUi provides kuroCinematicUi,
        LocalKuroMotionEnabled provides kuroMotion,
    ) {
        if (typography != null) {
            MaterialExpressiveTheme(
                colorScheme = colorScheme,
                typography = typography,
                content = content,
            )
        } else {
            MaterialExpressiveTheme(
                colorScheme = colorScheme,
                content = content,
            )
        }
    }
}

private fun getThemeColorScheme(
    context: Context,
    appTheme: AppTheme,
    isDark: Boolean,
    isAmoled: Boolean,
    customSeedColor: Int,
): ColorScheme {
    val colorScheme = when (appTheme) {
        AppTheme.MONET -> MonetColorScheme(context)
        AppTheme.CUSTOM -> MonetCompatColorScheme(Color(customSeedColor))
        else -> colorSchemes.getOrDefault(appTheme, KuroColorScheme)
    }
    return colorScheme.getColorScheme(
        isDark = isDark,
        isAmoled = isAmoled,
        overrideDarkSurfaceContainers = appTheme != AppTheme.MONET,
    )
}

private val colorSchemes: Map<AppTheme, BaseColorScheme> = mapOf(
    AppTheme.KURO to KuroColorScheme,
    AppTheme.SAKURA to SakuraColorScheme,
    AppTheme.CRIMSON to CrimsonColorScheme,
    AppTheme.SUMI to SumiColorScheme,
    AppTheme.DEFAULT to TachiyomiColorScheme,
    AppTheme.CATPPUCCIN to CatppuccinColorScheme,
    AppTheme.TOKYONIGHT to TokyoNightColorScheme,
    AppTheme.GREEN_APPLE to GreenAppleColorScheme,
    AppTheme.LAVENDER to LavenderColorScheme,
    AppTheme.MIDNIGHT_DUSK to MidnightDuskColorScheme,
    AppTheme.MONOCHROME to MonochromeColorScheme,
    AppTheme.NORD to NordColorScheme,
    AppTheme.STRAWBERRY_DAIQUIRI to StrawberryColorScheme,
    AppTheme.TAKO to TakoColorScheme,
    AppTheme.TEALTURQUOISE to TealTurqoiseColorScheme,
    AppTheme.TIDAL_WAVE to TidalWaveColorScheme,
    AppTheme.YINYANG to YinYangColorScheme,
    AppTheme.YOTSUBA to YotsubaColorScheme,
)
