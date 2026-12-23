package me.weishu.kernelsu.ui.util

import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.data.registry.ExpectedFile
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import okhttp3.Request
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * @author weishu
 * @date 2023/6/22.
 */
suspend fun download(
    url: String,
    fileName: String,
    onDownloaded: (Uri) -> Unit = {},
    onDownloading: () -> Unit = {},
    onProgress: (Int) -> Unit = {},
    expected: ExpectedFile? = null,
    onFailed: (DownloadManager.DownloadState) -> Unit = {},
    mimeType: String? = null,
    completionAction: DownloadCompletionAction = DownloadCompletionAction.INSTALL_MODULE,
) {
    onDownloading()

    val downloadId = DownloadManager.enqueue(
        context = ksuApp,
        url = url,
        fileName = fileName,
        mimeType = mimeType,
        completionAction = completionAction,
        onCompleted = onDownloaded,
        expected = expected,
    )

    val finalState = DownloadManager.downloads
        .onEach { map -> map[downloadId]?.let { onProgress(it.progress) } }
        .first { map ->
            val status = map[downloadId]?.status
            status == DownloadManager.Status.COMPLETED ||
                status == DownloadManager.Status.FAILED
        }[downloadId]
    if (finalState?.status == DownloadManager.Status.FAILED) {
        withContext(Dispatchers.Main) { onFailed(finalState) }
    }
}

internal fun downloadManagerUpdate(info: LatestVersionInfo): Int = DownloadManager.enqueue(
    context = ksuApp,
    url = info.downloadUrl,
    fileName = info.downloadUrl.substringAfterLast('/'),
    expected = requireNotNull(info.expected),
    mimeType = APK_MIME_TYPE,
    completionAction = DownloadCompletionAction.INSTALL_APK,
)

private val managerApk = Regex("""noroiSU_[A-Za-z0-9.]+_(\d+)-release\.apk""")

internal fun managerApkVersion(name: String): Int? =
    managerApk.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }

internal fun managerRelease(
    tag: String, name: String, url: String, size: Long, digest: String, notes: String,
): LatestVersionInfo? {
    val code = managerApkVersion(name) ?: return null
    if (tag.isBlank() || '/' in tag || tag == "." || tag == "..") return null
    if (url != "https://github.com/re-noroi/KernelSU/releases/download/$tag/$name") return null
    if (size <= 0 || !digest.matches(Regex("sha256:[0-9a-fA-F]{64}"))) return null
    return LatestVersionInfo(code, url, notes, tag, parseReleaseTagTime(tag), ExpectedFile(size, digest.substringAfter(':')))
}

internal suspend fun isDownloadAvailable(uri: Uri): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        ksuApp.contentResolver.openFileDescriptor(uri, "r").use { it != null }
    }.getOrDefault(false)
}

suspend fun checkNewVersion(): LatestVersionInfo = runCatching {
    val url = "https://api.github.com/repos/re-noroi/KernelSU/releases/latest"
    val request = Request.Builder().url(url).build()
    val json = ksuApp.updateHttpClient.newCall(request).readJson(timeoutMillis = 5_000)
    val changelog = json.optString("body")
    val tagName = json.optString("tag_name")

    val assets = json.getJSONArray("assets")
    for (i in 0 until assets.length()) {
        val asset = assets.optJSONObject(i) ?: continue
        val release = managerRelease(
            tagName, asset.optString("name"), asset.optString("browser_download_url"),
            asset.optLong("size"), asset.optString("digest"), changelog,
        ) ?: continue
        return@runCatching release
    }
    LatestVersionInfo()
}.getOrElse {
    if (it is CancellationException) throw it
    LatestVersionInfo()
}

// CI tags releases with the manager's BUILD_TIME in Asia/Tokyo, e.g. 2026.10.30-081500
private fun parseReleaseTagTime(tag: String): Long = runCatching {
    LocalDateTime.parse(tag, DateTimeFormatter.ofPattern("uuuu.MM.dd-HHmmss"))
        .atZone(ZoneId.of("Asia/Tokyo"))
        .toEpochSecond()
}.getOrDefault(0L)
