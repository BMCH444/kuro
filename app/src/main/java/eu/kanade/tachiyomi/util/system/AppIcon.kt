package eu.kanade.tachiyomi.util.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.zacsweers.metro.Inject
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.KuroLogo
import eu.kanade.presentation.theme.getThemeColorScheme

/** Gives the launcher icon the colours of the theme. */
@Inject
class AppIcon(
    private val context: Context,
    private val uiPreferences: UiPreferences,
) {

    /** Android drops the app from the recent ones when its icon changes, so this is only for when it is left. */
    fun update() {
        val logo = currentLogo()
        if (isEnabled(logo)) return
        setEnabled(logo, true)
        KuroLogo.entries
            .filter { it != logo }
            .forEach { setEnabled(it, false) }
    }

    fun currentLogo(): KuroLogo {
        if (!uiPreferences.launcherIconFollowsTheme.get()) return KuroLogo.KURO
        val theme = uiPreferences.appTheme.get()
        val colorScheme = getThemeColorScheme(
            context = context,
            appTheme = theme,
            isDark = true,
            isAmoled = false,
            customSeedColor = uiPreferences.customThemeColor.get(),
        )
        return KuroLogo.of(theme, accent = colorScheme.primary)
    }

    private fun isEnabled(logo: KuroLogo): Boolean {
        return when (context.packageManager.getComponentEnabledSetting(logo.component())) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> logo == KuroLogo.KURO
            else -> false
        }
    }

    private fun setEnabled(logo: KuroLogo, isEnabled: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            logo.component(),
            if (isEnabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }

    private fun KuroLogo.component() = ComponentName(context, "eu.kanade.tachiyomi.launcher.$launcherAlias")
}
