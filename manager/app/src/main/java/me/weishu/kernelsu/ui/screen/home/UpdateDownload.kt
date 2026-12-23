package me.weishu.kernelsu.ui.screen.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.component.dialog.ModalGlassDialog
import me.weishu.kernelsu.ui.component.dialog.dialogActionFocus
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.material.ExpressiveDialog
import me.weishu.kernelsu.ui.util.APK_MIME_TYPE
import me.weishu.kernelsu.ui.util.DownloadCompletionAction
import me.weishu.kernelsu.ui.util.DownloadManager
import me.weishu.kernelsu.ui.util.DownloadManager.Status
import me.weishu.kernelsu.ui.util.DownloadService
import me.weishu.kernelsu.ui.util.downloadManagerUpdate
import me.weishu.kernelsu.ui.util.isDownloadAvailable
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

// The service owns the transfer. Reopening a card attaches to the same release, not a stale ID.
@Composable
internal fun rememberManagerUpdateDownloader(info: LatestVersionInfo): () -> Unit {
    if (info.expected == null) return {}
    var visible by rememberSaveable(info.downloadUrl) { mutableStateOf(false) }
    val changelog = rememberConfirmDialog(onConfirm = {
        downloadManagerUpdate(info)
        visible = true
    })
    val title = stringResource(R.string.manager_release_title, info.tagName)
    val update = stringResource(R.string.module_update)
    if (visible) {
        val downloads by DownloadManager.downloads.collectAsStateWithLifecycle()
        ManagerTransfer(info, title, downloads.forRelease(info)) { visible = false }
    }
    return {
        if (DownloadManager.downloads.value.forRelease(info) != null) {
            visible = true
        } else {
            changelog.showConfirm(title = title, content = info.changelog, markdown = true, confirm = update)
        }
    }
}

private fun Map<Int, DownloadManager.DownloadState>.forRelease(info: LatestVersionInfo) =
    values.lastOrNull {
        it.completionAction == DownloadCompletionAction.INSTALL_APK && it.url == info.downloadUrl &&
            it.expected == info.expected
    }

@Composable
private fun ManagerTransfer(
    info: LatestVersionInfo,
    title: String,
    transfer: DownloadManager.DownloadState?,
    dismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloading = transfer?.status == Status.PENDING || transfer?.status == Status.DOWNLOADING
    val uri = transfer?.resultUri
    var missing by remember(transfer?.id) { mutableStateOf(false) }
    var cancelError by remember(transfer?.id) { mutableStateOf(false) }
    var installError by remember(transfer?.id) { mutableStateOf(false) }
    var permissionNeeded by remember(transfer?.id) { mutableStateOf(false) }
    fun install(apk: Uri) {
        permissionNeeded = false
        scope.launch {
            if (!isDownloadAvailable(apk)) {
                missing = true
                return@launch
            }
            installError = runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apk, APK_MIME_TYPE)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
            }.isFailure
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        permissionNeeded = !context.packageManager.canRequestPackageInstalls()
        if (!permissionNeeded && uri != null) install(uri)
    }
    val primary = when {
        downloading -> R.string.download_cancel
        uri != null && !missing -> R.string.download_install
        else -> R.string.network_retry
    }
    val act: () -> Unit = {
        when {
            downloading && transfer != null -> {
                cancelError = runCatching {
                    context.startService(Intent(context, DownloadService::class.java).apply {
                        action = DownloadService.ACTION_CANCEL
                        putExtra(DownloadService.EXTRA_DOWNLOAD_ID, transfer.id)
                    })
                }.getOrNull() == null
                if (!cancelError) dismiss()
            }
            missing || uri == null -> {
                downloadManagerUpdate(info)
                Unit
            }
            context.packageManager.canRequestPackageInstalls() -> install(uri)
            else -> {
                permissionNeeded = true
                installError = runCatching {
                    permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                }.isFailure
            }
        }
    }
    val glass = LocalUiMode.current == UiMode.Miuix
    val secondary = if (downloading) R.string.manager_release_hide else android.R.string.cancel
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val message = when {
                downloading && transfer != null -> {
                    LinearProgressIndicator(progress = { transfer.progress / 100f }, modifier = Modifier.fillMaxWidth())
                    when {
                        cancelError -> stringResource(R.string.manager_release_cancel_failed)
                        transfer.progress == 100 -> stringResource(R.string.manager_release_verifying)
                        else -> stringResource(
                            R.string.manager_release_progress,
                            transfer.progress,
                            Formatter.formatFileSize(context, info.expected?.size ?: 0L),
                        )
                    }
                }
                missing || transfer == null -> stringResource(R.string.manager_release_missing)
                transfer.verificationFailure != null -> stringResource(R.string.manager_release_invalid)
                uri == null -> stringResource(R.string.manager_release_failed)
                installError -> stringResource(R.string.manager_release_install_failed)
                permissionNeeded -> stringResource(R.string.manager_release_permission)
                else -> stringResource(R.string.manager_release_ready)
            }
            if (glass) Text(message, color = MiuixTheme.colorScheme.onSurface) else Text(message)
        }
    }
    if (glass) {
        val close = remember { FocusRequester() }
        val action = remember { FocusRequester() }
        ModalGlassDialog(show = true, initialFocus = close, lastFocus = action, title = title, onDismissRequest = dismiss) {
            body()
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassDialogButton(onClick = dismiss, modifier = Modifier.weight(1f).dialogActionFocus(close)) {
                    Text(stringResource(secondary))
                }
                GlassDialogButton(onClick = act, modifier = Modifier.weight(1f).dialogActionFocus(action), role = GlassDialogButtonRole.Primary) {
                    Text(stringResource(primary))
                }
            }
        }
    } else {
        ExpressiveDialog(
            onDismissRequest = dismiss,
            title = { Text(title) },
            text = body,
            confirmButton = { TextButton(onClick = act) { Text(stringResource(primary)) } },
            dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(secondary)) } },
        )
    }
}
