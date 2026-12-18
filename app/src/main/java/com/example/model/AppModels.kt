package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AppProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appName: String = "",
    val slug: String = "my-app",
    val packageId: String = "com.appforge.myapp",
    val summary: String = "",
    val category: String = "Utility",
    val version: String = "1.0.0",
    val accentHex: String = "#22D3EE",
    val features: List<String> = emptyList(),
    val htmlApp: String = "",
    val cssStyles: String = "",
    val jsLogic: String = "",
    val revision: Long = 1L,
    val exportedPlatforms: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val revisionTag: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class GeneratedAppPayload(
    val appName: String,
    val slug: String,
    val packageId: String,
    val summary: String,
    val category: String,
    val accentHex: String,
    val features: List<String>,
    val assistantReply: String,
    val htmlApp: String,
    val cssStyles: String,
    val jsLogic: String
)

enum class ExportPlatform(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val outputHint: String,
    val fileSuffix: String,
    val subtitleBn: String
) {
    ANDROID(
        id = "android",
        displayName = "Android APK",
        shortBadge = "APK",
        outputHint = "Gradle + Kotlin + WebView APK project",
        fileSuffix = "android-apk-project.zip",
        subtitleBn = "Android Studio ও GitHub Actions দিয়ে .apk বিল্ড রেডি"
    ),
    WINDOWS(
        id = "windows",
        displayName = "Windows App",
        shortBadge = "WIN",
        outputHint = "Tauri / Electron / Edge App launcher",
        fileSuffix = "windows-app-package.zip",
        subtitleBn = "EXE/MSIX বিল্ড কনফিগ ও ডাবল-ক্লিক লঞ্চার"
    ),
    IOS(
        id = "ios",
        displayName = "iOS App",
        shortBadge = "iOS",
        outputHint = "Xcode SwiftUI + WKWebView IPA project",
        fileSuffix = "ios-swiftui-project.zip",
        subtitleBn = "XcodeGen ও SwiftUI সোর্স কোড (.ipa বিল্ড)"
    ),
    KAIOS(
        id = "kaios",
        displayName = "KaiOS App",
        shortBadge = "KAI",
        outputHint = "Installable KaiOS v2/v3 packaged ZIP",
        fileSuffix = "kaios-packaged-app.zip",
        subtitleBn = "manifest.webapp ও D-Pad সাপোর্টসহ সরাসরি ইনস্টলযোগ্য"
    ),
    MACOS(
        id = "macos",
        displayName = "macOS App",
        shortBadge = "MAC",
        outputHint = "SwiftUI Cocoa + DMG build scripts",
        fileSuffix = "macos-swiftui-project.zip",
        subtitleBn = "নেটিভ ম্যাক মেনুবার ও .dmg বিল্ড স্ক্রিপ্ট"
    ),
    ALL_BUNDLE(
        id = "all",
        displayName = "All 5 Platforms",
        shortBadge = "ALL",
        outputHint = "Android + Windows + iOS + KaiOS + macOS",
        fileSuffix = "all-5-platforms-bundle.zip",
        subtitleBn = "৫টি প্ল্যাটফর্মের সব ফাইল একসাথে একটি ZIP প্যাকেজে"
    );

    companion object {
        val individualPlatforms = listOf(ANDROID, WINDOWS, IOS, KAIOS, MACOS)
    }
}

enum class PreviewDevice(
    val label: String,
    val aspectLabel: String
) {
    ANDROID("Android", "9:19"),
    IOS("iOS", "9:19.5"),
    KAIOS("KaiOS", "240×320"),
    WINDOWS("Windows", "16:10"),
    MACOS("macOS", "16:10")
}

data class ProjectFileEntry(
    val path: String,
    val content: String,
    val language: String
)

enum class StudioTab(val label: String) {
    CHAT("চ্যাট"),
    PREVIEW("প্রিভিউ"),
    EXPORT("এক্সপোর্ট")
}

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data class Generating(val statusMessage: String, val receivedChars: Int = 0) : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

sealed interface ProjectsUiState {
    data object Loading : ProjectsUiState
    data class Success(val projects: List<AppProject>) : ProjectsUiState
    data class Error(val message: String) : ProjectsUiState
}
