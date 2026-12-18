package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.SettingsCell
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.export.MultiPlatformExporter
import com.example.model.AppProject
import com.example.model.ExportPlatform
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

@Composable
fun ExportPane(
    project: AppProject,
    isExporting: Boolean,
    onSaveZip: (ExportPlatform) -> Unit,
    onShareZip: (ExportPlatform) -> Unit,
    onInspectFiles: (ExportPlatform) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Featured All-5-Platforms Export Bundle
        item {
            val allFilesCount = remember(project.id, project.revision) {
                MultiPlatformExporter.filesForPlatform(project, ExportPlatform.ALL_BUNDLE).size
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(listOf(ElectricCyan, StudioIndigo))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Archive,
                                contentDescription = null,
                                tint = ObsidianCanvas,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.export_all_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "APK + Windows + iOS + KaiOS + macOS • $allFilesCount টি ফাইল",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricCyan
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = ExportPlatform.ALL_BUNDLE.subtitleBn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveZip(ExportPlatform.ALL_BUNDLE) },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianCanvas
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_all_button")
                        ) {
                            if (isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ObsidianCanvas
                                )
                            } else {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.export_save_zip), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Surface(
                            onClick = { onShareZip(ExportPlatform.ALL_BUNDLE) },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(12.dp),
                            color = SlateSurfaceHigh,
                            border = BorderStroke(1.dp, SlateBorder)
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.export_share),
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "আলাদা প্ল্যাটফর্ম ফাইল এক্সপোর্ট",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(ExportPlatform.individualPlatforms) { platform ->
            val fileCount = remember(project.id, project.revision, platform) {
                MultiPlatformExporter.filesForPlatform(project, platform).size
            }
            val exported = platform.id in project.exportedPlatforms
            val (icon, accent) = platformVisuals(platform)

            PlatformExportCard(
                platform = platform,
                icon = icon,
                accent = accent,
                fileCount = fileCount,
                exported = exported,
                isExporting = isExporting,
                onSaveZip = { onSaveZip(platform) },
                onShareZip = { onShareZip(platform) },
                onInspect = { onInspectFiles(platform) }
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateSurfaceHigh,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "টিপস: প্রতিটি ZIP প্যাকেজে সম্পূর্ণ সোর্স কোড ও বিল্ড স্ক্রিপ্ট থাকে। KaiOS ZIP সরাসরি WebIDE / KaiOS ডিভাইসে ইনস্টলযোগ্য, আর Android/Windows/iOS/macOS প্রজেক্টগুলো নিজ নিজ SDK দিয়ে বিল্ড করা যাবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

private fun platformVisuals(platform: ExportPlatform): Pair<ImageVector, Color> = when (platform) {
    ExportPlatform.ANDROID -> Icons.Rounded.PhoneAndroid to ExportEmerald
    ExportPlatform.WINDOWS -> Icons.Rounded.DesktopWindows to WindowsSky
    ExportPlatform.IOS -> Icons.Rounded.PhoneIphone to StudioIndigo
    ExportPlatform.KAIOS -> Icons.Rounded.SettingsCell to KaiosAmber
    ExportPlatform.MACOS -> Icons.Rounded.LaptopMac to MacosRose
    ExportPlatform.ALL_BUNDLE -> Icons.Rounded.Archive to ElectricCyan
}

@Composable
private fun PlatformExportCard(
    platform: ExportPlatform,
    icon: ImageVector,
    accent: Color,
    fileCount: Int,
    exported: Boolean,
    isExporting: Boolean,
    onSaveZip: () -> Unit,
    onShareZip: () -> Unit,
    onInspect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, if (exported) accent.copy(alpha = 0.55f) else SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = platform.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (exported) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Exported",
                                tint = ExportEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "$fileCount টি ফাইল • ${platform.outputHint}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                IconButton(
                    onClick = onInspect,
                    modifier = Modifier.testTag("inspect_${platform.id}_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = stringResource(R.string.inspect_files),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = platform.subtitleBn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onSaveZip,
                    enabled = !isExporting,
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_${platform.id}_button")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.export_save_zip), style = MaterialTheme.typography.labelMedium, color = accent)
                    }
                }
                Surface(
                    onClick = onShareZip,
                    enabled = !isExporting,
                    shape = RoundedCornerShape(12.dp),
                    color = SlateSurfaceHigh,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.weight(0.6f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.export_share),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(stringResource(R.string.export_share), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
