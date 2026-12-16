package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.kuro.KuroSecretShelfContent
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.findFragmentActivity
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.isAuthenticationSupported
import kotlinx.coroutines.launch
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@Composable
fun KuroSecretShelfScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val viewModel = metroViewModel<KuroSecretShelfViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var didAutoPrompt by rememberSaveable { mutableStateOf(false) }

    val requestUnlock: () -> Unit = {
        if (!context.isAuthenticationSupported()) {
            scope.launch {
                snackbarHostState.showSnackbar(context.stringResource(MR.strings.kuro_stealth_no_auth))
            }
        } else if (activity != null && !AuthenticatorUtil.isAuthenticating) {
            scope.launch {
                val ok = activity.authenticate(
                    title = context.stringResource(MR.strings.kuro_stealth_auth_title),
                    subtitle = context.stringResource(MR.strings.kuro_stealth_auth_sub),
                )
                if (ok) {
                    viewModel.unlock()
                }
            }
        }
    }

    LaunchedEffect(state.isLoading, state.isUnlocked) {
        if (!state.isLoading && !state.isUnlocked && !didAutoPrompt) {
            didAutoPrompt = true
            requestUnlock()
        }
    }

    KuroSecretShelfContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateUp = navigator::pop,
        onRequestUnlock = requestUnlock,
        onLockNow = {
            viewModel.lock()
            navigator.pop()
        },
        onClickManga = { mangaId -> navigator.push(MangaRoute(mangaId)) },
        onRemoveManga = { mangaId ->
            viewModel.removeMangaFromSecret(mangaId)
            scope.launch {
                snackbarHostState.showSnackbar(context.stringResource(MR.strings.kuro_stealth_removed_toast))
            }
        },
        onToggleCategory = viewModel::toggleSecretCategory,
    )
}
