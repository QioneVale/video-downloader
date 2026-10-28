package com.videodownloader.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.videodownloader.app.ui.CookieScreen
import com.videodownloader.app.ui.DownloadsScreen
import com.videodownloader.app.ui.HomeScreen
import com.videodownloader.app.ui.PlayScreen
import com.videodownloader.app.ui.ProfileScreen
import com.videodownloader.app.ui.ToolScreen
import com.videodownloader.app.ui.YtDlpScreen
import com.videodownloader.app.ui.theme.BiliDownTheme

/** 二级页面（覆盖在 Tab 之上） */
sealed class Overlay {
    data object Cookie : Overlay()
    data object YtDlp : Overlay()
    data class Player(val uri: String) : Overlay()
}

private data class TabItem(
    val label: String,
    val filled: androidx.compose.ui.graphics.vector.ImageVector,
    val outlined: androidx.compose.ui.graphics.vector.ImageVector,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BiliDownTheme {
                MainApp()
            }
        }
    }
}

@Composable
private fun MainApp() {
    val tabs = listOf(
        TabItem("首页", Icons.Filled.Home, Icons.Outlined.Home),
        TabItem("工具", Icons.Filled.Build, Icons.Outlined.Build),
        TabItem("下载", Icons.Filled.Download, Icons.Outlined.Download),
        TabItem("我的", Icons.Filled.Person, Icons.Outlined.Person),
    )
    var tab by remember { mutableStateOf(0) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i && overlay == null,
                        onClick = { tab = i; overlay = null },
                        icon = {
                            Icon(
                                if (tab == i && overlay == null) t.filled else t.outlined,
                                contentDescription = t.label,
                            )
                        },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        when (val o = overlay) {
            null -> when (tab) {
                0 -> HomeScreen(
                    modifier = Modifier.padding(padding),
                    onOpenYtDlp = { overlay = Overlay.YtDlp },
                    onOpenProfile = { tab = 3 },
                    onPlay = { overlay = Overlay.Player(it) },
                )
                1 -> ToolScreen(
                    modifier = Modifier.padding(padding),
                    onOpenCookie = { overlay = Overlay.Cookie },
                )
                2 -> DownloadsScreen(
                    modifier = Modifier.padding(padding),
                    onPlay = { overlay = Overlay.Player(it) },
                )
                else -> ProfileScreen(modifier = Modifier.padding(padding))
            }
            is Overlay.Cookie -> CookieScreen(onBack = { overlay = null })
            is Overlay.YtDlp -> YtDlpScreen(
                onBack = { overlay = null },
                onPlay = { overlay = Overlay.Player(it) },
            )
            is Overlay.Player -> PlayScreen(uri = o.uri, onBack = { overlay = null })
        }
    }
}
