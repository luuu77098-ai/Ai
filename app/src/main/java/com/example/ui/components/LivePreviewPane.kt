package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsCell
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.export.MultiPlatformExporter
import com.example.model.AppProject
import com.example.model.PreviewDevice
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ExportEmerald
import com.example.ui.theme.KaiosAmber
import com.example.ui.theme.MacosRose
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.StudioIndigo
import com.example.ui.theme.WindowsSky

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LivePreviewPane(
    project: AppProject,
    selectedDevice: PreviewDevice,
    onSelectDevice: (PreviewDevice) -> Unit
) {
    var reloadNonce by remember { mutableIntStateOf(0) }
    val previewHtml = remember(project.htmlApp, project.cssStyles, project.jsLogic, project.appName, project.accentHex) {
        MultiPlatformExporter.buildPreviewHtml(project)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Device switcher bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreviewDevice.entries.forEach { device ->
                val isSelected = device == selectedDevice
                val (icon, tint) = when (device) {
                    PreviewDevice.ANDROID -> Icons.Rounded.PhoneAndroid to ExportEmerald
                    PreviewDevice.IOS -> Icons.Rounded.PhoneIphone to StudioIndigo
                    PreviewDevice.KAIOS -> Icons.Rounded.SettingsCell to KaiosAmber
                    PreviewDevice.WINDOWS -> Icons.Rounded.DesktopWindows to WindowsSky
                    PreviewDevice.MACOS -> Icons.Rounded.LaptopMac to MacosRose
                }
                Surface(
                    onClick = { onSelectDevice(device) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) tint.copy(alpha = 0.16f) else SlateSurface,
                    border = BorderStroke(1.dp, if (isSelected) tint else SlateBorder),
                    modifier = Modifier.testTag("preview_device_${device.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = device.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) tint else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            IconButton(
                onClick = { reloadNonce++ },
                modifier = Modifier.testTag("reload_preview_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reload live preview",
                    tint = ElectricCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Device Frame + Sandboxed Live WebView
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            when (selectedDevice) {
                PreviewDevice.KAIOS -> {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF1A202E),
                        border = BorderStroke(2.dp, KaiosAmber.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .fillMaxWidth(0.76f)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(SlateBorder)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(240f / 320f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianCanvas)
                            ) {
                                SandboxedPreviewWebView(
                                    html = previewHtml,
                                    nonce = reloadNonce
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Options", style = MaterialTheme.typography.labelSmall, color = KaiosAmber)
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(SlateSurfaceHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("OK", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                                Text("Back", style = MaterialTheme.typography.labelSmall, color = KaiosAmber)
                            }
                        }
                    }
                }

                PreviewDevice.WINDOWS -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateSurface,
                        border = BorderStroke(1.5.dp, WindowsSky.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF1A2233))
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.DesktopWindows,
                                    contentDescription = null,
                                    tint = WindowsSky,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${project.appName} — Windows App",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("—   □   ×", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(modifier = Modifier.fillMaxSize()) {
                                SandboxedPreviewWebView(html = previewHtml, nonce = reloadNonce)
                            }
                        }
                    }
                }

                PreviewDevice.MACOS -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SlateSurface,
                        border = BorderStroke(1.5.dp, MacosRose.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF1C2130))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFF5F57)))
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFEBC2E)))
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF28C840)))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "${project.appName}.app — macOS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(modifier = Modifier.fillMaxSize()) {
                                SandboxedPreviewWebView(html = previewHtml, nonce = reloadNonce)
                            }
                        }
                    }
                }

                PreviewDevice.IOS, PreviewDevice.ANDROID -> {
                    val accent = if (selectedDevice == PreviewDevice.IOS) StudioIndigo else ExportEmerald
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = SlateSurface,
                        border = BorderStroke(2.dp, accent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxSize()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(if (selectedDevice == PreviewDevice.IOS) 84.dp else 18.dp)
                                        .height(if (selectedDevice == PreviewDevice.IOS) 16.dp else 8.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianCanvas)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            ) {
                                SandboxedPreviewWebView(html = previewHtml, nonce = reloadNonce)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(90.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(SlateBorder)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedPreviewWebView(
    html: String,
    nonce: Int
) {
    val contentKey = remember(html, nonce) { "$nonce:${html.hashCode()}" }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.parseColor("#0B0F17"))
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        // Block external navigation inside the offline app preview sandbox
                        return true
                    }
                }
                tag = contentKey
                loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            if (webView.tag != contentKey) {
                webView.tag = contentKey
                webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        }
    )
}
