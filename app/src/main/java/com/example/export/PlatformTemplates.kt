package com.example.export

import com.example.model.AppProject
import com.example.model.ProjectFileEntry

object PlatformTemplates {

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun escapeJson(input: String): String =
        input.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "")

    private fun sanitizeSwiftName(slug: String): String {
        val parts = slug.split("-", "_").filter { it.isNotBlank() }
        val joined = parts.joinToString("") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }.replace(Regex("[^A-Za-z0-9]"), "")
        return if (joined.isBlank() || joined.first().isDigit()) "AppForgeGenerated" else joined
    }

    fun buildStandaloneHtml(project: AppProject, includeCsp: Boolean = true): String {
        val csp = if (includeCsp) {
            """<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; font-src data:;">"""
        } else {
            ""
        }
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              $csp
              <meta name="theme-color" content="${escapeXml(project.accentHex)}" />
              <title>${escapeXml(project.appName)}</title>
              <style>
                * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
                html, body { margin: 0; padding: 0; min-height: 100%; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
                ${project.cssStyles}
              </style>
            </head>
            <body>
              ${project.htmlApp}
              <script>
                (function() {
                  try {
                    ${project.jsLogic}
                  } catch (err) {
                    console.error('App error:', err);
                  }
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    fun androidFiles(project: AppProject): List<ProjectFileEntry> {
        val pkg = project.packageId
        val pkgPath = pkg.replace('.', '/')
        val standalone = buildStandaloneHtml(project, includeCsp = true)
        return listOf(
            ProjectFileEntry(
                path = "android/settings.gradle.kts",
                language = "kotlin",
                content = """
                    rootProject.name = "${escapeJson(project.appName)}"
                    include(":app")
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "android/app/build.gradle.kts",
                language = "kotlin",
                content = """
                    plugins {
                        id("com.android.application")
                        id("org.jetbrains.kotlin.android")
                    }

                    android {
                        namespace = "$pkg"
                        compileSdk = 35
                        defaultConfig {
                            applicationId = "$pkg"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = ${project.revision.coerceAtLeast(1L)}
                            versionName = "${escapeJson(project.version)}"
                        }
                    }

                    dependencies {
                        implementation("androidx.core:core-ktx:1.15.0")
                        implementation("androidx.appcompat:appcompat:1.7.0")
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "android/app/src/main/AndroidManifest.xml",
                language = "xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application
                            android:allowBackup="true"
                            android:label="@string/app_name"
                            android:theme="@android:style/Theme.DeviceDefault.NoActionBar">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "android/app/src/main/res/values/strings.xml",
                language = "xml",
                content = """
                    <resources>
                        <string name="app_name">${escapeXml(project.appName)}</string>
                    </resources>
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "android/app/src/main/java/$pkgPath/MainActivity.kt",
                language = "kotlin",
                content = """
                    package $pkg

                    import android.annotation.SuppressLint
                    import android.app.Activity
                    import android.os.Bundle
                    import android.webkit.WebView
                    import android.webkit.WebViewClient

                    class MainActivity : Activity() {
                        @SuppressLint("SetJavaScriptEnabled")
                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            val webView = WebView(this).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                webViewClient = WebViewClient()
                                loadUrl("file:///android_asset/index.html")
                            }
                            setContentView(webView)
                        }
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "android/app/src/main/assets/index.html",
                language = "html",
                content = standalone
            ),
            ProjectFileEntry(
                path = "android/.github/workflows/build-apk.yml",
                language = "yaml",
                content = """
                    name: Build Android APK
                    on: [workflow_dispatch, push]
                    jobs:
                      build:
                        runs-on: ubuntu-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/setup-java@v4
                            with:
                              distribution: temurin
                              java-version: 17
                          - uses: gradle/actions/setup-gradle@v4
                          - run: gradle assembleDebug
                          - uses: actions/upload-artifact@v4
                            with:
                              name: ${project.slug}-debug-apk
                              path: app/build/outputs/apk/debug/*.apk
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "android/README.md",
                language = "markdown",
                content = """
                    # ${project.appName} — Android APK Project

                    ${project.summary}

                    - Package ID: `$pkg`
                    - Version: `${project.version}` (Rev ${project.revision})
                    - Generated by AppForge AI

                    ## How to Build APK
                    1. Open the `android/` folder in Android Studio, OR push to GitHub to trigger `.github/workflows/build-apk.yml`.
                    2. Run `./gradlew assembleDebug` (or Build → Build APK(s) in Android Studio).
                """.trimIndent()
            )
        )
    }

    fun windowsFiles(project: AppProject): List<ProjectFileEntry> {
        val standalone = buildStandaloneHtml(project, includeCsp = false)
        return listOf(
            ProjectFileEntry(
                path = "windows/package.json",
                language = "json",
                content = """
                    {
                      "name": "${escapeJson(project.slug)}",
                      "version": "${escapeJson(project.version)}",
                      "description": "${escapeJson(project.summary)}",
                      "main": "main.js",
                      "scripts": {
                        "start": "electron .",
                        "dist": "electron-builder --win portable nsis"
                      },
                      "build": {
                        "appId": "${escapeJson(project.packageId)}",
                        "productName": "${escapeJson(project.appName)}",
                        "win": { "target": ["nsis", "portable"] }
                      },
                      "devDependencies": {
                        "electron": "^34.0.0",
                        "electron-builder": "^25.1.8"
                      }
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "windows/main.js",
                language = "javascript",
                content = """
                    const { app, BrowserWindow } = require('electron');
                    const path = require('path');

                    function createWindow() {
                      const win = new BrowserWindow({
                        width: 1024,
                        height: 700,
                        title: '${escapeJson(project.appName)}',
                        autoHideMenuBar: true,
                        webPreferences: {
                          contextIsolation: true,
                          nodeIntegration: false
                        }
                      });
                      win.loadFile(path.join(__dirname, 'web', 'index.html'));
                    }

                    app.whenReady().then(createWindow);
                    app.on('window-all-closed', () => {
                      if (process.platform !== 'darwin') app.quit();
                    });
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "windows/tauri.conf.json",
                language = "json",
                content = """
                    {
                      "productName": "${escapeJson(project.appName)}",
                      "version": "${escapeJson(project.version)}",
                      "identifier": "${escapeJson(project.packageId)}",
                      "build": {
                        "frontendDist": "./web"
                      },
                      "app": {
                        "windows": [
                          {
                            "title": "${escapeJson(project.appName)}",
                            "width": 1024,
                            "height": 700
                          }
                        ]
                      }
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "windows/Launch-Windows-App.bat",
                language = "batch",
                content = """
                    @echo off
                    title ${project.appName}
                    set APP_PATH=%~dp0web\index.html
                    start "" msedge --app="file:///%APP_PATH:\=/%" --window-size=480,760
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "windows/build-windows.ps1",
                language = "powershell",
                content = """
                    Write-Host "Building ${project.appName} for Windows..." -ForegroundColor Cyan
                    npm install
                    npm run dist
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "windows/web/index.html",
                language = "html",
                content = standalone
            ),
            ProjectFileEntry(
                path = "windows/web/styles.css",
                language = "css",
                content = project.cssStyles
            ),
            ProjectFileEntry(
                path = "windows/web/app.js",
                language = "javascript",
                content = project.jsLogic
            ),
            ProjectFileEntry(
                path = "windows/README.md",
                language = "markdown",
                content = """
                    # ${project.appName} — Windows App Package

                    ${project.summary}

                    ## Instant Launch (Zero Install)
                    Double-click `Launch-Windows-App.bat` to open as a standalone Windows app window using Edge WebView.

                    ## Build Standalone .EXE Installer
                    Run `build-windows.ps1` (requires Node.js LTS) to compile a Windows portable `.exe` and NSIS installer via Electron Builder, or use `tauri.conf.json` with Tauri v2.
                """.trimIndent()
            )
        )
    }

    fun iosFiles(project: AppProject): List<ProjectFileEntry> {
        val swiftName = sanitizeSwiftName(project.slug)
        val standalone = buildStandaloneHtml(project, includeCsp = true)
        return listOf(
            ProjectFileEntry(
                path = "ios/project.yml",
                language = "yaml",
                content = """
                    name: $swiftName
                    options:
                      bundleIdPrefix: ${project.packageId}
                    targets:
                      $swiftName:
                        type: application
                        platform: iOS
                        deploymentTarget: "16.0"
                        sources:
                          - Sources
                        resources:
                          - Sources/web
                        settings:
                          PRODUCT_BUNDLE_IDENTIFIER: ${project.packageId}
                          MARKETING_VERSION: "${escapeJson(project.version)}"
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "ios/Sources/App.swift",
                language = "swift",
                content = """
                    import SwiftUI

                    @main
                    struct ${swiftName}App: App {
                        var body: some Scene {
                            WindowGroup {
                                ContentView()
                                    .ignoresSafeArea()
                            }
                        }
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "ios/Sources/ContentView.swift",
                language = "swift",
                content = """
                    import SwiftUI
                    import WebKit

                    struct ContentView: UIViewRepresentable {
                        func makeUIView(context: Context) -> WKWebView {
                            let config = WKWebViewConfiguration()
                            config.defaultWebpagePreferences.allowsContentJavaScript = true
                            let webView = WKWebView(frame: .zero, configuration: config)
                            if let url = Bundle.main.url(forResource: "index", withExtension: "html", subdirectory: "web") {
                                webView.loadFileURL(url, allowingReadAccessTo: url.deletingLastPathComponent())
                            }
                            return webView
                        }

                        func updateUIView(_ uiView: WKWebView, context: Context) {}
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "ios/Sources/Info.plist",
                language = "xml",
                content = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                    <plist version="1.0">
                    <dict>
                        <key>CFBundleDisplayName</key>
                        <string>${escapeXml(project.appName)}</string>
                        <key>CFBundleIdentifier</key>
                        <string>${escapeXml(project.packageId)}</string>
                        <key>CFBundleShortVersionString</key>
                        <string>${escapeXml(project.version)}</string>
                        <key>UILaunchScreen</key>
                        <dict/>
                    </dict>
                    </plist>
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "ios/Sources/web/index.html",
                language = "html",
                content = standalone
            ),
            ProjectFileEntry(
                path = "ios/build-ios.sh",
                language = "bash",
                content = """
                    #!/usr/bin/env bash
                    set -euo pipefail
                    xcodegen generate
                    xcodebuild -scheme $swiftName -configuration Release -sdk iphoneos archive -archivePath build/$swiftName.xcarchive
                    echo "Archive ready at build/$swiftName.xcarchive"
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "ios/README.md",
                language = "markdown",
                content = """
                    # ${project.appName} — iOS SwiftUI App Project

                    ${project.summary}

                    - Bundle ID: `${project.packageId}`
                    - Minimum iOS: `16.0`

                    ## Build IPA on macOS
                    1. Install XcodeGen (`brew install xcodegen`).
                    2. Run `./build-ios.sh` or `xcodegen generate && open $swiftName.xcodeproj`.
                """.trimIndent()
            )
        )
    }

    fun kaiosFiles(project: AppProject): List<ProjectFileEntry> {
        val dpadHelper = """
            // AppForge AI KaiOS D-Pad & SoftKey helper (240x320 ready)
            (function() {
              document.addEventListener('keydown', function(e) {
                var focusables = Array.prototype.slice.call(
                  document.querySelectorAll('button, input, select, textarea, [tabindex]')
                ).filter(function(el) { return !el.disabled && el.offsetParent !== null; });
                if (!focusables.length) return;
                var idx = focusables.indexOf(document.activeElement);
                if (e.key === 'ArrowDown' || e.key === 'ArrowRight') {
                  e.preventDefault();
                  focusables[(idx + 1) % focusables.length].focus();
                } else if (e.key === 'ArrowUp' || e.key === 'ArrowLeft') {
                  e.preventDefault();
                  focusables[(idx - 1 + focusables.length) % focusables.length].focus();
                }
              });
            })();
        """.trimIndent()
        return listOf(
            ProjectFileEntry(
                path = "manifest.webapp",
                language = "json",
                content = """
                    {
                      "version": "${escapeJson(project.version)}",
                      "name": "${escapeJson(project.appName.take(30))}",
                      "description": "${escapeJson(project.summary.take(150))}",
                      "type": "web",
                      "launch_path": "/index.html",
                      "theme_color": "${escapeJson(project.accentHex)}",
                      "developer": {
                        "name": "AppForge AI",
                        "url": "https://appforge.local"
                      },
                      "default_locale": "en-US",
                      "orientation": "portrait"
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "manifest.webmanifest",
                language = "json",
                content = """
                    {
                      "name": "${escapeJson(project.appName.take(30))}",
                      "short_name": "${escapeJson(project.appName.take(12))}",
                      "description": "${escapeJson(project.summary.take(150))}",
                      "start_url": "/index.html",
                      "display": "standalone",
                      "theme_color": "${escapeJson(project.accentHex)}",
                      "background_color": "#0C1018",
                      "b2g_features": {
                        "origin": "${escapeJson(project.slug)}.appforge.local"
                      }
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "index.html",
                language = "html",
                content = """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                      <meta charset="UTF-8" />
                      <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no" />
                      <meta name="theme-color" content="${escapeXml(project.accentHex)}" />
                      <title>${escapeXml(project.appName)}</title>
                      <link rel="stylesheet" href="styles.css" />
                    </head>
                    <body>
                      ${project.htmlApp}
                      <script src="kaios-dpad.js"></script>
                      <script src="app.js"></script>
                    </body>
                    </html>
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "styles.css",
                language = "css",
                content = """
                    * { box-sizing: border-box; }
                    html, body { margin: 0; padding: 0; font-family: sans-serif; font-size: 13px; }
                    button:focus, input:focus, select:focus { outline: 2px solid ${project.accentHex}; outline-offset: 1px; }
                    ${project.cssStyles}
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "kaios-dpad.js",
                language = "javascript",
                content = dpadHelper
            ),
            ProjectFileEntry(
                path = "app.js",
                language = "javascript",
                content = project.jsLogic
            ),
            ProjectFileEntry(
                path = "README.md",
                language = "markdown",
                content = """
                    # ${project.appName} — KaiOS Packaged App

                    This ZIP is directly installable as a **KaiOS 2.5** (`manifest.webapp`) or **KaiOS 3.0** (`manifest.webmanifest`) packaged web app.

                    ## Sideload on KaiOS
                    - Open WebIDE (KaiOS 2.5) or gDeploy / ADB tool (KaiOS 3.0) and load this folder or ZIP directly.
                    - D-Pad Arrow navigation is enabled via `kaios-dpad.js`.
                """.trimIndent()
            )
        )
    }

    fun macosFiles(project: AppProject): List<ProjectFileEntry> {
        val swiftName = sanitizeSwiftName(project.slug)
        val standalone = buildStandaloneHtml(project, includeCsp = true)
        return listOf(
            ProjectFileEntry(
                path = "macos/project.yml",
                language = "yaml",
                content = """
                    name: ${swiftName}Mac
                    options:
                      bundleIdPrefix: ${project.packageId}
                    targets:
                      ${swiftName}Mac:
                        type: application
                        platform: macOS
                        deploymentTarget: "13.0"
                        sources:
                          - Sources
                        resources:
                          - Sources/web
                        settings:
                          PRODUCT_BUNDLE_IDENTIFIER: ${project.packageId}.mac
                          MARKETING_VERSION: "${escapeJson(project.version)}"
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "macos/Sources/MacApp.swift",
                language = "swift",
                content = """
                    import SwiftUI

                    @main
                    struct ${swiftName}MacApp: App {
                        var body: some Scene {
                            WindowGroup("${escapeJson(project.appName)}") {
                                ContentView()
                                    .frame(minWidth: 420, minHeight: 640)
                            }
                            .defaultSize(width: 960, height: 680)
                        }
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "macos/Sources/ContentView.swift",
                language = "swift",
                content = """
                    import SwiftUI
                    import WebKit

                    struct ContentView: NSViewRepresentable {
                        func makeNSView(context: Context) -> WKWebView {
                            let config = WKWebViewConfiguration()
                            config.defaultWebpagePreferences.allowsContentJavaScript = true
                            let webView = WKWebView(frame: .zero, configuration: config)
                            if let url = Bundle.main.url(forResource: "index", withExtension: "html", subdirectory: "web") {
                                webView.loadFileURL(url, allowingReadAccessTo: url.deletingLastPathComponent())
                            }
                            return webView
                        }

                        func updateNSView(_ nsView: WKWebView, context: Context) {}
                    }
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "macos/Sources/Info.plist",
                language = "xml",
                content = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                    <plist version="1.0">
                    <dict>
                        <key>CFBundleDisplayName</key>
                        <string>${escapeXml(project.appName)}</string>
                        <key>CFBundleIdentifier</key>
                        <string>${escapeXml(project.packageId)}.mac</string>
                        <key>CFBundleShortVersionString</key>
                        <string>${escapeXml(project.version)}</string>
                    </dict>
                    </plist>
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "macos/Sources/Entitlements.plist",
                language = "xml",
                content = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                    <plist version="1.0">
                    <dict>
                        <key>com.apple.security.app-sandbox</key>
                        <true/>
                    </dict>
                    </plist>
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "macos/Sources/web/index.html",
                language = "html",
                content = standalone
            ),
            ProjectFileEntry(
                path = "macos/build-macos-dmg.sh",
                language = "bash",
                content = """
                    #!/usr/bin/env bash
                    set -euo pipefail
                    xcodegen generate
                    xcodebuild -scheme ${swiftName}Mac -configuration Release -derivedDataPath build
                    hdiutil create -volname "${escapeJson(project.appName)}" -srcfolder "build/Build/Products/Release/${swiftName}Mac.app" -ov -format UDZO "${project.slug}.dmg"
                    echo "Created ${project.slug}.dmg"
                """.trimIndent()
            ),
            ProjectFileEntry(
                path = "macos/README.md",
                language = "markdown",
                content = """
                    # ${project.appName} — macOS App Project

                    ${project.summary}

                    ## Build `.app` & `.dmg`
                    Run `./build-macos-dmg.sh` on macOS with Xcode and XcodeGen installed.
                """.trimIndent()
            )
        )
    }
}
