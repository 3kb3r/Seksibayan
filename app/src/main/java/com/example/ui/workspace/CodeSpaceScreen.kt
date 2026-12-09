package com.example.ui.workspace

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ModelTier
import com.example.data.model.ProjectProfile
import com.example.data.model.UserPersona
import com.example.device.VoiceListeningState
import com.example.firebase.AppCheckDebugDialog
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.IndigoPulse
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.kodaAuroraBackdrop
import com.example.ui.viewmodel.AttachedBitmapItem
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.KodaViewModel
import java.util.UUID

private data class DevQuickAction(
    val label: String,
    val icon: ImageVector,
    val prefixPrompt: String
)

private val devQuickActions = listOf(
    DevQuickAction("Kod Yaz", Icons.Rounded.Code, "Bu tələb üçün təmiz, optimallaşdırılmış kod yaz: "),
    DevQuickAction("Debug Et", Icons.Rounded.BugReport, "Aşağıdakı xətanı təhlil et, səbəbini izah et və düzəldilmiş kodu ver:\n"),
    DevQuickAction("Refactor", Icons.Rounded.Tune, "Bu kodu daha oxunaqlı, modular və performanslı şəkildə refactor et:\n"),
    DevQuickAction("Fayl Yarat", Icons.Rounded.NoteAdd, "Aktiv layihədə yeni fayl yarat: "),
    DevQuickAction("Unit Test", Icons.Rounded.Science, "Bu modul üçün əhatəli unit testlər yaz: ")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeSpaceScreen(
    viewModel: KodaViewModel,
    onNavigateToProjects: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val personaState by viewModel.personaState.collectAsStateWithLifecycle()
    val messagesState by viewModel.codeMessagesState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val activeCodeSessionId by viewModel.activeCodeSessionId.collectAsStateWithLifecycle()
    val indexedFiles by viewModel.indexedFilesByProject.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val generatingMode by viewModel.generatingMode.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingReplyText.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val attachedImages by viewModel.attachedImages.collectAsStateWithLifecycle()
    val attachedFiles by viewModel.attachedFiles.collectAsStateWithLifecycle()
    val undoSnapshots by viewModel.undoSnapshots.collectAsStateWithLifecycle()
    val diffPreview by viewModel.diffPreview.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceListeningState.collectAsStateWithLifecycle()
    val speakingId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val draftPrompt by viewModel.draftPrompt.collectAsStateWithLifecycle()

    val persona = (personaState as? DataUiState.Success)?.data ?: UserPersona()
    val messages = (messagesState as? DataUiState.Success)?.data ?: emptyList()
    val codeSessions = remember(sessionsState) { viewModel.sessionsFor(WorkspaceMode.CODE) }
    val isCodeGenerating = isGenerating && generatingMode == WorkspaceMode.CODE

    var inputText by remember { mutableStateOf("") }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var showAttachFileSheet by remember { mutableStateOf(false) }
    var showAppCheckDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    LaunchedEffect(draftPrompt) {
        if (draftPrompt != null) {
            val consumed = viewModel.consumeDraftPrompt(WorkspaceMode.CODE)
            if (!consumed.isNullOrBlank()) {
                inputText = consumed
            }
        }
    }

    LaunchedEffect(messages.size, streamingText.length) {
        if (messages.isNotEmpty() || streamingText.isNotEmpty()) {
            val targetIndex = if (isCodeGenerating) messages.size else (messages.size - 1).coerceAtLeast(0)
            listState.animateScrollToItem(targetIndex)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ -> decoder.isMutableRequired = true }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
            }.getOrNull()
            if (bmp != null) {
                viewModel.addAttachedImage(
                    AttachedBitmapItem(
                        id = UUID.randomUUID().toString().take(8),
                        label = "Ekran şəkli",
                        bitmap = bmp
                    )
                )
            }
        }
    }

    val startVoiceInput = {
        viewModel.voiceManager.startListening { finalText ->
            inputText = if (inputText.isBlank()) finalText else "$inputText $finalText"
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceInput() else viewModel.voiceManager.clearError()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .kodaAuroraBackdrop(primaryGlow = EmeraldMint, secondaryGlow = ElectricCyan)
            .imePadding()
    ) {
        // Developer IDE-style Header
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            EmeraldMint.copy(alpha = 0.24f),
                                            ElectricCyan.copy(alpha = 0.22f)
                                        )
                                    )
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = "Kod Studiyası",
                                tint = EmeraldMint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Kod Studiyası",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = EmeraldMint.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (persona.preferredModelTier == ModelTier.DEEP.name) "Dərin" else "Sürətli",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = EmeraldMint,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onNavigateToProjects() }
                                    .padding(vertical = 2.dp)
                                    .testTag("code_active_project_bar")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = if (activeProject != null) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = activeProject?.let { "${it.name} · ${it.fileCount} fayl" }
                                        ?: "Qovluq qoş (Layihələr)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (activeProject != null) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showSessionsSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("code_sessions_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Kod sessiyaları",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.startNewSession(WorkspaceMode.CODE) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("new_code_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Yeni kod sessiyası",
                                tint = EmeraldMint
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            }
        }

        // Messages / Hero Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty() && !isCodeGenerating) {
                EmptyCodeHero(
                    activeProject = activeProject,
                    onLinkProject = onNavigateToProjects,
                    onQuickPrompt = { prompt ->
                        viewModel.sendMessage(prompt, WorkspaceMode.CODE)
                    }
                )
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatMessageBubble(
                            message = msg,
                            aiName = persona.aiName,
                            mode = WorkspaceMode.CODE,
                            isSpeaking = speakingId == msg.id,
                            hasActiveProject = activeProject != null,
                            undoKeys = undoSnapshots.keys,
                            onToggleSpeak = { viewModel.toggleSpeakMessage(msg.id, msg.text) },
                            onPreviewDiff = { act -> viewModel.openDiffPreview(msg.id, act) },
                            onExecuteAction = { act ->
                                viewModel.executeAction(msg.id, act, WorkspaceMode.CODE)
                            },
                            onUndoAction = { act ->
                                viewModel.undoFileAction(msg.id, act, WorkspaceMode.CODE)
                            },
                            onDismissAction = { actId ->
                                viewModel.dismissAction(msg.id, actId, WorkspaceMode.CODE)
                            }
                        )
                    }

                    if (isCodeGenerating) {
                        item(key = "code_streaming_item") {
                            StreamingBubble(
                                aiName = persona.aiName,
                                partialText = streamingText,
                                accentColor = EmeraldMint
                            )
                        }
                    }
                }
            }
        }

        AiErrorBanner(
            aiError = aiError,
            onFixAppCheck = { showAppCheckDialog = true },
            onDismiss = { viewModel.clearAiError() }
        )

        if (showAppCheckDialog) {
            AppCheckDebugDialog(onDismiss = { showAppCheckDialog = false })
        }

        VoiceStateBanner(
            voiceState = voiceState,
            onStopListening = { viewModel.voiceManager.stopListening() },
            onClearError = { viewModel.voiceManager.clearError() }
        )

        AttachedMediaStrip(
            attachedFiles = attachedFiles,
            attachedImages = attachedImages,
            onRemoveFile = { viewModel.removeAttachedFile(it) },
            onRemoveImage = { viewModel.removeAttachedImage(it) }
        )

        // Developer Quick-Action Strip above Composer
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    devQuickActions.forEach { qa ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.25f)),
                            onClick = {
                                inputText = if (inputText.isBlank()) qa.prefixPrompt
                                else "${qa.prefixPrompt}$inputText"
                            },
                            modifier = Modifier.testTag("dev_chip_${qa.label}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = qa.icon,
                                    contentDescription = null,
                                    tint = EmeraldMint,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = qa.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Code Composer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 10.dp, bottom = 10.dp, top = 2.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("code_attach_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = "Kod ekran şəkli əlavə et",
                            tint = IndigoPulse
                        )
                    }

                    if (activeProject != null) {
                        IconButton(
                            onClick = { showAttachFileSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("attach_project_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = "Layihədən fayl əlavə et",
                                tint = ElectricCyan
                            )
                        }
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = "Kod yazdır, xəta düzəlt və ya fayl yarat...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium,
                        maxLines = 5,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldMint,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = Color(0xFF0A101B),
                            unfocusedContainerColor = Color(0xFF090F19)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("code_prompt_input")
                    )

                    val isListening = voiceState is VoiceListeningState.Listening
                    IconButton(
                        onClick = {
                            if (isListening) {
                                viewModel.voiceManager.stopListening()
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) startVoiceInput()
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (isListening) MaterialTheme.colorScheme.errorContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .testTag("code_voice_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isListening) "Səsi dayandır" else "Səsli kod əmri",
                            tint = if (isListening) MaterialTheme.colorScheme.error else ElectricCyan
                        )
                    }

                    val canSend = inputText.isNotBlank() && !isGenerating
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) Brush.linearGradient(listOf(EmeraldMint, ElectricCyan))
                                else Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        MaterialTheme.colorScheme.surfaceVariant
                                    )
                                )
                            )
                            .clickable(enabled = canSend) {
                                val text = inputText
                                inputText = ""
                                viewModel.sendMessage(text, WorkspaceMode.CODE)
                            }
                            .testTag("send_code_prompt_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Koda göndər",
                            tint = if (canSend) Color(0xFF031712) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    diffPreview?.let { preview ->
        DiffPreviewBottomSheet(
            preview = preview,
            onConfirm = {
                viewModel.executeAction(preview.messageId, preview.action, WorkspaceMode.CODE)
            },
            onDismiss = { viewModel.closeDiffPreview() }
        )
    }

    if (showSessionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSessionsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            SessionsHistorySheetContent(
                title = "Kod Sessiyaları",
                sessions = codeSessions,
                activeSessionId = activeCodeSessionId,
                onSelect = { id ->
                    viewModel.selectSession(id, WorkspaceMode.CODE)
                    showSessionsSheet = false
                },
                onDelete = { id -> viewModel.deleteSession(id) },
                onNewChat = {
                    viewModel.startNewSession(WorkspaceMode.CODE)
                    showSessionsSheet = false
                }
            )
        }
    }

    if (showAttachFileSheet && activeProject != null) {
        val proj = activeProject!!
        val files = indexedFiles[proj.id].orEmpty()
        ModalBottomSheet(
            onDismissRequest = { showAttachFileSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AttachFileSheetContent(
                projectName = proj.name,
                files = files,
                onSelectFile = { node ->
                    viewModel.attachProjectFileToPrompt(proj.id, node)
                    showAttachFileSheet = false
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyCodeHero(
    activeProject: ProjectProfile?,
    onLinkProject: () -> Unit,
    onQuickPrompt: (String) -> Unit
) {
    val languages = listOf("Kotlin", "Python", "TypeScript", "Rust", "Go", "C++", "SQL")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            EmeraldMint.copy(alpha = 0.24f),
                            ElectricCyan.copy(alpha = 0.16f)
                        )
                    )
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = "Kod Studiyası İkonu",
                tint = EmeraldMint,
                modifier = Modifier.size(42.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Kod Studiyası",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Bütün proqramlaşdırma dillərində təmiz kod yaz, layihə qovluqlarını analiz et və diff önizləmə ilə fayllara tətbiq et.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 460.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.widthIn(max = 480.dp)
        ) {
            languages.forEach { lang ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.22f))
                ) {
                    Text(
                        text = lang,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = EmeraldMint,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (activeProject == null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onLinkProject,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldMint,
                    contentColor = Color(0xFF031A13)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("hero_link_project_button")
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Telefondan layihə qovluğu seç",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        val starters = listOf(
            "Kotlin Jetpack Compose-də animasiyalı BottomBar komponenti yaz",
            "Python FastAPI ilə JWT autentifikasiyalı REST API şablonu qur",
            "Rust-da təhlükəsiz async TCP fayl serveri nümunəsi göstər",
            "Aktiv layihənin arxitekturasını analiz et və yaxşılaşdırma planı yaz"
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            starters.forEach { sample ->
                Surface(
                    color = Color(0xFF0D1523),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onQuickPrompt(sample) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = EmeraldMint,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
