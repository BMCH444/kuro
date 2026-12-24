package eu.kanade.presentation.kuro

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.kuro.KuroCoverColorExtractor
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.TachiyomiTheme
import mihon.app.di.appGraph
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.presentation.core.util.collectAsState

/** Colours [content] from [cover]. A theme the user picked wins over the cover. */
@Composable
fun KuroCoverTheme(
    cover: MangaCover,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val uiPreferences = remember { context.appGraph.uiPreferences }
    val coverColorsEnabled by uiPreferences.kuroDynamicCoverTheme.collectAsState()
    val appTheme by uiPreferences.appTheme.collectAsState()
    val usesCoverColors = coverColorsEnabled && appTheme == AppTheme.KURO

    var accentColor by remember(cover.mangaId) {
        mutableStateOf(KuroCoverColorExtractor.getCachedAccentColor(cover))
    }
    LaunchedEffect(cover) {
        accentColor = KuroCoverColorExtractor.extractCoverAccentColor(context, cover)
    }

    TachiyomiTheme(
        appTheme = AppTheme.CUSTOM.takeIf { usesCoverColors && accentColor != null },
        customSeedColor = accentColor.takeIf { usesCoverColors },
        content = content,
    )
}
