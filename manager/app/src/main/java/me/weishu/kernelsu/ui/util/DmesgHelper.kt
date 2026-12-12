package me.weishu.kernelsu.ui.util

import com.topjohnwu.superuser.io.SuFile
import com.topjohnwu.superuser.io.SuFileInputStream
import java.io.InputStreamReader
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import me.weishu.kernelsu.BuildConfig

import me.weishu.kernelsu.ui.viewmodel.DmesgOrder

private const val DMESG_LOG_PATH = "/data/adb/ksu/log/dmesg.log"
private const val KMSG_PATH = "/dev/kmsg"
const val DMESG_LINE_LIMIT = 50000

fun readDmesgLog(): List<String> {
    val suFile = SuFile(DMESG_LOG_PATH)
    if (!suFile.isFile) {
        return emptyList()
    }

    val lines = ArrayDeque<String>(DMESG_LINE_LIMIT)
    SuFileInputStream.open(suFile).use { input ->
        InputStreamReader(input).buffered().useLines { sequence ->
            sequence.forEach { line ->
                if (lines.size == DMESG_LINE_LIMIT) {
                    lines.removeFirst()
                }
                lines.addLast(line)
            }
        }
    }
    return lines.toList()
}

private val DMESG_TIMESTAMP = Regex("""^(?:<\d+>)?\[\s*(\d+\.\d+)]""")
private val DMESG_PRIORITY = Regex("""^<(\d+)>""")

/** Kernel timestamp in seconds of a `dmesg -r` line, or null for continuation lines. */
fun parseDmesgTimestamp(line: String): Double? =
    DMESG_TIMESTAMP.find(line)?.groupValues?.get(1)?.toDoubleOrNull()

/**
 * One parsed dmesg line. [text] has the `<level>` prefix stripped (the timestamp
 * stays); [priority] is the kernel log level, null for continuation lines.
 */
data class DmesgEntry(
    val seq: Long,
    val priority: Int?,
    val text: String,
) {
    /** Kernel err (3) and above: emerg, alert, crit, err. */
    val isFailure: Boolean = (priority ?: 6) <= 3
}

fun parseDmesgEntry(raw: String, seq: Long): DmesgEntry {
    val priority = DMESG_PRIORITY.find(raw)?.groupValues?.get(1)?.toIntOrNull()
    val text = if (priority != null) raw.substring(raw.indexOf('>') + 1) else raw
    return DmesgEntry(seq, priority, text)
}

// Same format as the ksud boot capture (dmesg -w -r), so live lines match dmesg.log.
fun readKmsgFlow(): Flow<String> = flow {
    val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "dmesg -w -r"))
    val reader = process.inputStream.bufferedReader()
    try {
        while (coroutineContext.isActive) {
            val line = reader.readLine() ?: break
            emit(line)
        }
    } finally {
        process.destroy()
    }
}.flowOn(Dispatchers.IO)

fun cleanDmesgLog(): Boolean {
    val suFile = SuFile(DMESG_LOG_PATH)
    return suFile.clear()
}

fun filterDmesgEntries(
    entries: List<DmesgEntry>,
    query: String,
    order: DmesgOrder = DmesgOrder.ASCENDING,
    failureOnly: Boolean = false,
): List<DmesgEntry> {
    val base = if (order == DmesgOrder.DESCENDING) entries.asReversed() else entries
    val failures = if (failureOnly) base.filter { it.isFailure } else base
    if (query.isBlank()) return failures
    val normalizedQuery = query.trim().lowercase()
    return failures.filter { entry ->
        entry.text.lowercase().contains(normalizedQuery)
    }
}

fun dmesgExportFilename(failureOnly: Boolean, time: Date = Date()): String =
    SimpleDateFormat(
        if (failureOnly) "'DMESG-ERRORS-'dd-EEE-HH:mm'.txt'" else "'DMESG-'dd-EEE-HH:mm'.txt'",
        Locale.US,
    ).format(time)

/** Writes [entries] to a new file in the public Downloads folder. Returns the file name, or null on failure. */
suspend fun saveDmesgToDownloads(context: Context, entries: List<DmesgEntry>, failureOnly: Boolean): String? =
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val name = dmesgExportFilename(failureOnly)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        runCatching {
            resolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                entries.forEach { writer.write(it.text); writer.newLine() }
            } ?: throw java.io.IOException("Log destination unavailable")
        }.fold({ name }, { resolver.delete(uri, null, null); null })
    }

suspend fun exportDmesgToFile(context: Context, lines: List<String>): Uri? = withContext(Dispatchers.IO) {
    val file = File(context.cacheDir, "dmesg_export.txt")
    file.bufferedWriter().use { writer ->
        lines.forEach { writer.write(it); writer.newLine() }
    }
    FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
}
