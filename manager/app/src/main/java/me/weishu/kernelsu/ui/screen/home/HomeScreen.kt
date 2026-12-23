package me.weishu.kernelsu.ui.screen.home

import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.dialog.ConfirmResult
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.magica.MagicaService
import me.weishu.kernelsu.ui.LocalMainPagerState
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.component.dialog.rememberLoadingDialog
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.viewmodel.HomeViewModel
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun HomePager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    val viewModel = viewModel<HomeViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mainState = LocalMainPagerState.current
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val loadingDialog = rememberLoadingDialog()
    val driverDialog = rememberConfirmDialog()
    val scope = rememberCoroutineScope()
    if (isCurrentPage) {
        LifecycleResumeEffect(viewModel) {
            viewModel.refresh()
            onPauseOrDispose { }
        }
    }

    val actions = HomeActions(
        onInstallClick = { navigator.push(Route.Install) },
        onSuperuserClick = { if (uiState.isFullFeatured) mainState.animateToPage(1) },
        onModuleClick = { if (uiState.isFullFeatured) mainState.animateToPage(3) },
        onOpenUrl = uriHandler::openUri,
        onDriverReleaseClick = {
            val driver = uiState.latestKsuDriverInfo
            scope.launch {
                if (driver.releaseUrl.isBlank()) return@launch
                val result = driverDialog.awaitConfirm(
                    title = context.getString(R.string.bento_smart_pill_driver_update, driver.driverVersion),
                    content = context.getString(R.string.driver_release_info),
                    confirm = context.getString(R.string.driver_release_open),
                    dismiss = context.getString(android.R.string.cancel),
                )
                if (result == ConfirmResult.Confirmed) uriHandler.openUri(driver.releaseUrl)
            }
        },
        onKernelModuleClick = { navigator.push(Route.KernelModule) },
        onCrashLogClick = {
            viewModel.markCrashLogAsRead()
            navigator.push(Route.CrashLog)
        },
        onKernelToolClick = {
            if (uiState.isFullFeatured) mainState.animateToPage(2)
        },
        onJailbreakClick = {
            loadingDialog.showLoading()
            context.startService(Intent(context, MagicaService::class.java))
            // Manager will be force-stopped and restarted by late-load on success.
            // If that doesn't happen within timeout, jailbreak likely failed.
            scope.launch(Dispatchers.IO) {
                delay(30_000.milliseconds)
                withContext(Dispatchers.Main) {
                    loadingDialog.hide()
                    Toast.makeText(context, R.string.jailbreak_timeout, Toast.LENGTH_LONG).show()
                }
            }
        },
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> HomePagerMiuix(
            state = uiState,
            actions = actions,
            bottomInnerPadding = bottomInnerPadding,
            navigator = navigator,
            isCurrentPage = isCurrentPage,
        )

        UiMode.Material -> HomePagerMaterial(
            state = uiState,
            actions = actions,
            bottomInnerPadding = bottomInnerPadding,
            navigator = navigator,
            isCurrentPage = isCurrentPage,
        )

        UiMode.Minimal -> HomePagerMinimal(
            state = uiState,
            actions = actions,
            bottomInnerPadding = bottomInnerPadding,
            navigator = navigator,
            isCurrentPage = isCurrentPage,
        )
    }
}
