package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.KodaAiEngine
import com.example.data.local.LocalProjectStore
import com.example.data.local.SafProjectRepository
import com.example.data.model.ActionStatus
import com.example.data.model.ActionType
import com.example.data.model.AiActionRecord
import com.example.data.model.ChatMessageRecord
import com.example.data.model.ChatSession
import com.example.data.model.FileBackupSnapshot
import com.example.data.model.ProjectFileNode
import com.example.data.model.ProjectProfile
import com.example.data.model.UserPersona
import com.example.data.repository.KodaSessionRepository
import com.example.device.DeviceActionExecutor
import com.example.device.VoiceConversationManager
import com.example.device.VoiceListeningState
import com.example.ui.workspace.CHAT_SESSION_MARKER
import com.example.ui.workspace.CODE_SESSION_MARKER
import com.example.ui.workspace.WorkspaceMode
import com.example.ui.workspace.isChatSessionProjectId
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class AttachedBitmapItem(
    val id: String,
    val label: String,
    val bitmap: Bitmap
)

data class AttachedFileItem(
    val relativePath: String,
    val name: String,
    val content: String
)

data class DiffPreviewState(
    val messageId: String,
    val action: AiActionRecord,
    val beforeContent: String?,
    val afterContent: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class KodaViewModel(
    private val currentUserId: String,
    val isGuestMode: Boolean,
    private val firestoreRepo: KodaSessionRepository,
    private val localStore: LocalProjectStore,
    private val safRepo: SafProjectRepository,
    private val aiEngine: KodaAiEngine,
    val voiceManager: VoiceConversationManager,
    private val deviceExecutor: DeviceActionExecutor
) : ViewModel() {

    private companion object {
        const val TAG = "KodaViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    init {
        viewModelScope.launch {
            firestoreRepo.ensureDefaultPersona(currentUserId)
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.toUiStateFlow(
        initial: DataUiState<T> = DataUiState.Loading
    ): StateFlow<DataUiState<T>> = this
        .map<T, DataUiState<T>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Stream error", rootError)
            emit(DataUiState.Error(rootError.localizedMessage ?: "Məlumat oxuma xətası"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = initial
        )

    val personaState: StateFlow<DataUiState<UserPersona>> = firestoreRepo.observePersona(currentUserId)
        .map { it ?: UserPersona(userId = currentUserId) }
        .toUiStateFlow()

    val projectsState: StateFlow<DataUiState<List<ProjectProfile>>> =
        firestoreRepo.observeProjects(currentUserId).toUiStateFlow()

    val sessionsState: StateFlow<DataUiState<List<ChatSession>>> =
        firestoreRepo.observeSessions(currentUserId).toUiStateFlow()

    val projectTreeUris: StateFlow<Map<String, String>> = localStore.allProjectTreeUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val activeProjectId: StateFlow<String?> = localStore.observeActiveProjectId(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val activeSessionId: StateFlow<String?> = localStore.observeActiveSessionId(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val activeChatSessionId: StateFlow<String?> = localStore.observeActiveChatSessionId(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val activeCodeSessionId: StateFlow<String?> = localStore.observeActiveCodeSessionId(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val chatMessagesState: StateFlow<DataUiState<List<ChatMessageRecord>>> = activeChatSessionId
        .flatMapLatest { sessId ->
            if (sessId.isNullOrBlank()) flowOf(emptyList())
            else firestoreRepo.observeMessages(currentUserId, sessId)
        }
        .toUiStateFlow(DataUiState.Success(emptyList()))

    val codeMessagesState: StateFlow<DataUiState<List<ChatMessageRecord>>> = activeCodeSessionId
        .flatMapLatest { sessId ->
            if (sessId.isNullOrBlank()) flowOf(emptyList())
            else firestoreRepo.observeMessages(currentUserId, sessId)
        }
        .toUiStateFlow(DataUiState.Success(emptyList()))

    val messagesState: StateFlow<DataUiState<List<ChatMessageRecord>>> = activeSessionId
        .flatMapLatest { sessId ->
            if (sessId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                firestoreRepo.observeMessages(currentUserId, sessId)
            }
        }
        .toUiStateFlow(DataUiState.Success(emptyList()))

    private val _indexedFilesByProject = MutableStateFlow<Map<String, List<ProjectFileNode>>>(emptyMap())
    val indexedFilesByProject: StateFlow<Map<String, List<ProjectFileNode>>> = _indexedFilesByProject.asStateFlow()

    val activeProject: StateFlow<ProjectProfile?> = combine(projectsState, activeProjectId) { pState, activeId ->
        val list = (pState as? DataUiState.Success)?.data ?: emptyList()
        list.firstOrNull { it.id == activeId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _generatingMode = MutableStateFlow<WorkspaceMode?>(null)
    val generatingMode: StateFlow<WorkspaceMode?> = _generatingMode.asStateFlow()

    private val _streamingReplyText = MutableStateFlow("")
    val streamingReplyText: StateFlow<String> = _streamingReplyText.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _attachedImages = MutableStateFlow<List<AttachedBitmapItem>>(emptyList())
    val attachedImages: StateFlow<List<AttachedBitmapItem>> = _attachedImages.asStateFlow()

    private val _attachedFiles = MutableStateFlow<List<AttachedFileItem>>(emptyList())
    val attachedFiles: StateFlow<List<AttachedFileItem>> = _attachedFiles.asStateFlow()

    private val _undoSnapshots = MutableStateFlow<Map<String, FileBackupSnapshot>>(emptyMap())
    val undoSnapshots: StateFlow<Map<String, FileBackupSnapshot>> = _undoSnapshots.asStateFlow()

    private val _diffPreview = MutableStateFlow<DiffPreviewState?>(null)
    val diffPreview: StateFlow<DiffPreviewState?> = _diffPreview.asStateFlow()

    private val _draftPrompt = MutableStateFlow<String?>(null)
    val draftPrompt: StateFlow<String?> = _draftPrompt.asStateFlow()

    private val _draftPromptMode = MutableStateFlow(WorkspaceMode.CODE)
    val draftPromptMode: StateFlow<WorkspaceMode> = _draftPromptMode.asStateFlow()

    val voiceListeningState: StateFlow<VoiceListeningState> = voiceManager.listeningState
    val speakingMessageId: StateFlow<String?> = voiceManager.speakingMessageId

    init {
        viewModelScope.launch {
            combine(projectsState, projectTreeUris) { pState, uris ->
                val list = (pState as? DataUiState.Success)?.data ?: emptyList()
                list to uris
            }.collect { (projects, uris) ->
                projects.forEach { proj ->
                    val uriStr = uris[proj.id]
                    if (uriStr != null && !_indexedFilesByProject.value.containsKey(proj.id)) {
                        refreshProjectFiles(proj.id, Uri.parse(uriStr), updateFirestoreCount = false)
                    }
                }
            }
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun clearAiError() {
        _aiError.value = null
    }

    fun setDraftPrompt(text: String, targetMode: WorkspaceMode = WorkspaceMode.CODE) {
        _draftPromptMode.value = targetMode
        _draftPrompt.value = text
    }

    fun consumeDraftPrompt(expectedMode: WorkspaceMode? = null): String? {
        if (expectedMode != null && _draftPromptMode.value != expectedMode) return null
        val value = _draftPrompt.value
        _draftPrompt.value = null
        return value
    }

    fun selectSession(sessionId: String?, mode: WorkspaceMode = WorkspaceMode.CODE) {
        viewModelScope.launch {
            if (mode == WorkspaceMode.CHAT) {
                localStore.setActiveChatSessionId(currentUserId, sessionId)
            } else {
                localStore.setActiveCodeSessionId(currentUserId, sessionId)
            }
            localStore.setActiveSessionId(currentUserId, sessionId)
            _aiError.value = null
        }
    }

    fun startNewSession(mode: WorkspaceMode = WorkspaceMode.CODE) {
        viewModelScope.launch {
            if (mode == WorkspaceMode.CHAT) {
                localStore.setActiveChatSessionId(currentUserId, null)
            } else {
                localStore.setActiveCodeSessionId(currentUserId, null)
            }
            localStore.setActiveSessionId(currentUserId, null)
            _aiError.value = null
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            if (activeSessionId.value == sessionId) {
                localStore.setActiveSessionId(currentUserId, null)
            }
            if (activeChatSessionId.value == sessionId) {
                localStore.setActiveChatSessionId(currentUserId, null)
            }
            if (activeCodeSessionId.value == sessionId) {
                localStore.setActiveCodeSessionId(currentUserId, null)
            }
            firestoreRepo.deleteSession(currentUserId, sessionId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Söhbət silinə bilmədi." }
        }
    }

    fun sessionsFor(mode: WorkspaceMode): List<ChatSession> {
        val all = (sessionsState.value as? DataUiState.Success)?.data ?: emptyList()
        return if (mode == WorkspaceMode.CHAT) {
            all.filter { isChatSessionProjectId(it.projectId) }
        } else {
            all.filterNot { isChatSessionProjectId(it.projectId) }
        }
    }

    fun selectActiveProject(projectId: String?) {
        viewModelScope.launch {
            localStore.setActiveProjectId(currentUserId, projectId)
            if (projectId != null) {
                val uriStr = projectTreeUris.value[projectId]
                if (uriStr != null) {
                    refreshProjectFiles(projectId, Uri.parse(uriStr), updateFirestoreCount = false)
                }
            }
        }
    }

    fun addAttachedImage(item: AttachedBitmapItem) {
        if (_attachedImages.value.size < 3) {
            _attachedImages.value = _attachedImages.value + item
        } else {
            _statusBanner.value = "Eyni anda maksimum 3 şəkil əlavə edilə bilər."
        }
    }

    fun removeAttachedImage(id: String) {
        _attachedImages.value = _attachedImages.value.filterNot { it.id == id }
    }

    fun attachProjectFileToPrompt(projectId: String, fileNode: ProjectFileNode) {
        viewModelScope.launch {
            val contentRes = safRepo.readFileText(Uri.parse(fileNode.uriString))
            contentRes.onSuccess { text ->
                if (_attachedFiles.value.none { it.relativePath == fileNode.relativePath }) {
                    _attachedFiles.value = _attachedFiles.value + AttachedFileItem(
                        relativePath = fileNode.relativePath,
                        name = fileNode.name,
                        content = text
                    )
                    _statusBanner.value = "${fileNode.name} söhbətə əlavə edildi."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Fayl oxuna bilmədi."
            }
        }
    }

    fun removeAttachedFile(relativePath: String) {
        _attachedFiles.value = _attachedFiles.value.filterNot { it.relativePath == relativePath }
    }

    fun sendMessage(rawPrompt: String, mode: WorkspaceMode = WorkspaceMode.CODE) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isGenerating.value) return

        viewModelScope.launch {
            _isGenerating.value = true
            _generatingMode.value = mode
            _streamingReplyText.value = ""
            _aiError.value = null

            val imgs = _attachedImages.value
            val files = if (mode == WorkspaceMode.CODE) _attachedFiles.value else emptyList()
            _attachedImages.value = emptyList()
            if (mode == WorkspaceMode.CODE) {
                _attachedFiles.value = emptyList()
            }

            try {
                var sessionId = if (mode == WorkspaceMode.CHAT) {
                    activeChatSessionId.value
                } else {
                    activeCodeSessionId.value
                }
                val proj = if (mode == WorkspaceMode.CODE) activeProject.value else null
                val sessionProjectTag = if (mode == WorkspaceMode.CHAT) {
                    CHAT_SESSION_MARKER
                } else {
                    proj?.id ?: CODE_SESSION_MARKER
                }

                if (sessionId.isNullOrBlank()) {
                    val createdRes = firestoreRepo.createSession(
                        userId = currentUserId,
                        title = prompt.take(45),
                        projectId = sessionProjectTag
                    )
                    sessionId = createdRes.getOrElse { err ->
                        _aiError.value = err.localizedMessage ?: "Söhbət yaradıla bilmədi."
                        _isGenerating.value = false
                        _generatingMode.value = null
                        return@launch
                    }
                    if (mode == WorkspaceMode.CHAT) {
                        localStore.setActiveChatSessionId(currentUserId, sessionId)
                    } else {
                        localStore.setActiveCodeSessionId(currentUserId, sessionId)
                    }
                    localStore.setActiveSessionId(currentUserId, sessionId)
                }

                val attachedNames = files.map { it.relativePath } + imgs.map { it.label }
                val modeMessagesState = if (mode == WorkspaceMode.CHAT) chatMessagesState else codeMessagesState
                val currentHistory = (modeMessagesState.value as? DataUiState.Success)?.data ?: emptyList()

                firestoreRepo.addMessage(
                    userId = currentUserId,
                    sessionId = sessionId,
                    role = "user",
                    text = prompt,
                    attachedFileNames = attachedNames
                ).getOrElse { err ->
                    _aiError.value = err.localizedMessage ?: "Mesaj göndərilə bilmədi."
                    _isGenerating.value = false
                    _generatingMode.value = null
                    return@launch
                }

                val persona = (personaState.value as? DataUiState.Success)?.data
                    ?: UserPersona(userId = currentUserId)

                val pinnedMap = mutableMapOf<String, String>()
                if (proj != null) {
                    val treeUriStr = projectTreeUris.value[proj.id]
                    if (treeUriStr != null) {
                        val treeUri = Uri.parse(treeUriStr)
                        proj.pinnedPaths.take(6).forEach { relPath ->
                            safRepo.readRelativeFileText(treeUri, relPath).getOrNull()?.let { text ->
                                pinnedMap[relPath] = text
                            }
                        }
                    }
                }

                val fileMap = files.associate { it.relativePath to it.content }
                val projFiles = proj?.let { _indexedFilesByProject.value[it.id] } ?: emptyList()

                val aiResult = aiEngine.generateReplyStream(
                    prompt = prompt,
                    historyMessages = currentHistory,
                    persona = persona,
                    mode = mode,
                    activeProject = proj,
                    projectFiles = projFiles,
                    pinnedContents = pinnedMap,
                    attachedFileContents = fileMap,
                    attachedImages = imgs.map { it.bitmap },
                    onPartialReply = { partial ->
                        _streamingReplyText.value = partial
                    }
                )

                val msgRes = firestoreRepo.addMessage(
                    userId = currentUserId,
                    sessionId = sessionId,
                    role = "model",
                    text = aiResult.reply,
                    actions = aiResult.actions
                )
                val newMsgId = msgRes.getOrNull().orEmpty()

                val newTitle = if (currentHistory.isEmpty() && aiResult.suggestedTitle.isNotBlank()) {
                    aiResult.suggestedTitle
                } else null

                firestoreRepo.updateSessionSummary(
                    userId = currentUserId,
                    sessionId = sessionId,
                    title = newTitle,
                    lastPreview = aiResult.reply.replace('\n', ' ').take(120),
                    projectId = sessionProjectTag
                )

                if (persona.autoSpeakReplies && newMsgId.isNotBlank()) {
                    voiceManager.speak(newMsgId, aiResult.reply)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _aiError.value = "Cavab vaxtı bitdi. Yenidən cəhd edin."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed (cause=${e.cause?.javaClass?.simpleName}: ${e.cause?.message})", e)
                _aiError.value = aiEngine.formatAiError(e, "Süni intellekt xətası baş verdi.")
            } finally {
                _isGenerating.value = false
                _generatingMode.value = null
                _streamingReplyText.value = ""
            }
        }
    }

    fun openDiffPreview(messageId: String, action: AiActionRecord) {
        viewModelScope.launch {
            val proj = activeProject.value
            val treeStr = proj?.let { projectTreeUris.value[it.id] }
            val before = if (treeStr != null && action.targetPath.isNotBlank()) {
                safRepo.readRelativeFileText(Uri.parse(treeStr), action.targetPath).getOrNull()
            } else null

            val after = if (action.actionTypeEnum() == ActionType.FILE_DELETE) "" else action.content
            _diffPreview.value = DiffPreviewState(
                messageId = messageId,
                action = action,
                beforeContent = before,
                afterContent = after
            )
        }
    }

    fun closeDiffPreview() {
        _diffPreview.value = null
    }

    fun executeAction(
        messageId: String,
        action: AiActionRecord,
        mode: WorkspaceMode = WorkspaceMode.CODE
    ) {
        val sessId = (if (mode == WorkspaceMode.CHAT) activeChatSessionId.value else activeCodeSessionId.value)
            ?: return
        viewModelScope.launch {
            when (action.actionTypeEnum()) {
                ActionType.FILE_CREATE, ActionType.FILE_PATCH -> {
                    val proj = activeProject.value
                    val treeStr = proj?.let { projectTreeUris.value[it.id] }
                    if (proj == null || treeStr == null) {
                        _statusBanner.value = "Əvvəlcə Layihələr bölməsindən bir telefon qovluğu seçin."
                        return@launch
                    }
                    val res = safRepo.createOrUpdateFile(
                        projectId = proj.id,
                        treeUri = Uri.parse(treeStr),
                        relativePath = action.targetPath,
                        newContent = action.content
                    )
                    res.onSuccess { snapshot ->
                        _undoSnapshots.value = _undoSnapshots.value + (action.actionId to snapshot)
                        updateActionStatus(sessId, messageId, action.actionId, ActionStatus.APPLIED, mode)
                        refreshProjectFiles(proj.id, Uri.parse(treeStr), updateFirestoreCount = true)
                        _statusBanner.value = "Fayl yeniləndi: ${action.targetPath}"
                    }.onFailure { err ->
                        updateActionStatus(sessId, messageId, action.actionId, ActionStatus.FAILED, mode)
                        _statusBanner.value = err.localizedMessage ?: "Fayla yazıla bilmədi."
                    }
                }

                ActionType.FILE_DELETE -> {
                    val proj = activeProject.value
                    val treeStr = proj?.let { projectTreeUris.value[it.id] }
                    if (proj == null || treeStr == null) {
                        _statusBanner.value = "Aktiv layihə qovluğu seçilməyib."
                        return@launch
                    }
                    val res = safRepo.deleteRelativeFile(proj.id, Uri.parse(treeStr), action.targetPath)
                    res.onSuccess { snapshot ->
                        _undoSnapshots.value = _undoSnapshots.value + (action.actionId to snapshot)
                        updateActionStatus(sessId, messageId, action.actionId, ActionStatus.APPLIED, mode)
                        refreshProjectFiles(proj.id, Uri.parse(treeStr), updateFirestoreCount = true)
                        _statusBanner.value = "Fayl silindi: ${action.targetPath}"
                    }.onFailure { err ->
                        updateActionStatus(sessId, messageId, action.actionId, ActionStatus.FAILED, mode)
                        _statusBanner.value = err.localizedMessage ?: "Fayl silinə bilmədi."
                    }
                }

                ActionType.DEVICE_INTENT -> {
                    val res = deviceExecutor.execute(action)
                    res.onSuccess { msg ->
                        updateActionStatus(sessId, messageId, action.actionId, ActionStatus.APPLIED, mode)
                        _statusBanner.value = msg
                    }.onFailure { err ->
                        updateActionStatus(sessId, messageId, action.actionId, ActionStatus.FAILED, mode)
                        _statusBanner.value = err.localizedMessage ?: "Telefon əməliyyatı icra edilmədi."
                    }
                }

                ActionType.MEMORY_SAVE -> {
                    val persona = (personaState.value as? DataUiState.Success)?.data
                        ?: UserPersona(userId = currentUserId)
                    val note = action.content.ifBlank { action.description }.trim()
                    if (note.isNotEmpty() && note !in persona.memoryNotes) {
                        val updated = persona.copy(memoryNotes = (persona.memoryNotes + note).takeLast(30))
                        firestoreRepo.savePersona(currentUserId, updated).onSuccess {
                            updateActionStatus(sessId, messageId, action.actionId, ActionStatus.APPLIED, mode)
                            _statusBanner.value = "Şəxsi yaddaşa əlavə edildi."
                        }.onFailure {
                            _statusBanner.value = it.localizedMessage ?: "Yaddaş yenilənmədi."
                        }
                    } else {
                        updateActionStatus(sessId, messageId, action.actionId, ActionStatus.APPLIED, mode)
                    }
                }
            }
            _diffPreview.value = null
        }
    }

    fun undoFileAction(
        messageId: String,
        action: AiActionRecord,
        mode: WorkspaceMode = WorkspaceMode.CODE
    ) {
        val sessId = (if (mode == WorkspaceMode.CHAT) activeChatSessionId.value else activeCodeSessionId.value)
            ?: return
        val snapshot = _undoSnapshots.value[action.actionId] ?: return
        val treeStr = projectTreeUris.value[snapshot.projectId] ?: return
        viewModelScope.launch {
            val treeUri = Uri.parse(treeStr)
            val result = if (snapshot.existedBefore && snapshot.previousContent != null) {
                safRepo.createOrUpdateFile(snapshot.projectId, treeUri, snapshot.relativePath, snapshot.previousContent)
                    .map { }
            } else {
                safRepo.deleteRelativeFile(snapshot.projectId, treeUri, snapshot.relativePath).map { }
            }
            result.onSuccess {
                _undoSnapshots.value = _undoSnapshots.value - action.actionId
                updateActionStatus(sessId, messageId, action.actionId, ActionStatus.PENDING, mode)
                refreshProjectFiles(snapshot.projectId, treeUri, updateFirestoreCount = true)
                _statusBanner.value = "Dəyişiklik geri qaytarıldı: ${snapshot.relativePath}"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Geri qaytarmaq mümkün olmadı."
            }
        }
    }

    fun dismissAction(
        messageId: String,
        actionId: String,
        mode: WorkspaceMode = WorkspaceMode.CODE
    ) {
        val sessId = (if (mode == WorkspaceMode.CHAT) activeChatSessionId.value else activeCodeSessionId.value)
            ?: return
        viewModelScope.launch {
            updateActionStatus(sessId, messageId, actionId, ActionStatus.DISMISSED, mode)
        }
    }

    private suspend fun updateActionStatus(
        sessionId: String,
        messageId: String,
        actionId: String,
        newStatus: ActionStatus,
        mode: WorkspaceMode = WorkspaceMode.CODE
    ) {
        val flow = if (mode == WorkspaceMode.CHAT) chatMessagesState else codeMessagesState
        val msgs = (flow.value as? DataUiState.Success)?.data ?: return
        val msg = msgs.firstOrNull { it.id == messageId } ?: return
        val updatedActions = msg.actions.map { act ->
            if (act.actionId == actionId) act.copy(status = newStatus.name) else act
        }
        firestoreRepo.updateMessageActions(currentUserId, sessionId, messageId, updatedActions)
    }

    fun linkProjectFolder(treeUri: Uri) {
        viewModelScope.launch {
            safRepo.takePersistablePermission(treeUri)
            val indexedRes = safRepo.indexProjectFolder(treeUri)
            indexedRes.onSuccess { indexed ->
                val projRes = firestoreRepo.upsertProject(
                    userId = currentUserId,
                    projectId = null,
                    name = indexed.rootName,
                    detectedStack = indexed.detectedStack,
                    customRules = "",
                    pinnedPaths = emptyList(),
                    fileCount = indexed.files.size.toLong()
                )
                projRes.onSuccess { newProjectId ->
                    localStore.saveProjectTreeUri(newProjectId, treeUri.toString())
                    localStore.setActiveProjectId(currentUserId, newProjectId)
                    _indexedFilesByProject.value = _indexedFilesByProject.value + (newProjectId to indexed.files)
                    _statusBanner.value = "${indexed.rootName} layihəsi qoşuldu (${indexed.files.size} fayl)."
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Layihə yadda saxlanıla bilmədi."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Qovluq oxuna bilmədi."
            }
        }
    }

    fun relinkFolderForProject(project: ProjectProfile, treeUri: Uri) {
        viewModelScope.launch {
            safRepo.takePersistablePermission(treeUri)
            localStore.saveProjectTreeUri(project.id, treeUri.toString())
            refreshProjectFiles(project.id, treeUri, updateFirestoreCount = true)
            _statusBanner.value = "${project.name} qovluğu yenidən bağlandı."
        }
    }

    fun refreshProjectFiles(projectId: String, treeUri: Uri, updateFirestoreCount: Boolean) {
        viewModelScope.launch {
            safRepo.indexProjectFolder(treeUri).onSuccess { indexed ->
                _indexedFilesByProject.value = _indexedFilesByProject.value + (projectId to indexed.files)
                if (updateFirestoreCount) {
                    val proj = (projectsState.value as? DataUiState.Success)?.data
                        ?.firstOrNull { it.id == projectId }
                    if (proj != null) {
                        firestoreRepo.upsertProject(
                            userId = currentUserId,
                            projectId = proj.id,
                            name = proj.name,
                            detectedStack = indexed.detectedStack,
                            customRules = proj.customRules,
                            pinnedPaths = proj.pinnedPaths,
                            fileCount = indexed.files.size.toLong()
                        )
                    }
                }
            }
        }
    }

    fun updateProjectRules(project: ProjectProfile, newName: String, newRules: String) {
        viewModelScope.launch {
            firestoreRepo.upsertProject(
                userId = currentUserId,
                projectId = project.id,
                name = newName,
                detectedStack = project.detectedStack,
                customRules = newRules,
                pinnedPaths = project.pinnedPaths,
                fileCount = project.fileCount
            ).onSuccess {
                _statusBanner.value = "Layihə qaydaları yeniləndi."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Yeniləmə xətası."
            }
        }
    }

    fun togglePinnedPath(project: ProjectProfile, relativePath: String) {
        viewModelScope.launch {
            val updated = if (relativePath in project.pinnedPaths) {
                project.pinnedPaths - relativePath
            } else {
                (project.pinnedPaths + relativePath).take(30)
            }
            firestoreRepo.upsertProject(
                userId = currentUserId,
                projectId = project.id,
                name = project.name,
                detectedStack = project.detectedStack,
                customRules = project.customRules,
                pinnedPaths = updated,
                fileCount = project.fileCount
            )
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            if (activeProjectId.value == projectId) {
                localStore.setActiveProjectId(currentUserId, null)
            }
            localStore.removeProjectTreeUri(projectId)
            _indexedFilesByProject.value = _indexedFilesByProject.value - projectId
            firestoreRepo.deleteProject(currentUserId, projectId)
                .onSuccess { _statusBanner.value = "Layihə silindi." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Silinmə xətası." }
        }
    }

    suspend fun readProjectFileContent(fileNode: ProjectFileNode): Result<String> {
        return safRepo.readFileText(Uri.parse(fileNode.uriString), maxChars = 40_000)
    }

    fun savePersona(updated: UserPersona) {
        viewModelScope.launch {
            firestoreRepo.savePersona(currentUserId, updated)
                .onSuccess { _statusBanner.value = "Şəxsi AI tənzimləmələri yadda saxlanıldı." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Saxlama xətası." }
        }
    }

    fun toggleSpeakMessage(messageId: String, text: String) {
        if (voiceManager.speakingMessageId.value == messageId) {
            voiceManager.stopSpeaking()
        } else {
            voiceManager.speak(messageId, text)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
