package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.export.MultiPlatformExporter
import com.example.model.AiGenerationState
import com.example.model.AppProject
import com.example.model.ChatMessage
import com.example.model.ExportPlatform
import com.example.model.PreviewDevice
import com.example.model.ProjectFileEntry
import com.example.model.StudioTab
import com.example.ui.components.BuilderChatPane
import com.example.ui.components.CodeViewerSheet
import com.example.ui.components.ExportPane
import com.example.ui.components.LivePreviewPane
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderStudioScreen(
    project: AppProject,
    activeTab: StudioTab,
    messages: List<ChatMessage>,
    previewDevice: PreviewDevice,
    aiState: AiGenerationState,
    isExporting: Boolean,
    onBack: () -> Unit,
    onSelectTab: (StudioTab) -> Unit,
    onSelectPreviewDevice: (PreviewDevice) -> Unit,
    onRefineApp: (String) -> Unit,
    onClearAiError: () -> Unit,
    onExportToUri: (android.net.Uri, ExportPlatform) -> Unit,
    onSharePlatform: (ExportPlatform) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var pendingSavePlatform by remember { mutableStateOf<ExportPlatform?>(null) }

    var inspectingPlatform by remember { mutableStateOf<ExportPlatform?>(null) }
    var inspectingFiles by remember { mutableStateOf<List<ProjectFileEntry>>(emptyList()) }
    var selectedCodeFile by remember { mutableStateOf<ProjectFileEntry?>(null) }

    val saveZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val platform = pendingSavePlatform
        pendingSavePlatform = null
        if (uri != null && platform != null) {
            onExportToUri(uri, platform)
        }
    }

    BackHandler(onBack = onBack)

    val handleSaveZip: (ExportPlatform) -> Unit = { platform ->
        pendingSavePlatform = platform
        val fileName = MultiPlatformExporter.suggestedFileName(project, platform)
        saveZipLauncher.launch(fileName)
    }

    val handleInspectFiles: (ExportPlatform) -> Unit = { platform ->
        val files = MultiPlatformExporter.filesForPlatform(project, platform)
        inspectingPlatform = platform
        inspectingFiles = files
        selectedCodeFile = files.firstOrNull()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianCanvas,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SlateSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("studio_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to projects"
                            )
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = project.appName,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${project.category} • ${project.packageId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SlateSurfaceHigh
                            ) {
                                Text(
                                    text = "v${project.revision}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SlateSurface,
                        tonalElevation = 0.dp
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            val icon = when (tab) {
                                StudioTab.CHAT -> if (selected) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline
                                StudioTab.PREVIEW -> if (selected) Icons.Rounded.PlayArrow else Icons.Outlined.PlayArrow
                                StudioTab.EXPORT -> if (selected) Icons.Rounded.Download else Icons.Outlined.Download
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        StudioTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            val icon = when (tab) {
                                StudioTab.CHAT -> if (selected) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline
                                StudioTab.PREVIEW -> if (selected) Icons.Rounded.PlayArrow else Icons.Outlined.PlayArrow
                                StudioTab.EXPORT -> if (selected) Icons.Rounded.Download else Icons.Outlined.Download
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(ObsidianCanvas)
                ) {
                    when (activeTab) {
                        StudioTab.CHAT -> BuilderChatPane(
                            messages = messages,
                            aiState = aiState,
                            onSendInstruction = onRefineApp,
                            onClearError = onClearAiError
                        )

                        StudioTab.PREVIEW -> LivePreviewPane(
                            project = project,
                            selectedDevice = previewDevice,
                            onSelectDevice = onSelectPreviewDevice
                        )

                        StudioTab.EXPORT -> ExportPane(
                            project = project,
                            isExporting = isExporting,
                            onSaveZip = handleSaveZip,
                            onShareZip = onSharePlatform,
                            onInspectFiles = handleInspectFiles
                        )
                    }
                }
            }
        }
    }

    val activeInspect = inspectingPlatform
    val activeFile = selectedCodeFile
    if (activeInspect != null && activeFile != null && inspectingFiles.isNotEmpty()) {
        CodeViewerSheet(
            title = "${project.appName} — ${activeInspect.displayName}",
            files = inspectingFiles,
            selectedFile = activeFile,
            onSelectFile = { selectedCodeFile = it },
            onCopied = { onShowMessage("কোড কপি করা হয়েছে!") },
            onDismiss = {
                inspectingPlatform = null
                inspectingFiles = emptyList()
                selectedCodeFile = null
            }
        )
    }
}
