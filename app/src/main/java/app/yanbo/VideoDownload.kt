package app.yanbo

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.MetadataRetriever
import java.net.Proxy
import okhttp3.Dns
import android.os.Build
import android.os.Environment
import android.provider.MediaStore.Video.Media as Video
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.util.concurrent.TimeUnit

private val downloadClient by lazy {
    OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).proxy(Proxy.NO_PROXY)
        .followRedirects(false).followSslRedirects(false).build()
}

// Validate all answers once per hop and bind OkHttp to that exact result.
private fun clientFor(host: String): OkHttpClient {
    val addresses = Dns.SYSTEM.lookup(host)
    if (addresses.isEmpty() || !addresses.all(::publicAddress)) throw DownloadProblem("仅支持公网下载地址")
    return downloadClient.newBuilder().dns(object : Dns {
        override fun lookup(hostname: String) = if (hostname == host) addresses else throw java.net.UnknownHostException()
    }).build()
}

internal fun Context.downloadInbox() = getSharedPreferences("downloadInbox", Context.MODE_PRIVATE)

internal class VideoDownload(private val context: Context, private val report: (Transfer) -> Unit) {
    private val resolver = context.contentResolver
    private val scratch = File(context.cacheDir, "bt-transfer")
    private val seed = File(scratch, "source.torrent")
    @Volatile private var call: Call? = null
    @Volatile var saved = 0
        private set

    fun cancel() = call?.cancel()

    private fun clean() {
        if (!scratch.exists()) return
        Files.walk(scratch.toPath()).use { paths ->
            paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
        }
    }

    suspend fun run(source: DownloadSource) {
        clean()
        if (!scratch.mkdirs()) throw DownloadProblem("无法创建下载缓存")
        try {
            when (source) {
                is DownloadSource.Link -> if (fetch(source)) return
                is DownloadSource.Seed -> resolver.openInputStream(android.net.Uri.parse(source.uri))
                    ?.use { readSeed(it) } ?: throw DownloadProblem("无法打开种子文件")
                is DownloadSource.Magnet -> Unit
            }
            val folder = File(scratch, "videos").apply { mkdir() }
            val files = downloadTorrent(folder, seed, (source as? DownloadSource.Magnet)?.value, report)
            for ((index, file) in files.withIndex()) {
                currentCoroutineContext().ensureActive()
                val mime = videoMime(file.name) ?: continue
                try {
                    file.inputStream().use {
                        save(it, videoName(file.name, mime), file.length(), "保存视频 ${index + 1}/${files.size}")
                    }
                } catch (_: InvalidVideo) {
                    // A mislabeled file must not hide the other videos in a multi-file torrent.
                }
                file.delete()
            }
            if (saved == 0) throw InvalidVideo()
            if (saved < files.size) throw DownloadProblem("部分文件无法识别为视频")
        } finally {
            runCatching { clean() }
        }
    }

    private suspend fun readSeed(input: InputStream) {
        seed.outputStream().use { output ->
            val buffer = ByteArray(16384)
            var size = 0
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buffer)
                if (n == -1) break
                if (size == 0 && buffer[0] != 'd'.code.toByte()) throw DownloadProblem("请选择有效的种子文件")
                size += n
                if (size > SEED_LIMIT) throw DownloadProblem("种子文件不能超过 8 MB")
                output.write(buffer, 0, n)
            }
            if (size == 0) throw DownloadProblem("种子为空")
        }
    }

    // Handle protocol changes explicitly to allow HTTP upgrades only.
    private suspend fun fetch(source: DownloadSource.Link): Boolean {
        var url = source.url
        repeat(7) { hop ->
            val request = clientFor(url.host).newCall(Request.Builder().url(url).build())
            call = request
            currentCoroutineContext().ensureActive()
            request.execute().use { response ->
                if (response.isRedirect) {
                    val next = response.header("Location")?.let { response.request.url.resolve(it) }
                    if (next != null && allowedRedirect(url, next)) {
                        if (hop == 6) throw DownloadProblem("链接重定向过多")
                        url = next
                        return@repeat
                    }
                    throw DownloadProblem("请使用最终的视频直链")
                }
                if (response.code != 200) throw DownloadProblem("服务器返回 ${response.code}，请检查链接")
                val body = response.body ?: throw DownloadProblem("下载内容为空")
                val mime = response.header("Content-Type").orEmpty().substringBefore(';').trim().lowercase()
                val raw = sourceName(response.request.url, response.header("Content-Disposition"))
                if (mime == "application/x-bittorrent" || raw.endsWith(".torrent", true)) {
                    readSeed(body.byteStream())
                    return false
                }
                if (mime.startsWith("text/") || mime.contains("mpegurl") || mime.contains("json") ||
                    raw.endsWith(".m3u8", true) || raw.endsWith(".mpd", true) ||
                    (!mime.startsWith("video/") && videoMime(raw) == null &&
                        mime !in listOf("", "application/octet-stream", "binary/octet-stream"))
                ) throw DownloadProblem("请使用视频直链，网页和播放列表暂不支持")
                save(body.byteStream(), videoName(raw, mime), body.contentLength(), "正在下载")
                return true
            }
        }
        throw DownloadProblem("链接重定向过多")
    }

    private suspend fun copy(input: InputStream, output: OutputStream, total: Long, label: String) {
        val buffer = ByteArray(128 * 1024)
        var done = 0L
        var last = 0L
        val job = currentCoroutineContext()
        while (true) {
            job.ensureActive()
            val n = input.read(buffer)
            if (n < 0) break
            output.write(buffer, 0, n)
            done += n
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - last >= 500) {
                report(Transfer(label, done, total))
                last = now
            }
        }
        if (done == 0L || (total > 0 && done != total)) throw DownloadProblem("视频下载不完整")
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun duration(uri: Uri): Long {
        val native = runCatching {
            val reader = MediaMetadataRetriever()
            try {
                reader.setDataSource(context, uri)
                if (reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes")
                    reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                else null
            } finally { reader.release() }
        }.getOrNull()
        if (native != null) return native.coerceAtLeast(0)
        val hasVideo = runCatching {
            val future = MetadataRetriever.retrieveMetadata(context, MediaItem.fromUri(uri))
            try {
                val tracks = future.get(15, TimeUnit.SECONDS)
                (0 until tracks.length).any { tracks[it].type == C.TRACK_TYPE_VIDEO }
            } finally { future.cancel(true) }
        }.getOrDefault(false)
        if (!hasVideo && !legacyVideoHeader(uri)) throw InvalidVideo()
        return 0L
    }

    // ASF/WMV and 192-byte M2TS packets are not supported by every extractor.
    private fun legacyVideoHeader(uri: Uri): Boolean {
        val bytes = ByteArray(65536)
        val length = resolver.openInputStream(uri)?.use { it.buffered().read(bytes) } ?: return false
        if (length < 1024) return false
        val header = String(bytes, 0, length, Charsets.ISO_8859_1)
        return header.startsWith("0&\u00b2u\u008ef\u00cf\u0011") &&
            header.contains("\u00c0\u00ef\u0019\u00bcM[\u00cf\u0011\u00a8\u00fd\u0000\u0080_\\D+") ||
            (0..4).all { bytes[4 + it * 192] == 0x47.toByte() }
    }

    @Suppress("DEPRECATION")
    private suspend fun save(input: InputStream, name: String, total: Long, label: String) {
        var legacy: File? = null
        val values = ContentValues().apply {
            put(Video.DISPLAY_NAME, name)
            put(Video.MIME_TYPE, videoMime(name))
            if (Build.VERSION.SDK_INT >= 29) {
                put(Video.RELATIVE_PATH, "Movies/BloomCue")
                put(Video.IS_PENDING, 1)
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "BloomCue")
                if (!dir.isDirectory && !dir.mkdirs()) throw DownloadProblem("无法创建视频目录")
                var file = File(dir, name)
                var i = 0
                while (file.exists()) file = File(dir, "${name.substringBeforeLast('.')} (${++i}).${name.substringAfterLast('.')}")
                put(Video.DISPLAY_NAME, file.name)
                legacy = file
                put(Video.DATA, file.absolutePath)
            }
        }
        val uri = resolver.insert(Video.EXTERNAL_CONTENT_URI, values) ?: throw DownloadProblem("无法创建视频文件")
        var published = false
        try {
            resolver.openOutputStream(uri)?.use { copy(input, it, total, label) }
                ?: throw DownloadProblem("无法写入视频")
            currentCoroutineContext().ensureActive()
            val duration = duration(uri)
            val actual = resolver.query(uri, arrayOf(Video.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: name
            currentCoroutineContext().ensureActive()
            if (Build.VERSION.SDK_INT >= 29 &&
                resolver.update(uri, ContentValues().apply { put(Video.IS_PENDING, 0) }, null, null) != 1
            ) throw DownloadProblem("无法保存视频")
            published = true
            val recorded = context.downloadInbox().edit()
                .putString(uri.toString(), JSONArray(listOf(actual, duration)).toString()).commit()
            legacy?.let { file -> runCatching {
                MediaScannerConnection.scanFile(context, arrayOf(file.path), null, null)
            } }
            saved++
            VideoDownloadService.saved()
            if (!recorded) throw DownloadProblem("视频已保存，导入记录写入失败，请重新扫描")
        } finally {
            if (!published) {
                runCatching { resolver.delete(uri, null, null) }
                legacy?.delete()
            }
        }
    }
}

internal class InvalidVideo : java.io.IOException("没有识别到视频画面，请检查来源或视频格式")
