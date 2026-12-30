package app.yanbo

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.OpenableColumns
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun DownloadTools(busy: Boolean, scan: () -> Unit, all: () -> Unit) {
    val transfer by VideoDownloadService.state.collectAsState()
    var show by rememberSaveable { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(scan, Modifier.weight(1f).height(48.dp), enabled = !busy) {
            Icon(BloomIcons.Library, null, Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text("扫描视频")
        }
        FilledTonalButton({ show = true }, Modifier.weight(1f).height(48.dp), enabled = transfer?.running != true) {
            Icon(BloomIcons.Download, null, Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text("下载器")
        }
    }
    if (show) DownloadDialog { show = false }
    transfer?.let { DownloadStatus(it, all) }
}

@Composable
private fun DownloadStatus(task: Transfer, all: () -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(task.status, style = MaterialTheme.typography.bodyMedium)
            if (task.running) {
                val progress = task.fraction
                if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
                if (task.bytes > 0 || progress != null) {
                    val size = Formatter.formatShortFileSize(context, task.bytes)
                    val total = Formatter.formatShortFileSize(context, task.total)
                    Text(if (progress == null) size else "$size / $total · ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (task.running) {
            TextButton({ VideoDownloadService.cancel() }) { Text("取消") }
        } else {
            if (task.count > 0) TextButton({ VideoDownloadService.dismiss(); all() }) { Text("查看") }
            IconButton({ VideoDownloadService.dismiss() }) { Icon(BloomIcons.Close, "关闭", Modifier.size(18.dp)) }
        }
    }
}

@Composable
private fun DownloadDialog(close: () -> Unit) {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    var seed by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    var error by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) {
            seed = uri
            error = ""
        }
    }
    val source = remember(text, seed) { seed?.let { DownloadSource.Seed(it.toString()) } ?: parseDownload(text) }
    val permission = when {
        Build.VERSION.SDK_INT <= 28 -> Manifest.permission.WRITE_EXTERNAL_STORAGE
        Build.VERSION.SDK_INT >= 33 -> Manifest.permission.POST_NOTIFICATIONS
        else -> null
    }
    fun start() {
        VideoDownloadService.start(context, source ?: return)
        close()
    }
    val request = rememberLauncherForActivityResult(RequestPermission()) { allowed ->
        if (allowed || permission == Manifest.permission.POST_NOTIFICATIONS) start()
        else error = "需要存储权限才能保存视频"
    }
    AlertDialog(onDismissRequest = close, title = { Text("下载视频") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val uri = seed
            if (uri == null) {
                OutlinedTextField(text, { text = it; error = "" }, Modifier.fillMaxWidth(),
                    label = { Text("视频网址或磁力链接") }, minLines = 2, maxLines = 4,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                OutlinedButton({ picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) {
                    Icon(BloomIcons.Folder, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("选择 .torrent 种子文件")
                }
            } else {
                var filename by remember(uri) { mutableStateOf("种子文件") }
                LaunchedEffect(uri) {
                    filename = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                        }.getOrNull() ?: "种子文件"
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(filename, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    IconButton({ seed = null }) { Icon(BloomIcons.Close, "移除种子") }
                }
            }
            Text("支持视频直链、磁力链接和种子。下载后自动加入「全部视频」。")
            Text("仅下载有权使用的内容。BT 下载时可能上传片段，完成后停止分享。",
                style = MaterialTheme.typography.bodySmall)
            if (source is DownloadSource.Link && !source.url.isHttps)
                Text("此链接使用未加密的 HTTP。", color = MaterialTheme.colorScheme.error)
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
        }
    }, dismissButton = { TextButton(close) { Text("取消") } }, confirmButton = {
        Button({
            if (source == null) error = "请检查视频网址、磁力链接或选择种子文件"
            else if (permission != null && context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED)
                request.launch(permission)
            else start()
        }, enabled = seed != null || text.isNotBlank()) { Text("开始下载") }
    })
}
