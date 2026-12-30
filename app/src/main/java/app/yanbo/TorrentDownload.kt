package app.yanbo

import java.io.File
import kotlinx.coroutines.delay
import org.libtorrent4j.*
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.libtorrent
import org.libtorrent4j.swig.load_torrent_limits
import org.libtorrent4j.swig.settings_pack

internal const val SEED_LIMIT = 8 * 1024 * 1024

private data class VideoPart(val index: Int, val file: File, val size: Long)

private fun selectVideos(info: TorrentInfo, folder: File): List<VideoPart> {
    if (!info.isValid || info.numFiles() !in 1..2000) throw DownloadProblem("种子无效或文件过多")
    val files = info.files()
    val root = folder.canonicalPath + File.separator
    val selected = mutableListOf<VideoPart>()
    var available = folder.usableSpace
    for (i in 0 until info.numFiles()) {
        val path = files.filePath(i)
        val file = File(folder, path)
        if (files.fileAbsolutePath(i) || File(path).isAbsolute ||
            files.fileFlags(i).and_(FileStorage.FLAG_SYMLINK).non_zero() ||
            !file.canonicalPath.startsWith(root)
        ) throw DownloadProblem("种子包含不安全的文件路径")
        val size = files.fileSize(i)
        if (files.padFileAt(i) || size <= 0 || videoMime(file.name) == null) continue
        available -= size
        if (available < 0) throw DownloadProblem("手机存储空间不足")
        selected.add(VideoPart(i, file, size))
    }
    if (selected.isEmpty()) throw DownloadProblem("种子里没有支持的视频")
    if (available < selected.maxOf { it.size }) throw DownloadProblem("没有足够的临时空间保存视频")
    return selected
}

private fun readSeed(file: File): AddTorrentParams {
    val error = error_code()
    val raw = libtorrent.load_torrent_file(file.absolutePath, error, load_torrent_limits())
    if (error.failed()) throw DownloadProblem("无法解析种子，请选择有效的 .torrent 文件")
    return AddTorrentParams(raw)
}

private fun TorrentHandle.checkedStatus(): TorrentStatus {
    val state = status(true)
    if (state.errorCode().isError) throw DownloadProblem("BT 下载失败，请检查种子和存储空间")
    return state
}

// Keep the session local to this transfer. No share continues while importing.
internal suspend fun downloadTorrent(
    folder: File, seed: File, magnet: String?, report: (Transfer) -> Unit
): List<File> {
    report(Transfer("正在解析种子"))
    val params = if (magnet == null) readSeed(seed) else try {
        AddTorrentParams.parseMagnetUri(magnet)
    } catch (_: IllegalArgumentException) {
        throw DownloadProblem("磁力链接无效")
    }
    val known = if (magnet == null) params.torrentInfo ?: throw DownloadProblem("种子无效") else null
    val videos = known?.let { selectVideos(it, folder) }
    params.savePath = folder.absolutePath
    params.flags = params.flags.and_(TorrentFlags.AUTO_MANAGED.inv())
        .and_(TorrentFlags.PAUSED.inv()).or_(TorrentFlags.DEFAULT_DONT_DOWNLOAD)
        .or_(TorrentFlags.UPLOAD_MODE)
    val settings = SettingsPack().connectionsLimit(60)
    settings.setMaxMetadataSize(SEED_LIMIT)
    settings.setEnableDht(known?.isPrivate != true)
    settings.setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), false)
    settings.setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), false)
    settings.setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), false)
    settings.setBoolean(settings_pack.bool_types.ssrf_mitigation.swigValue(), true)
    val session = SessionManager()
    try {
        session.start(SessionParams(settings))
        val ec = error_code()
        val raw = session.swig().add_torrent(params.swig(), ec)
        if (ec.failed()) throw DownloadProblem("无法启动 BT 下载")
        val handle = TorrentHandle(raw)
        if (!handle.isValid) throw DownloadProblem("无效的种子任务")
        handle.resume()
        report(Transfer("正在获取种子信息"))
        var wait = 0
        while (!handle.checkedStatus().hasMetadata()) {
            if (++wait > 180) throw DownloadProblem("获取种子超时，请检查网络或更换资源")
            delay(500)
        }
        val info = known ?: handle.torrentFile() ?: throw DownloadProblem("种子信息不完整")
        val parts = videos ?: selectVideos(info, folder)
        val priorities = Array(info.numFiles()) { Priority.IGNORE }
        parts.forEach { priorities[it.index] = Priority.DEFAULT }
        handle.prioritizeFiles(priorities)
        handle.unsetFlags(TorrentFlags.UPLOAD_MODE)
        val total = parts.sumOf { it.size }
        var last = -1L
        var idle = 0
        while (true) {
            delay(500)
            val status = handle.checkedStatus()
            val progress = handle.fileProgress(TorrentHandle.PIECE_GRANULARITY)
            val done = parts.sumOf { progress.getOrNull(it.index) ?: 0L }
            if (done >= total && status.isFinished) break
            idle = if (done == last && status.downloadPayloadRate() <= 0) idle + 1 else 0
            if (idle > 360) throw DownloadProblem("长时间没有下载进度，请确认有人做种")
            last = done
            report(Transfer("BT 下载中 · ${status.numPeers()} 个连接", done, total))
        }
        return parts.map { it.file }
    } finally {
        session.stop()
    }
}
