package tachiyomi.presentation.widget

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.CircularProgressIndicator
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import coil3.annotation.ExperimentalCoilApi
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import coil3.transform.RoundedCornersTransformation
import dev.zacsweers.metro.HasMemberInjections
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import mihon.core.metro.metroGraph
import mihon.presentation.widget.di.PresentationWidgetGraph
import tachiyomi.core.common.Constants
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.widget.components.LockedWidget
import tachiyomi.presentation.widget.components.UpdatesMangaCover
import tachiyomi.presentation.widget.util.appWidgetBackgroundRadius
import tachiyomi.presentation.widget.util.appWidgetInnerRadius
import java.text.DecimalFormat

@HasMemberInjections
class KuroContinueGlanceWidget : GlanceAppWidget() {

    @Inject private lateinit var getHistory: GetHistory

    @Inject private lateinit var getLibraryManga: GetLibraryManga

    @Inject private lateinit var preferences: SecurityPreferences

    override val sizeMode = SizeMode.Exact

    @SuppressLint("RestrictedApi")
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        context.metroGraph<PresentationWidgetGraph>().inject(this)
        val initialLocked = preferences.useAuthenticator.get()
        val foreground = ColorProvider(R.color.kuro_widget_text_primary)
        val containerModifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.kuro_appwidget_background))
            .appWidgetBackground()
            .appWidgetBackgroundRadius()
            .padding(12.dp)

        provideContent {
            val locked by preferences.useAuthenticator.changes().collectAsState(initial = initialLocked)
            if (locked) {
                LockedWidget(
                    foreground = foreground,
                    modifier = containerModifier,
                )
                return@provideContent
            }

            val widgetFlow = remember {
                combine(
                    getHistory.subscribe(""),
                    getLibraryManga.subscribe(),
                    preferences.kuroStealthShelfEnabled.changes(),
                    preferences.kuroSecretMangaIds.changes(),
                    preferences.kuroSecretCategoryIds.changes(),
                ) { history, library, stealthEnabled, secretMangaRaw, secretCatRaw ->
                    val hiddenIds = if (stealthEnabled) {
                        val secretMangaIds = KuroSecretShelfManager.parseIdSet(secretMangaRaw)
                        val secretCatIds = KuroSecretShelfManager.parseIdSet(secretCatRaw)
                        secretMangaIds + library
                            .filter { item -> item.categories.any { it in secretCatIds } }
                            .map { it.id }
                    } else {
                        emptySet()
                    }
                    val libraryById = library.associateBy { it.id }
                    val visibleHistory = history
                        .filterNot { it.mangaId in hiddenIds }
                        .distinctBy { it.mangaId }
                        .take(5)
                    val entries = visibleHistory.map { item ->
                        KuroWidgetEntry(
                            mangaId = item.mangaId,
                            chapterId = item.chapterId,
                            title = item.title,
                            chapterNumber = item.chapterNumber,
                            unreadCount = libraryById[item.mangaId]?.unreadCount ?: 0L,
                            cover = loadCoverBitmap(context, item, isFavorite = item.mangaId in libraryById),
                        )
                    }
                    KuroContinueWidgetState(isLoading = false, entries = entries)
                }
            }

            val state by widgetFlow.collectAsState(initial = KuroContinueWidgetState())
            KuroContinueWidgetContent(
                state = state,
                modifier = containerModifier,
            )
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    private suspend fun loadCoverBitmap(
        context: Context,
        item: HistoryWithRelations,
        isFavorite: Boolean,
    ): Bitmap? = withContext(Dispatchers.Default) {
        val widthPx = 72.dpToPx
        val heightPx = 104.dpToPx
        val roundPx = context.resources.getDimension(R.dimen.appwidget_inner_radius)
        val request = ImageRequest.Builder(context)
            .data(
                MangaCover(
                    mangaId = item.mangaId,
                    sourceId = item.coverData.sourceId,
                    isMangaFavorite = isFavorite,
                    url = item.coverData.url,
                    lastModified = item.coverData.lastModified,
                ),
            )
            .memoryCachePolicy(CachePolicy.DISABLED)
            .precision(Precision.EXACT)
            .size(widthPx, heightPx)
            .scale(Scale.FILL)
            .let {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    it.transformations(RoundedCornersTransformation(roundPx))
                } else {
                    it
                }
            }
            .build()
        runCatching {
            context.imageLoader.execute(request)
                .image
                ?.asDrawable(context.resources)
                ?.toBitmap()
        }.getOrNull()
    }
}

@Immutable
private data class KuroWidgetEntry(
    val mangaId: Long,
    val chapterId: Long,
    val title: String,
    val chapterNumber: Double,
    val unreadCount: Long,
    val cover: Bitmap?,
)

@Immutable
private data class KuroContinueWidgetState(
    val isLoading: Boolean = true,
    val entries: List<KuroWidgetEntry> = emptyList(),
)

@SuppressLint("RestrictedApi")
@Composable
private fun KuroContinueWidgetContent(
    state: KuroContinueWidgetState,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    val primaryColor = ColorProvider(R.color.kuro_widget_text_primary)
    val secondaryColor = ColorProvider(R.color.kuro_widget_text_secondary)
    val accentColor = ColorProvider(R.color.kuro_widget_accent)
    val accentTextColor = ColorProvider(R.color.kuro_widget_accent_text)
    val size = LocalSize.current

    val openAppIntent = Intent(context, Class.forName(Constants.MAIN_ACTIVITY)).apply {
        action = Constants.SHORTCUT_LIBRARY
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

    Column(modifier = modifier) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "KURO",
                style = TextStyle(
                    color = accentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = GlanceModifier.defaultWeight(),
            )
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(R.drawable.kuro_appwidget_pill_bg))
                    .clickable(actionStartActivity(openAppIntent))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = context.stringResource(MR.strings.kuro_widget_library),
                    style = TextStyle(
                        color = primaryColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        when {
            state.isLoading -> {
                Box(
                    modifier = GlanceModifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = accentColor)
                }
            }
            state.entries.isEmpty() -> {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity(openAppIntent)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = context.stringResource(MR.strings.kuro_widget_continue_empty),
                        style = TextStyle(color = secondaryColor, fontSize = 12.sp),
                    )
                }
            }
            else -> {
                val primary = state.entries.first()
                val mangaIntent = Intent(context, Class.forName(Constants.MAIN_ACTIVITY)).apply {
                    action = Constants.SHORTCUT_MANGA
                    putExtra(Constants.MANGA_EXTRA, primary.mangaId)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    addCategory("manga_${primary.mangaId}")
                }
                val resumeIntent = Intent(context, Class.forName(Constants.MAIN_ACTIVITY)).apply {
                    action = Constants.SHORTCUT_RESUME_MANGA
                    putExtra(Constants.MANGA_EXTRA, primary.mangaId)
                    putExtra(Constants.CHAPTER_EXTRA, primary.chapterId)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    addCategory("resume_${primary.mangaId}_${primary.chapterId}")
                }

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(width = 56.dp, height = 82.dp)
                            .appWidgetInnerRadius()
                            .clickable(actionStartActivity(mangaIntent)),
                    ) {
                        if (primary.cover != null) {
                            Image(
                                provider = ImageProvider(primary.cover),
                                contentDescription = primary.title,
                                modifier = GlanceModifier.fillMaxSize().appWidgetInnerRadius(),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Image(
                                provider = ImageProvider(R.drawable.appwidget_cover_error),
                                contentDescription = null,
                                modifier = GlanceModifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.width(12.dp))

                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(mangaIntent)),
                    ) {
                        Text(
                            text = primary.title,
                            style = TextStyle(
                                color = primaryColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 2,
                        )
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        val chText = if (primary.chapterNumber >= 0.0) {
                            "Ch. ${DecimalFormat("#.##").format(primary.chapterNumber)}"
                        } else {
                            ""
                        }
                        val meta = buildString {
                            if (chText.isNotEmpty()) append(chText)
                            if (primary.unreadCount > 0L) {
                                if (isNotEmpty()) append(" • ")
                                append(context.stringResource(MR.strings.kuro_widget_unread_count, primary.unreadCount))
                            }
                        }
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta,
                                style = TextStyle(color = secondaryColor, fontSize = 11.sp),
                                maxLines = 1,
                            )
                            Spacer(modifier = GlanceModifier.height(6.dp))
                        }
                        Box(
                            modifier = GlanceModifier
                                .background(ImageProvider(R.drawable.kuro_appwidget_accent_pill_bg))
                                .clickable(actionStartActivity(resumeIntent))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = context.stringResource(MR.strings.kuro_widget_resume),
                                style = TextStyle(
                                    color = accentTextColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }

                if (size.height >= 165.dp && state.entries.size > 1) {
                    Spacer(modifier = GlanceModifier.height(10.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.entries.drop(1).take(4).forEach { entry ->
                            val itemIntent = Intent(context, Class.forName(Constants.MAIN_ACTIVITY)).apply {
                                action = Constants.SHORTCUT_MANGA
                                putExtra(Constants.MANGA_EXTRA, entry.mangaId)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                addCategory("mini_${entry.mangaId}")
                            }
                            Box(modifier = GlanceModifier.padding(end = 6.dp)) {
                                UpdatesMangaCover(
                                    cover = entry.cover,
                                    modifier = GlanceModifier.clickable(actionStartActivity(itemIntent)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
