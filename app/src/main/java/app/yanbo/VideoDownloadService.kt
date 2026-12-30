package app.yanbo

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.os.SystemClock
import android.system.ErrnoException
import android.system.OsConstants
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private fun Throwable.outOfSpace(): Boolean {
    val seen = mutableSetOf<Throwable>()
    return generateSequence(this) { it.cause }.takeWhile { seen.add(it) }.any {
        it is ErrnoException && it.errno == OsConstants.ENOSPC || it.message?.contains("ENOSPC") == true
    }
}

class CancelDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        VideoDownloadService.cancel(intent.getLongExtra("request", -1))
    }
}

class VideoDownloadService : Service() {
    companion object {
        private const val CHANNEL = "video_download"
        private const val ID = 2401
        private var owner: VideoDownloadService? = null
        private var request = SystemClock.elapsedRealtimeNanos()
        private val scratchLock = Mutex()
        private val published = MutableStateFlow(0L)
        internal val batches = published.asStateFlow()
        internal fun saved() { published.value++ }
        private val current = MutableStateFlow<Transfer?>(null)
        internal val state = current.asStateFlow()

        internal fun start(context: Context, source: DownloadSource) {
            if (current.value?.running == true) return
            current.value = Transfer("正在连接")
            val intent = Intent(context, VideoDownloadService::class.java).putExtra("request", ++request)
            when (source) {
                is DownloadSource.Link -> intent.putExtra("link", source.url.toString())
                is DownloadSource.Magnet -> intent.putExtra("link", source.value)
                is DownloadSource.Seed -> intent.setData(Uri.parse(source.uri))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startForegroundService(intent)
            } catch (_: RuntimeException) {
                current.value = Transfer("无法启动下载，请回到应用后重试", running = false)
            }
        }

        // Both entry points run on the main thread. A stale notification cannot cancel a later task.
        internal fun cancel(id: Long = request) {
            if (id != request || current.value?.running != true) return
            val service = owner
            if (service == null) current.value = Transfer("下载已取消", running = false)
            else service.abort("下载已取消")
        }

        internal fun dismiss() {
            if (current.value?.running == false) current.value = null
        }
    }

    private val scope = MainScope()
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private var job: Job? = null
    private var task: VideoDownload? = null
    private var active = false
    private var lastRefresh = 0L

    override fun onBind(intent: Intent?) = null

    private fun notification(t: Transfer, generation: Long = request): Notification {
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val stop = Intent(this, CancelDownloadReceiver::class.java).putExtra("request", generation)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("BloomCue · 视频下载").setContentText(t.status)
            .setContentIntent(PendingIntent.getActivity(this, 0, open, flags))
            .setOnlyAlertOnce(true).setOngoing(true)
            .setProgress(100, ((t.fraction ?: 0f) * 100).toInt(), t.fraction == null)
            .addAction(Notification.Action.Builder(null, "取消下载",
                PendingIntent.getBroadcast(this, generation.toInt(), stop, flags)).build())
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (active) return START_NOT_STICKY
        val generation = intent?.getLongExtra("request", -1) ?: -1L
        val requested = generation == request && current.value?.running == true
        // Even a cancellation queued before service creation must satisfy startForegroundService.
        // Do not stop a newer startId or replace its state when retiring an obsolete request.
        try {
            notifications.createNotificationChannel(NotificationChannel(CHANNEL, "视频下载", NotificationManager.IMPORTANCE_LOW))
            startForeground(ID, notification(Transfer(if (requested) "正在连接" else "下载已取消"), generation))
        } catch (_: RuntimeException) {
            if (requested) current.value = Transfer("系统暂时禁止后台下载，请稍后重试", running = false)
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        if (!requested) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        owner = this
        val source = intent?.data?.takeIf { it.scheme == "content" }?.let { DownloadSource.Seed(it.toString()) }
            ?: parseDownload(intent?.getStringExtra("link").orEmpty())
        if (source == null) {
            finish("下载来源无效")
            return START_NOT_STICKY
        }
        active = true
        lastRefresh = 0L
        val download = VideoDownload(this) { progress ->
            scope.launch {
                if (!active || request != generation) return@launch
                current.value = progress
                val now = SystemClock.elapsedRealtime()
                if (now - lastRefresh >= 500) {
                    lastRefresh = now
                    runCatching { notifications.notify(ID, notification(progress)) }
                }
            }
        }
        task = download
        job = scope.launch {
            val failure = try {
                withContext(Dispatchers.IO) { scratchLock.withLock { download.run(source) } }
                null
            } catch (_: LinkageError) {
                "此设备无法加载 BT 下载组件"
            } catch (e: Exception) {
                when {
                    !isActive -> "下载已取消"
                    e.outOfSpace() -> "存储空间不足"
                    e is InvalidVideo || e is DownloadProblem -> e.message
                    e is SocketTimeoutException -> "连接超时，请稍后重试"
                    e is UnknownHostException -> "无法连接服务器，请检查网址或网络"
                    e is SecurityException -> "无法访问文件，请重新授权"
                    else -> "下载失败，请检查网络、链接或存储空间"
                }
            }
            if (!active || request != generation) return@launch
            val count = download.saved
            val result = when {
                count == 0 -> failure ?: "没有下载到视频"
                failure == null -> "已加入「全部视频」 · ${count} 个视频"
                else -> "$failure，已保存 ${count} 个"
            }
            finish(result, count)
        }
        return START_NOT_STICKY
    }

    private fun finish(message: String, count: Int = 0) {
        active = false
        owner = null
        task = null
        job = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        current.value = Transfer(message, running = false, count = count)
    }

    private fun abort(message: String) {
        active = false
        job?.cancel()
        task?.cancel()
        finish(message, task?.saved ?: 0)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        if (owner === this) abort("已达到系统下载时限") else stopSelfResult(startId)
    }

    override fun onDestroy() {
        active = false
        if (owner === this) {
            owner = null
            task?.cancel()
            if (current.value?.running == true) current.value = Transfer("下载已停止", running = false)
        }
        scope.cancel()
        super.onDestroy()
    }
}
