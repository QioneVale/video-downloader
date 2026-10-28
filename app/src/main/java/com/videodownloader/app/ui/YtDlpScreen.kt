package com.videodownloader.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.videodownloader.app.ytdlp.YtDlpViewModel
import com.videodownloader.app.ytdlp.YtFormat

/**
 * 「全网下载」页面：粘贴任意站点链接（YouTube / 抖音 / Twitter / B站番剧等），
 * 通过 yt-dlp 引擎解析并下载。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YtDlpScreen(
    onBack: () -> Unit,
    onPlay: (String) -> Unit,
    vm: YtDlpViewModel = viewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("全网下载") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("返回") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            OutlinedTextField(
                value = state.input,
                onValueChange = vm::onInputChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("任意视频链接（YouTube / 抖音 / B站番剧…）") },
                singleLine = true,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = vm::parse,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading,
            ) {
                Text(if (state.isLoading) "解析中…" else "解析")
            }

            state.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            state.info?.let { info ->
                Spacer(Modifier.height(16.dp))
                Text(
                    info.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildString {
                    info.uploader?.let { append(it) }
                    info.duration?.let { append(if (isNotEmpty()) " · " else "").append("${it / 60}:${(it % 60).toString().padStart(2, '0')}") }
                }
                if (meta.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text("格式选择", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                FormatSelector(
                    formats = info.formats.filter { it.isMerged }.ifEmpty { info.formats },
                    selected = state.selectedFormat,
                    onSelect = vm::selectFormat,
                )
                Spacer(Modifier.height(16.dp))

                if (state.status.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(state.status, style = MaterialTheme.typography.bodyMedium)
                        if (state.speedText.isNotEmpty()) {
                            Text(
                                state.speedText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (state.progress > 0f && state.status != "完成") {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }

                Button(
                    onClick = vm::download,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.selectedFormat != null &&
                        state.status != "下载中" && state.status != "处理中",
                ) {
                    Text(if (state.status == "下载中" || state.status == "处理中") "下载中…" else "下载")
                }

                if (state.status == "完成" && state.outputUri != null) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onPlay(state.outputUri!!) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("播放") }
                }
            }
        }
    }
}

@Composable
private fun FormatSelector(
    formats: List<YtFormat>,
    selected: YtFormat?,
    onSelect: (YtFormat) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(selected?.label ?: "选择格式", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            formats.forEach { f ->
                DropdownMenuItem(
                    text = { Text(f.label) },
                    onClick = { onSelect(f); expanded = false },
                )
            }
        }
    }
}
