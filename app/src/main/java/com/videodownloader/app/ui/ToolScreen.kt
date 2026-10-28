package com.videodownloader.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File

/** 工具页：Cookie 管理、清理缓存 */
@Composable
fun ToolScreen(
    modifier: Modifier = Modifier,
    onOpenCookie: () -> Unit,
) {
    val context = LocalContext.current
    var clearedAt by remember { mutableStateOf<Long?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text("工具", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))

        ToolCard(
            icon = { Icon(Icons.Filled.Cookie, null, tint = MaterialTheme.colorScheme.primary) },
            title = "Cookie 设置",
            subtitle = "配置登录 Cookie 解锁高画质（仅保存在本机）",
            onClick = onOpenCookie,
        )
        Spacer(Modifier.height(10.dp))
        ToolCard(
            icon = { Icon(Icons.Filled.DeleteSweep, null, tint = MaterialTheme.colorScheme.primary) },
            title = "清理下载缓存",
            subtitle = clearedAt?.let { "已清理（$it）" } ?: "清除下载过程中的临时文件",
            onClick = {
                File(context.cacheDir, "bili_download").deleteRecursively()
                File(context.cacheDir, "ytdlp_download").deleteRecursively()
                clearedAt = System.currentTimeMillis()
            },
        )
    }
}

@Composable
private fun ToolCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onClick != null) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
