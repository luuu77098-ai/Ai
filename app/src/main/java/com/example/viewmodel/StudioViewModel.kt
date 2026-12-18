package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiAppBuilderService
import com.example.data.ProjectRepository
import com.example.export.MultiPlatformExporter
import com.example.model.AiGenerationState
import com.example.model.AppProject
import com.example.model.ChatMessage
import com.example.model.ExportPlatform
import com.example.model.PreviewDevice
import com.example.model.ProjectsUiState
import com.example.model.StudioTab
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "StudioViewModel"

class StudioViewModel(
    private val repository: ProjectRepository,
    private val aiService: AiAppBuilderService = AiAppBuilderService()
) : ViewModel() {

    val projectsState: StateFlow<ProjectsUiState> = repository.observeProjects()
        .map<List<AppProject>, ProjectsUiState> { ProjectsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(ProjectsUiState.Error(rootError.message ?: "প্রজেক্ট লোড করা যায়নি।"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ProjectsUiState.Loading
        )

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _fallbackActiveProject = MutableStateFlow<AppProject?>(null)

    private val _activeTab = MutableStateFlow(StudioTab.PREVIEW)
    val activeTab: StateFlow<StudioTab> = _activeTab.asStateFlow()

    private val _previewDevice = MutableStateFlow(PreviewDevice.ANDROID)
    val previewDevice: StateFlow<PreviewDevice> = _previewDevice.asStateFlow()

    private val _aiState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val aiState: StateFlow<AiGenerationState> = _aiState.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<ChatMessage>> = _selectedProjectId
        .flatMapLatest { projectId ->
            if (projectId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeMessages(projectId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    fun resolveActiveProject(projectsState: ProjectsUiState): AppProject? {
        val targetId = _selectedProjectId.value ?: return null
        val fromList = (projectsState as? ProjectsUiState.Success)
            ?.projects
            ?.firstOrNull { it.id == targetId }
        return fromList ?: _fallbackActiveProject.value?.takeIf { it.id == targetId }
    }

    fun openProject(project: AppProject, tab: StudioTab = StudioTab.PREVIEW) {
        _fallbackActiveProject.value = project
        _selectedProjectId.value = project.id
        _activeTab.value = tab
        _aiState.value = AiGenerationState.Idle
    }

    fun closeProject() {
        _selectedProjectId.value = null
        _fallbackActiveProject.value = null
        _aiState.value = AiGenerationState.Idle
    }

    fun selectTab(tab: StudioTab) {
        _activeTab.value = tab
    }

    fun selectPreviewDevice(device: PreviewDevice) {
        _previewDevice.value = device
    }

    fun clearAiError() {
        if (_aiState.value is AiGenerationState.Error) {
            _aiState.value = AiGenerationState.Idle
        }
    }

    fun createAppFromIdea(ideaPrompt: String) {
        val trimmed = ideaPrompt.trim()
        if (trimmed.isEmpty()) {
            _toastMessages.tryEmit("দয়া করে আপনার অ্যাপ আইডিয়া লিখুন।")
            return
        }
        if (_aiState.value is AiGenerationState.Generating) return

        viewModelScope.launch {
            _aiState.value = AiGenerationState.Generating("AI শুরু হচ্ছে...", 0)
            try {
                val generated = aiService.generateApp(
                    prompt = trimmed,
                    existingProject = null,
                    onProgress = { status, chars ->
                        _aiState.value = AiGenerationState.Generating(status, chars)
                    }
                )
                _aiState.value = AiGenerationState.Generating("ক্লাউডে সেভ হচ্ছে...", 0)
                val saveResult = repository.createProjectWithMessages(trimmed, generated)
                saveResult.fold(
                    onSuccess = { savedProject ->
                        _aiState.value = AiGenerationState.Idle
                        _fallbackActiveProject.value = savedProject
                        _selectedProjectId.value = savedProject.id
                        _activeTab.value = StudioTab.PREVIEW
                        _toastMessages.tryEmit("“${savedProject.appName}” তৈরি হয়েছে!")
                    },
                    onFailure = { err ->
                        _aiState.value = AiGenerationState.Error(
                            err.localizedMessage ?: "প্রজেক্ট সেভ করা যায়নি।"
                        )
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _aiState.value = AiGenerationState.Error(
                    "সময় শেষ হয়ে গেছে। আবার চেষ্টা করুন।"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate app", e)
                _aiState.value = AiGenerationState.Error(
                    e.localizedMessage ?: "অ্যাপ তৈরি করতে সমস্যা হয়েছে।"
                )
            }
        }
    }

    fun refineCurrentApp(currentProject: AppProject, instruction: String) {
        val trimmed = instruction.trim()
        if (trimmed.isEmpty() || _aiState.value is AiGenerationState.Generating) return

        viewModelScope.launch {
            _aiState.value = AiGenerationState.Generating("পরিবর্তন বিশ্লেষণ করছে...", 0)
            try {
                val generated = aiService.generateApp(
                    prompt = trimmed,
                    existingProject = currentProject,
                    onProgress = { status, chars ->
                        _aiState.value = AiGenerationState.Generating(status, chars)
                    }
                )
                val updateResult = repository.updateProjectFromRefinement(
                    currentProject = currentProject,
                    userPrompt = trimmed,
                    generated = generated
                )
                updateResult.fold(
                    onSuccess = { updated ->
                        _fallbackActiveProject.value = updated
                        _aiState.value = AiGenerationState.Idle
                        _toastMessages.tryEmit("v${updated.revision} আপডেট হয়ে গেছে!")
                    },
                    onFailure = { err ->
                        _aiState.value = AiGenerationState.Error(
                            err.localizedMessage ?: "আপডেট সেভ করা যায়নি।"
                        )
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI refinement timed out", e)
                _aiState.value = AiGenerationState.Error(
                    "সময় শেষ হয়ে গেছে। একটু ছোট পরিবর্তন লিখে আবার চেষ্টা করুন।"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to refine app", e)
                _aiState.value = AiGenerationState.Error(
                    e.localizedMessage ?: "আপডেট করতে সমস্যা হয়েছে।"
                )
            }
        }
    }

    fun exportPlatformToUri(
        context: Context,
        targetUri: Uri,
        project: AppProject,
        platform: ExportPlatform
    ) {
        viewModelScope.launch {
            _isExporting.value = true
            val result = MultiPlatformExporter.exportToUri(context, targetUri, project, platform)
            result.fold(
                onSuccess = { fileCount ->
                    _toastMessages.tryEmit(
                        "${platform.displayName} এক্সপোর্ট সফল ($fileCount টি ফাইল ZIP-এ সেভ হয়েছে)"
                    )
                    val idsToMark = if (platform == ExportPlatform.ALL_BUNDLE) {
                        ExportPlatform.individualPlatforms.map { it.id }
                    } else {
                        listOf(platform.id)
                    }
                    var latest = project
                    for (pid in idsToMark) {
                        if (pid !in latest.exportedPlatforms) {
                            repository.markPlatformExported(latest, pid)
                            latest = latest.copy(exportedPlatforms = (latest.exportedPlatforms + pid).distinct())
                        }
                    }
                    _fallbackActiveProject.value = latest
                },
                onFailure = { err ->
                    Log.e(TAG, "Export failed", err)
                    _toastMessages.tryEmit("এক্সপোর্ট ব্যর্থ: ${err.localizedMessage ?: "অজানা ত্রুটি"}")
                }
            )
            _isExporting.value = false
        }
    }

    fun sharePlatformZip(
        context: Context,
        project: AppProject,
        platform: ExportPlatform,
        onIntentReady: (android.content.Intent) -> Unit
    ) {
        viewModelScope.launch {
            _isExporting.value = true
            val result = MultiPlatformExporter.createShareIntent(context, project, platform)
            result.fold(
                onSuccess = { intent ->
                    onIntentReady(intent)
                    if (platform != ExportPlatform.ALL_BUNDLE && platform.id !in project.exportedPlatforms) {
                        repository.markPlatformExported(project, platform.id)
                    }
                },
                onFailure = { err ->
                    Log.e(TAG, "Share ZIP failed", err)
                    _toastMessages.tryEmit("শেয়ার ফাইল তৈরি হয়নি: ${err.localizedMessage ?: "ত্রুটি"}")
                }
            )
            _isExporting.value = false
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val result = repository.deleteProject(projectId)
            result.fold(
                onSuccess = {
                    if (_selectedProjectId.value == projectId) {
                        closeProject()
                    }
                    _toastMessages.tryEmit("প্রজেক্ট মুছে ফেলা হয়েছে।")
                },
                onFailure = { err ->
                    _toastMessages.tryEmit("মুছতে সমস্যা হয়েছে: ${err.localizedMessage ?: "ত্রুটি"}")
                }
            )
        }
    }
}
