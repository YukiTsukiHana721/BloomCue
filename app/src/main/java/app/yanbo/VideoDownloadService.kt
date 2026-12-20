package app.yanbo

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class VideoDownloadService : Service() {
    companion object {
        private const val CHANNEL = "video_download"
        private const val ID = 2401
        private const val CANCEL = "app.yanbo.cancelDownload"
        private val current = MutableStateFlow<Transfer?>(null)
        internal val state = current.asStateFlow()

        internal fun start(context: Context, source: DownloadSource) {
            if (current.value?.running == true) return
            current.value = Transfer("正在连接")
            val intent = Intent(context, VideoDownloadService::class.java)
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

        internal fun cancel(context: Context) {
            context.startService(Intent(context, VideoDownloadService::class.java).setAction(CANCEL))
        }

        internal fun dismiss() {
            if (current.value?.running == false) current.value = null
        }
    }

    private val scope = MainScope()
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private var job: Job? = null
    private var task: VideoDownload? = null
    private var timeout = false

    override fun onBind(intent: Intent?) = null

    private fun notification(t: Transfer): Notification {
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val stop = Intent(this, VideoDownloadService::class.java).setAction(CANCEL)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("BloomCue · 视频下载").setContentText(t.status)
            .setContentIntent(PendingIntent.getActivity(this, 0, open, flags))
            .setOnlyAlertOnce(true).setOngoing(true)
            .setProgress(100, ((t.fraction ?: 0f) * 100).toInt(), t.fraction == null)
            .addAction(Notification.Action.Builder(null, "取消下载",
                PendingIntent.getService(this, 1, stop, flags)).build())
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == CANCEL) {
            if (job == null) stopSelf() else abort()
            return START_NOT_STICKY
        }
        if (job != null) return START_NOT_STICKY
        val source = intent?.data?.takeIf { it.scheme == "content" }?.let { DownloadSource.Seed(it.toString()) }
            ?: parseDownload(intent?.getStringExtra("link").orEmpty())
        if (source == null) {
            current.value = Transfer("下载来源无效", running = false)
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            notifications.createNotificationChannel(NotificationChannel(CHANNEL, "视频下载", NotificationManager.IMPORTANCE_LOW))
            startForeground(ID, notification(Transfer("正在连接")))
        } catch (_: RuntimeException) {
            current.value = Transfer("系统暂时禁止后台下载，请稍后重试", running = false)
            stopSelf()
            return START_NOT_STICKY
        }
        val download = VideoDownload(this) { progress ->
            current.value = progress
            notifications.notify(ID, notification(progress))
        }
        task = download
        job = scope.launch {
            val failure = try {
                withContext(Dispatchers.IO) { download.run(source) }
                null
            } catch (_: LinkageError) {
                "此设备无法加载 BT 下载组件"
            } catch (e: Exception) {
                when {
                    timeout -> "已达到系统下载时限"
                    !isActive -> "下载已取消"
                    e is InvalidVideo || e is DownloadProblem -> e.message
                    e is SocketTimeoutException -> "连接超时，请稍后重试"
                    e is UnknownHostException -> "无法连接服务器，请检查网址或网络"
                    e is SecurityException -> "无法访问文件，请重新授权"
                    e.message?.contains("ENOSPC") == true -> "存储空间不足"
                    else -> "下载失败，请检查网络、链接或存储空间"
                }
            }
            val count = download.saved
            val result = when {
                count == 0 -> failure ?: "没有下载到视频"
                failure == null -> "已加入「全部视频」 · ${count} 个视频"
                else -> "$failure，已保存 ${count} 个"
            }
            task = null
            job = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            current.value = Transfer(result, running = false, count = count)
        }
        return START_NOT_STICKY
    }

    private fun abort() {
        job?.cancel()
        task?.cancel()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        timeout = true
        abort()
        stopSelf()
    }

    override fun onDestroy() {
        abort()
        scope.cancel()
        super.onDestroy()
    }
}
