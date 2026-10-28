package com.videodownloader.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.videodownloader.app.download.ContentType

/**
 * 「视频信息」底部弹窗：清晰度 / 子集 / 类型 / 音质 / 内容类型 / 编码选择 + 加入缓存。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoInfoSheet(
    vm: MainViewModel,
    onPlay: (String) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()

    ModalBottomSheet(onDismissRequest = vm::dismissSheet) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "视频信息",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))

            if (state.hint.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            RoundedCornerShape(10.dp),
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(state.hint, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(14.dp))
            }

            Text(
                state.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))

            // ---- 视频清晰度 ----
            OptionRow(
                icon = Icons.Filled.Tune,
                label = "视频清晰度",
                value = state.selectedQuality?.label ?: "—",
                visible = state.contentType != ContentType.AUDIO_ONLY,
            ) { close ->
                DropdownMenu(expanded = true, onDismissRequest = close) {
                    state.qualities.forEach { q ->
                        DropdownMenuItem(
                            text = { Text(q.label) },
                            onClick = { vm.selectQuality(q); close() },
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))

            // ---- 缓存的子集 ----
            OptionRow(
                icon = Icons.Filled.GridView,
                label = "缓存的子集",
                value = state.selectedEpisode?.label?.take(12) ?: "—",
            ) { close ->
                DropdownMenu(expanded = true, onDismissRequest = close) {
                    state.episodes.forEach { ep ->
                        DropdownMenuItem(
                            text = { Text(ep.label, maxLines = 1) },
                            onClick = { vm.selectEpisode(ep); close() },
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))

            // ---- 缓存的类型（一期固定 MP4）----
            OptionRow(
                icon = Icons.Filled.CloudDownload,
                label = "缓存的类型",
                value = "MP4",
                visible = state.contentType != ContentType.AUDIO_ONLY,
                clickable = false,
            ) { }
            Spacer(Modifier.height(4.dp))

            // ---- 缓存的音质 ----
            OptionRow(
                icon = Icons.Filled.Waves,
                label = "缓存的音质",
                value = state.selectedAudio?.label ?: "—",
                visible = state.contentType != ContentType.VIDEO_ONLY,
            ) { close ->
                DropdownMenu(expanded = true, onDismissRequest = close) {
                    state.audios.forEach { a ->
                        DropdownMenuItem(
                            text = { Text(a.label) },
                            onClick = { vm.selectAudio(a); close() },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            // ---- 内容类型单选 ----
            RadioRow(
                options = listOf(
                    "音视频" to ContentType.AV_WITH_AUDIO,
                    "仅音频" to ContentType.AUDIO_ONLY,
                    "仅视频" to ContentType.VIDEO_ONLY,
                ),
                selected = state.contentType,
                onSelect = vm::selectContentType,
            )
            Spacer(Modifier.height(6.dp))

            // ---- 编码单选 ----
            if (state.contentType != ContentType.AUDIO_ONLY && state.codecs.size > 1) {
                RadioRow(
                    options = state.codecs.map { it.label to it },
                    selected = state.selectedCodec,
                    onSelect = vm::selectCodec,
                )
                Spacer(Modifier.height(6.dp))
            }

            state.error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = vm::addToCache,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) { Text("加入缓存", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** 带图标的选项行：左侧图标+标签，右侧当前值+箭头，整行点击弹菜单 */
@Composable
private fun OptionRow(
    icon: ImageVector,
    label: String,
    value: String,
    visible: Boolean = true,
    clickable: Boolean = true,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    if (!visible) return
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = clickable) { expanded = true }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.size(12.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.weight(1f))
            Text(value, color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.size(6.dp))
            Text("›", color = Color.Gray, style = MaterialTheme.typography.titleMedium)
        }
        if (clickable) {
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                menu { expanded = false }
            }
        }
    }
}

@Composable
private fun <T> RadioRow(
    options: List<Pair<String, T>>,
    selected: T?,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (labelText, value) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(end = 14.dp)
                    .clickable { onSelect(value) },
            ) {
                RadioButton(
                    selected = selected == value,
                    onClick = { onSelect(value) },
                )
                Text(labelText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
