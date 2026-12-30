package eu.kanade.tachiyomi.ui.browse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.result.ResultEffect
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.kuro.KuroBrowseStorefrontScreen
import eu.kanade.tachiyomi.ui.main.MainActivity
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.ManageSourcesRoute

@Composable
fun BrowseTab() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current

    LaunchedEffect(Unit) {
        (context as? MainActivity)?.ready = true
    }

    KuroBrowseStorefrontScreen()

    ResultEffect<BrowseShowExtensionsEvent> {
        navigator.push(ManageSourcesRoute(showExtensions = true))
    }

    ResultEffect<Unit>(resultKey = TopLevelRoute.Browse.reselectEventKey) {
        navigator.push(GlobalSearchRoute(searchQuery = ""))
    }
}

data object BrowseShowExtensionsEvent
