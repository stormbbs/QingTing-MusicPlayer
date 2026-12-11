package com.tom.musicplayer.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tom.musicplayer.data.FavoritesStore
import com.tom.musicplayer.data.Prefs
import com.tom.musicplayer.data.online.DownloadStore
import com.tom.musicplayer.data.online.DownloadTask
import com.tom.musicplayer.data.online.Downloader
import com.tom.musicplayer.data.online.FailedDownload
import com.tom.musicplayer.data.online.FailedDownloadStore
import com.tom.musicplayer.model.Song
import com.tom.musicplayer.player.PlayerController
import com.tom.musicplayer.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 我的下载。
 *
 * 列表把两种落点都列出来（公共下载目录 + 音乐文件夹），每一行都写明文件在哪，
 * 页头显示当前保存位置的完整路径 —— 用户想自己在文件管理器里找、或者拷到别处，
 * 都得先知道东西在哪。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    onPlay: (Song) -> Unit,
    onPickFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var version by remember { mutableIntStateOf(0) }
    val items = remember(version) { DownloadStore.load(context) }
    val bytes = remember(version) { Downloader.usedBytes(context) }
    val location = remember(version) { Downloader.targetLocation(context) }
    val target = remember(version) { Prefs.getDownloadTarget(context) }
    var exporting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    // 下载失败的那几首：以前只在通知栏闪一下就没了，现在留在这里可以重试
    var failures by remember(version) { mutableStateOf(FailedDownloadStore.load(context)) }
    val downloadTasks by Downloader.tasks.collectAsStateWithLifecycle()
    // 下载页也要能点心：一首歌下下来了，顺手就能收进「我点心的歌曲」
    val favorites by PlayerController.favorites.collectAsStateWithLifecycle()
    // 长按某一行（或点「更多」）弹出菜单；加歌单时再弹选择歌单的对话框
    var menuItemId by remember { mutableStateOf<String?>(null) }
    var pickerSong by remember { mutableStateOf<Song?>(null) }

    // 重装 App 后下载记录会跟着数据一起被清掉，但歌还在 Music/轻听 里。
    // 重新列出来需要读音频的权限，所以放到用户主动点按钮时才申请。
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    fun doScan() {
        if (scanning) return
        scanning = true
        message = null
        scope.launch {
            val restored = Downloader.rebuildIndex(context)
            scanning = false
            version++
            message = when {
                restored > 0 -> "找回了 $restored 首已下载的歌"
                DownloadStore.load(context).isNotEmpty() -> "列表已是完整的"
                else -> "下载目录里没有找到文件"
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) doScan() else message = "没有读取权限，无法扫描下载目录"
    }

    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        exporting = true
        message = null
        scope.launch {
            val (count, problem) = Downloader.exportAll(context, uri)
            exporting = false
            message = problem ?: "已复制 $count 首到所选文件夹"
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                }
                Text(
                    text = "我的下载",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = if (items.isEmpty()) "还没有下载歌曲"
                else "${items.size} 首 · 占用 ${formatBytes(bytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            // ---- 保存位置：路径必须看得见 ----
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("保存位置", fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(location))
                            message = "路径已复制"
                        }) { Text("复制路径") }
                    }
                    Text(
                        text = location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (target == "app")
                            "这个位置属于系统媒体库，卸载 App 不会删歌；" +
                                "在文件管理器里能直接找到并复制。"
                        else "直接下在你的音乐文件夹里，和本地曲库是同一份文件，不会重复占空间。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            enabled = items.isNotEmpty() && !exporting,
                            onClick = { exportPicker.launch(null) }
                        ) { Text(if (exporting) "复制中…" else "复制到其他文件夹") }
                        TextButton(onClick = onPickFolder) { Text("换音乐文件夹") }
                    }
                    message?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (failures.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FailurePanel(
                    failures = failures,
                    tasks = downloadTasks,
                    onRetry = { failed ->
                        val started = Downloader.retry(context, failed)
                        message = if (started) "重新下载：${failed.title}" else "这首歌已经在下载了"
                    },
                    onRetryAll = {
                        val n = Downloader.retryAll(context, failures)
                        message = if (n > 0) "开始重试 $n 首" else "没有可以重试的歌"
                    },
                    onRemove = { failed ->
                        FailedDownloadStore.removeById(context, failed.id)
                        failures = FailedDownloadStore.load(context)
                    },
                    onClear = {
                        FailedDownloadStore.clear(context)
                        failures = emptyList()
                        message = "已清空失败记录"
                    }
                )
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                // 没有失败记录时也要留一个位置：否则用户不知道失败会被记下来
                if (items.isNotEmpty()) {
                    runningTasks(downloadTasks)?.let { running ->
                        Text(
                            text = running,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Download, contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "在「在线」页搜到歌，点右边的下载按钮就会出现在这里",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    // 只有「下载目录」这一种落点才需要找回：存到音乐文件夹的那些本来就在曲库里
                    if (target == "app") {
                        Text(
                            text = "重装过 App 的话，歌其实还在「$location」，点下面扫描一下就能找回来",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, audioPermission
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) doScan() else permissionLauncher.launch(audioPermission)
                            }
                        ) {
                            Text(
                                text = if (scanning) "扫描中…" else "扫描下载目录",
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    message?.let {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(items, key = { i, item -> "${item.id}#$i" }) { _, item ->
                        // 长按出菜单是用户最顺手的路径，但纯长按不好发现，
                        // 所以行尾再给一个「更多」按钮，打开的是同一份菜单
                        val toggleFav: () -> Unit = {
                            scope.launch {
                                val song = withContext(Dispatchers.IO) {
                                    DownloadStore.toSong(context, item)
                                }
                                if (song != null) PlayerController.toggleFavorite(song)
                                else message = "文件已经不在原处了，没法点心"
                            }
                        }
                        val openPicker: () -> Unit = {
                            scope.launch {
                                val song = withContext(Dispatchers.IO) {
                                    DownloadStore.toSong(context, item)
                                }
                                if (song != null) pickerSong = song
                                else message = "文件已经不在原处了，没法加到歌单"
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        DownloadStore.toSong(context, item)?.let { onPlay(it) }
                                    },
                                    onLongClick = { menuItemId = item.id }
                                )
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "播放",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOf(item.artist, qualityLabel(item.quality),
                                        formatBytes(item.sizeBytes))
                                        .filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.where,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (item.durationMs > 0) {
                                Text(
                                    text = formatDuration(item.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val favKey = FavoritesStore.keyOf(item.sourceId, item.songId, item.id)
                            val fav = favKey in favorites
                            // 收藏按规范 key 记账，得先把记录还原成一首歌；
                            // 文件已经不在了就别收，否则歌单里会多一条点不开的
                            IconButton(onClick = toggleFav) {
                                Icon(
                                    imageVector = if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = if (fav) "取消点心" else "点心",
                                    tint = if (fav) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                Downloader.delete(context, item)
                                version++
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "删除")
                            }
                            IconButton(onClick = { menuItemId = item.id }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "更多操作")
                            }
                            DropdownMenu(
                                expanded = menuItemId == item.id,
                                onDismissRequest = { menuItemId = null }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("播放") },
                                    onClick = {
                                        menuItemId = null
                                        DownloadStore.toSong(context, item)?.let { onPlay(it) }
                                            ?: run { message = "文件已经不在原处了" }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("加到歌单") },
                                    leadingIcon = {
                                        Icon(Icons.Default.PlaylistAdd, contentDescription = null)
                                    },
                                    onClick = {
                                        menuItemId = null
                                        openPicker()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (fav) "取消点心" else "点心") },
                                    onClick = {
                                        menuItemId = null
                                        toggleFav()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("删除文件") },
                                    onClick = {
                                        menuItemId = null
                                        Downloader.delete(context, item)
                                        version++
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pickerSong?.let { song ->
        PlaylistPickerDialog(
            titles = listOf(song.title),
            onDismiss = { pickerSong = null },
            onPick = { playlistId ->
                val added = addToPlaylist(context, listOf(song), playlistId = playlistId)
                pickerSong = null
                shortToast(
                    context,
                    if (added > 0) "已加到歌单：${song.title}" else "这首歌已经在歌单里了"
                )
            },
            onCreate = { name ->
                addToPlaylist(context, listOf(song), newName = name)
                pickerSong = null
                shortToast(context, "已新建「$name」并加入")
            }
        )
    }
}

private fun qualityLabel(quality: String): String = when (quality) {
    "lossless" -> "无损"
    "high" -> "高品"
    "standard" -> "标准"
    else -> ""
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return ""
    val mb = bytes / 1024.0 / 1024.0
    return if (mb >= 1) "%.1f MB".format(mb) else "%d KB".format(bytes / 1024)
}

/** 「正在下载 2 首」这类一句话进度；没有在跑的返回 null。 */
private fun runningTasks(tasks: List<DownloadTask>): String? {
    val active = tasks.filter { !it.done && it.error == null }
    if (active.isEmpty()) return null
    return if (active.size == 1) "正在下载：${active.first().title}"
    else "正在下载 ${active.size} 首"
}

/**
 * 下载失败面板。
 *
 * 三个操作刚好对应三种心情：「再试一次」（可能是网络抖了一下）、
 * 「全部重试」（一次下了好几首，早上醒来发现全挂了）、「清掉」（不想再看到它）。
 * 失败原因原样显示 —— 「服务器返回 403」和「音源已被删除」要分开对待，
 * 后者重试一百次也没用。
 */
@Composable
private fun FailurePanel(
    failures: List<FailedDownload>,
    tasks: List<DownloadTask>,
    onRetry: (FailedDownload) -> Unit,
    onRetryAll: () -> Unit,
    onRemove: (FailedDownload) -> Unit,
    onClear: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("没下成的 ${failures.size} 首", fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onClear) { Text("清空") }
                if (failures.size > 1) {
                    TextButton(onClick = onRetryAll) { Text("全部重试") }
                }
            }
            failures.take(8).forEach { failed ->
                val busy = tasks.any {
                    it.key == "${failed.sourceId}:${failed.songId}" && !it.done && it.error == null
                }
                Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = failed.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOf(failed.artist, failed.reason)
                                    .filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (busy) {
                            // 重试已排上队：这里显示进度，免得用户以为没反应又点一次
                            Text(
                                text = "重试中",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            IconButton(onClick = { onRetry(failed) }, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "重试",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = { onRemove(failed) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "不再提示",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    // 音源被删了的歌，重试必然再失败一次，先把话说在前面
                    if (failed.reason.contains("音源")) {
                        Text(
                            text = "音源可能已经被删掉或禁用了，先去「在线音源」里检查一下",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            if (failures.size > 8) {
                Text(
                    text = "还有 ${failures.size - 8} 首没显示，先点「全部重试」试试",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
