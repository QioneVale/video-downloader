package com.videodownloader.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.videodownloader.app.download.DownloadItem
import com.videodownloader.app.download.DownloadManager
import com.videodownloader.app.download.DownloadStatus

/** 下载任务页 */
@Composable
fun DownloadsScreen(
    modifier: Modifier = Modifier,
    onPlay: (String) -> Unit,
) {
    val downloads by DownloadManager.items.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text("下载", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))

        if (downloads.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "暂无缓存任务\n回首页解析视频后点「加入缓存」",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            downloads.forEach { item ->
                DownloadRow(item, onPlay)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
internal fun DownloadRow(item: DownloadItem, onPlay: (String) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.quality,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { item.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(statusText(item), style = MaterialTheme.typography.bodySmall)
            if (item.status == DownloadStatus.FAILED && item.errorMsg != null) {
                Text(
                    item.errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (item.status) {
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.MERGING,
                    DownloadStatus.PENDING,
                    -> TextButton(onClick = { DownloadManager.pause(item.id) }) { Text("暂停") }

                    DownloadStatus.PAUSED,
                    DownloadStatus.FAILED,
                    -> TextButton(onClick = { DownloadManager.resume(item.id) }) { Text("继续") }

                    else -> {}
                }
                if (item.status == DownloadStatus.COMPLETED && item.outputUri != null) {
                    TextButton(onClick = { onPlay(item.outputUri!!) }) { Text("播放") }
                }
                TextButton(onClick = { DownloadManager.delete(item.id) }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun statusText(item: DownloadItem): String = when (item.status) {
    DownloadStatus.DOWNLOADING -> "${(item.progress * 100).toInt()}%  ${item.speedText}"
    DownloadStatus.PAUSED -> "已暂停 ${(item.progress * 100).toInt()}%"
    DownloadStatus.MERGING -> "合并中…"
    DownloadStatus.COMPLETED -> "已完成"
    DownloadStatus.FAILED -> "失败"
    DownloadStatus.CANCELED -> "已取消"
    DownloadStatus.PENDING -> "排队中"
}
