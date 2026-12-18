package com.example.data

import android.util.Log
import com.example.model.AppProject
import com.example.model.GeneratedAppPayload
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiAppBuilderService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val SYSTEM_INSTRUCTION_TEXT = """
You are AppForge AI, a senior cross-platform app architect and developer.
The user describes an app idea in Bengali, English, or Banglish. You design and generate a complete, REAL, WORKING, interactive single-page web application (HTML body markup, CSS, and vanilla ES6 JavaScript) that runs 100% offline inside:
- Android APK (WebView)
- Windows Desktop (Electron/Tauri/Edge App)
- iOS IPA (SwiftUI WKWebView)
- KaiOS feature phone (240x320 screen, D-Pad ArrowUp/ArrowDown/ArrowLeft/ArrowRight/Enter keyboard navigation)
- macOS App (SwiftUI Cocoa WKWebView)

Strict engineering rules:
1. NEVER use external CDNs, external fonts, external images, fetch() API calls, or remote URLs. Everything must work completely offline.
2. Put ONLY the inner body HTML markup inside `htmlApp` (no <!DOCTYPE>, no <html>, no <head>, no <script>, no <style>).
3. Put clean, modern, mobile-first responsive CSS inside `cssStyles`. Include dark, high-contrast styling (deep slate background or matching the requested theme) AND a compact `@media (max-width: 280px)` rule so it looks sharp on KaiOS 240x320 screens too!
4. Put clean, bug-free vanilla JavaScript inside `jsLogic`. Include `localStorage` persistence (wrapped in try/catch) so user inputs survive reloads, interactive event handlers (no dead buttons!), and keyboard navigation support (`Enter` / `ArrowUp` / `ArrowDown` for KaiOS D-pad).
5. Keep `htmlApp`, `cssStyles`, and `jsLogic` concise yet genuinely rich and functional (aim for ~4-12 KB total across the three fields) so generation stays fast and never truncates.
6. Reply in `assistantReply` in the same language the user wrote in (natural Bengali if user wrote Bengali), briefly describing what you built or updated in 1-3 friendly sentences.
7. Set `accentHex` to a valid 6-digit hex color like `#22D3EE` or `#10B981`.
8. Set `slug` to lowercase ASCII letters, numbers, and hyphens only (e.g. `daily-expense-tracker`).
9. Set `packageId` to valid reverse-DNS lowercase like `com.appforge.expensetracker`.
10. Provide 3 to 6 concise feature labels in `features`.
"""

class AiAppBuilderService {

    private val appSchema = Schema.obj(
        properties = mapOf(
            "appName" to Schema.string(description = "Short human-friendly app title"),
            "slug" to Schema.string(description = "Lowercase ASCII hyphenated slug for filenames"),
            "packageId" to Schema.string(description = "Reverse-DNS package ID e.g. com.appforge.todo"),
            "summary" to Schema.string(description = "1-2 sentence description of the app"),
            "category" to Schema.string(description = "Short category like Productivity, Finance, Utility, Education, Game"),
            "accentHex" to Schema.string(description = "Primary 6-digit hex color starting with #"),
            "features" to Schema.array(
                items = Schema.string(),
                description = "3 to 6 concise key features implemented in the app"
            ),
            "assistantReply" to Schema.string(description = "Friendly reply in user language summarizing what was built"),
            "htmlApp" to Schema.string(description = "Complete inner HTML body markup only, no html/head/script/style tags"),
            "cssStyles" to Schema.string(description = "Self-contained responsive CSS including KaiOS max-width 280px support"),
            "jsLogic" to Schema.string(description = "Complete working vanilla ES6 JavaScript with interactivity and localStorage")
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = appSchema
        // Shared with internal thinking tokens; 8192 prevents truncation for HTML/CSS/JS payloads.
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val sharedSystemInstruction = content {
        text(SYSTEM_INSTRUCTION_TEXT)
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateApp(
        prompt: String,
        existingProject: AppProject? = null,
        onProgress: (status: String, receivedChars: Int) -> Unit
    ): GeneratedAppPayload {
        val fullPrompt = if (existingProject == null) {
            """
            Build a complete, working cross-platform app from this user idea:
            "$prompt"
            Make sure every button, input, and view works interactively offline.
            """.trimIndent()
        } else {
            """
            Update and improve the existing app based on this user request:
            "$prompt"

            Current App Info:
            - Name: ${existingProject.appName}
            - Slug: ${existingProject.slug}
            - Package ID: ${existingProject.packageId}
            - Category: ${existingProject.category}
            - Accent: ${existingProject.accentHex}

            Current HTML:
            ${existingProject.htmlApp.take(20000)}

            Current CSS:
            ${existingProject.cssStyles.take(15000)}

            Current JS:
            ${existingProject.jsLogic.take(20000)}

            Return the complete updated app JSON preserving existing working features unless asked to remove them.
            """.trimIndent()
        }

        onProgress(
            if (existingProject == null) "AI অ্যাপ ব্লুপ্রিন্ট ও কোড তৈরি করছে..." else "AI অ্যাপটি আপডেট করছে...",
            0
        )

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgress("কোড জেনারেট হচ্ছে (${buffer.length} chars)...", buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI empty response returned. Please try again.")
        }

        return parseGeneratedJson(jsonText)
    }

    private fun parseGeneratedJson(rawJson: String): GeneratedAppPayload {
        val json = JSONObject(rawJson)
        val featuresArr = json.optJSONArray("features")
        val features = buildList {
            if (featuresArr != null) {
                for (i in 0 until featuresArr.length()) {
                    val value = featuresArr.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }
        return GeneratedAppPayload(
            appName = json.optString("appName", "My App").ifBlank { "My App" },
            slug = json.optString("slug", "my-app").ifBlank { "my-app" },
            packageId = json.optString("packageId", "com.appforge.myapp").ifBlank { "com.appforge.myapp" },
            summary = json.optString("summary", ""),
            category = json.optString("category", "Utility").ifBlank { "Utility" },
            accentHex = json.optString("accentHex", "#22D3EE").ifBlank { "#22D3EE" },
            features = features,
            assistantReply = json.optString("assistantReply", "অ্যাপ তৈরি হয়ে গেছে!"),
            htmlApp = json.optString("htmlApp", ""),
            cssStyles = json.optString("cssStyles", ""),
            jsLogic = json.optString("jsLogic", "")
        )
    }
}
