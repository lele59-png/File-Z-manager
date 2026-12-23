package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.JetBrainsMonoFamily

enum class TermuxExtraKey(val label: String, val tag: String) {
    ESC("ESC", "esc"),
    SLASH("/", "slash"),
    MINUS("-", "minus"),
    HOME("HOME", "home"),
    UP("↑", "up"),
    END("END", "end"),
    PGUP("PGUP", "pgup"),
    TAB("TAB", "tab"),
    CTRL("CTRL", "ctrl"),
    ALT("ALT", "alt"),
    LEFT("←", "left"),
    DOWN("↓", "down"),
    RIGHT("→", "right"),
    PGDN("PGDN", "pgdn")
}

private val TermuxKeyBarBg = Color(0xFF0E0E0E)
private val TermuxKeyCapBg = Color(0xFF1A1A1A)
private val TermuxKeyCapBorder = Color(0xFF2D2D2D)
private val TermuxKeyActiveBg = Color(0xFF14532D)
private val TermuxKeyActiveBorder = Color(0xFF22C55E)

@Composable
fun TermuxExtraKeysBar(
    ctrlActive: Boolean,
    altActive: Boolean,
    onKeyPress: (TermuxExtraKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val row1 = listOf(
        TermuxExtraKey.ESC,
        TermuxExtraKey.SLASH,
        TermuxExtraKey.MINUS,
        TermuxExtraKey.HOME,
        TermuxExtraKey.UP,
        TermuxExtraKey.END,
        TermuxExtraKey.PGUP
    )
    val row2 = listOf(
        TermuxExtraKey.TAB,
        TermuxExtraKey.CTRL,
        TermuxExtraKey.ALT,
        TermuxExtraKey.LEFT,
        TermuxExtraKey.DOWN,
        TermuxExtraKey.RIGHT,
        TermuxExtraKey.PGDN
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(TermuxKeyBarBg)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        ExtraKeysRow(
            keys = row1,
            ctrlActive = ctrlActive,
            altActive = altActive,
            onKeyPress = onKeyPress
        )
        ExtraKeysRow(
            keys = row2,
            ctrlActive = ctrlActive,
            altActive = altActive,
            onKeyPress = onKeyPress
        )
    }
}

@Composable
private fun ExtraKeysRow(
    keys: List<TermuxExtraKey>,
    ctrlActive: Boolean,
    altActive: Boolean,
    onKeyPress: (TermuxExtraKey) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        keys.forEach { key ->
            val toggled = (key == TermuxExtraKey.CTRL && ctrlActive) ||
                (key == TermuxExtraKey.ALT && altActive)
            Surface(
                color = if (toggled) TermuxKeyActiveBg else TermuxKeyCapBg,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (toggled) TermuxKeyActiveBorder else TermuxKeyCapBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable { onKeyPress(key) }
                    .testTag("termux_key_${key.tag}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = key.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            fontWeight = if (toggled) FontWeight.Bold else FontWeight.Medium,
                            color = if (toggled) Color(0xFF4ADE80) else Color(0xFFF3F4F6)
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TermuxWebSandboxPreview(
    html: String,
    onConsoleLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    blockNetworkLoads = true
                    domStorageEnabled = false
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    loadWithOverviewMode = true
                    useWideViewPort = true
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean = true
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        consoleMessage?.message()?.let { msg ->
                            onConsoleLog("[JS] $msg")
                        }
                        return true
                    }
                }
                loadDataWithBaseURL("about:blank", html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL("about:blank", html, "text/html", "UTF-8", null)
        },
        modifier = modifier
    )
}
