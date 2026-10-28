package com.videodownloader.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.videodownloader.app.data.local.BiliCookie
import com.videodownloader.app.data.local.CookieStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookieScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var sessData by remember { mutableStateOf("") }
    var biliJct by remember { mutableStateOf("") }
    var buvid3 by remember { mutableStateOf("") }
    var buvid4 by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val c = CookieStore.read(context)
        sessData = c.sessData
        biliJct = c.biliJct
        buvid3 = c.buvid3
        buvid4 = c.buvid4
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cookie 设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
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
            Text(
                "Cookie 仅保存在本机，不会上传到任何第三方服务器。登录后按 F12 从浏览器复制对应字段值即可。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            CookieField("SESSDATA", sessData) { sessData = it }
            CookieField("bili_jct", biliJct) { biliJct = it }
            CookieField("buvid3", buvid3) { buvid3 = it }
            CookieField("buvid4", buvid4) { buvid4 = it }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    CookieStore.save(context, BiliCookie(sessData, biliJct, buvid3, buvid4))
                    Toast.makeText(context, "Cookie 已保存", Toast.LENGTH_SHORT).show()
                    onBack()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("保存") }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    CookieStore.clear(context)
                    sessData = ""; biliJct = ""; buvid3 = ""; buvid4 = ""
                    Toast.makeText(context, "Cookie 已清除", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("清除") }
        }
    }
}

@Composable
private fun CookieField(label: String, value: String, onChange: (String) -> Unit) {
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
    )
}