package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.AppProject
import com.example.model.ExportPlatform
import com.example.model.ProjectFileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object MultiPlatformExporter {

    fun filesForPlatform(project: AppProject, platform: ExportPlatform): List<ProjectFileEntry> =
        when (platform) {
            ExportPlatform.ANDROID -> PlatformTemplates.androidFiles(project)
            ExportPlatform.WINDOWS -> PlatformTemplates.windowsFiles(project)
            ExportPlatform.IOS -> PlatformTemplates.iosFiles(project)
            ExportPlatform.KAIOS -> PlatformTemplates.kaiosFiles(project)
            ExportPlatform.MACOS -> PlatformTemplates.macosFiles(project)
            ExportPlatform.ALL_BUNDLE -> {
                val kaiosPrefixed = PlatformTemplates.kaiosFiles(project).map {
                    it.copy(path = "kaios/${it.path}")
                }
                val rootReadme = ProjectFileEntry(
                    path = "README.md",
                    language = "markdown",
                    content = """
                        # ${project.appName} — Multi-Platform Bundle

                        ${project.summary}

                        Exported by **AppForge AI** (Revision v${project.revision})

                        ## Included Platforms
                        - `android/` — Android Studio & GitHub Actions APK project
                        - `windows/` — Electron / Tauri / standalone Edge desktop app
                        - `ios/` — XcodeGen + SwiftUI WKWebView iOS project
                        - `kaios/` — Installable KaiOS 2.5 / 3.0 packaged web app
                        - `macos/` — XcodeGen + SwiftUI Cocoa macOS `.dmg` project
                    """.trimIndent()
                )
                listOf(rootReadme) +
                    PlatformTemplates.androidFiles(project) +
                    PlatformTemplates.windowsFiles(project) +
                    PlatformTemplates.iosFiles(project) +
                    kaiosPrefixed +
                    PlatformTemplates.macosFiles(project)
            }
        }

    fun suggestedFileName(project: AppProject, platform: ExportPlatform): String =
        "${project.slug}-v${project.revision}-${platform.fileSuffix}"

    fun buildPreviewHtml(project: AppProject): String =
        PlatformTemplates.buildStandaloneHtml(project, includeCsp = true)

    private fun writeZip(outputStream: OutputStream, files: List<ProjectFileEntry>) {
        ZipOutputStream(outputStream.buffered()).use { zip ->
            for (entry in files) {
                zip.putNextEntry(ZipEntry(entry.path))
                zip.write(entry.content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    suspend fun exportToUri(
        context: Context,
        targetUri: Uri,
        project: AppProject,
        platform: ExportPlatform
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val files = filesForPlatform(project, platform)
            val stream = context.contentResolver.openOutputStream(targetUri)
                ?: throw IllegalStateException("Could not open destination file for writing.")
            stream.use { writeZip(it, files) }
            files.size
        }
    }

    suspend fun createShareIntent(
        context: Context,
        project: AppProject,
        platform: ExportPlatform
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val files = filesForPlatform(project, platform)
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val zipFile = File(exportsDir, suggestedFileName(project, platform))
            zipFile.outputStream().use { writeZip(it, files) }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                zipFile
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "${project.appName} — ${platform.displayName}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Exported from AppForge AI: ${project.appName} (${platform.displayName})"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}
