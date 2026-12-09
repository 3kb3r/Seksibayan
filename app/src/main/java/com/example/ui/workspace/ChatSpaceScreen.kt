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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ModelTier
import com.example.data.model.UserPersona
import com.example.device.VoiceListeningState
import com.example.firebase.AppCheckDebugDialog
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndigoPulse
import com.example.ui.theme.kodaAuroraBackdrop
import com.example.ui.viewmodel.AttachedBitmapItem
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.KodaViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSpaceScreen(
    viewModel: KodaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val personaState by viewModel.personaState.collectAsStateWithLifecycle()
    val messagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val activeChatSessionId by viewModel.activeChatSessionId.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val generatingMode by viewModel.generatingMode.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingReplyText.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val attachedImages by viewModel.attachedImages.collectAsStateWithLifecycle()
    val undoSnapshots by viewModel.undoSnapshots.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceListeningState.collectAsStateWithLifecycle()
    val speakingId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val draftPrompt by viewModel.draftPrompt.collectAsStateWithLifecycle()

    val persona = (personaState as? DataUiState.Success)?.data ?: UserPersona()
    val messages = (messagesState as? DataUiState.Success)?.data ?: emptyList()
    val chatSessions = remember(sessionsState) { viewModel.sessionsFor(WorkspaceMode.CHAT) }
    val isChatGenerating = isGenerating && generatingMode == WorkspaceMode.CHAT

    var inputText by remember { mutableStateOf("") }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var showAppCheckDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    LaunchedEffect(draftPrompt) {
        if (draftPrompt != null) {
            val consumed = viewModel.consumeDraftPrompt(WorkspaceMode.CHAT)
            if (!consumed.isNullOrBlank()) {
                inputText = consumed
            }
        }
    }

    LaunchedEffect(messages.size, streamingText.length) {
        if (messages.isNotEmpty() || streamingText.isNotEmpty()) {
            val targetIndex = if (isChatGenerating) messages.size else (messages.size - 1).coerceAtLeast(0)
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
                        label = "Şəkil",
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
            .kodaAuroraBackdrop(primaryGlow = IndigoPulse, secondaryGlow = ElectricCyan)
            .imePadding()
    ) {
        // Glassmorphic Chat Header
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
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
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .border(
                                    1.5.dp,
                                    Brush.linearGradient(listOf(IndigoPulse, ElectricCyan)),
                                    CircleShape
                                )
                                .padding(2.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_koda_avatar_1796737998286),
                                contentDescription = "AI Avatar",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = persona.aiName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = IndigoPulse.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Söhbət",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IndigoPulse,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (persona.preferredModelTier == ModelTier.DEEP.name) {
                                    "Dərin Zəka · Şəxsi Köməkçi"
                                } else {
                                    "Sürətli Rejim · Şəxsi Köməkçi"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showSessionsSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_sessions_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Söhbət tarixçəsi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.startNewSession(WorkspaceMode.CHAT) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("new_normal_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Yeni söhbət",
                                tint = ElectricCyan
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            }
        }

        // Messages Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty() && !isChatGenerating) {
                EmptyChatHero(
                    aiName = persona.aiName,
                    onQuickPrompt = { prompt ->
                        viewModel.sendMessage(prompt, WorkspaceMode.CHAT)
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
                            mode = WorkspaceMode.CHAT,
                            isSpeaking = speakingId == msg.id,
                            hasActiveProject = false,
                            undoKeys = undoSnapshots.keys,
                            onToggleSpeak = { viewModel.toggleSpeakMessage(msg.id, msg.text) },
                            onPreviewDiff = { },
                            onExecuteAction = { act ->
                                viewModel.executeAction(msg.id, act, WorkspaceMode.CHAT)
                            },
                            onUndoAction = { },
                            onDismissAction = { actId ->
                                viewModel.dismissAction(msg.id, actId, WorkspaceMode.CHAT)
                            }
                        )
                    }

                    if (isChatGenerating) {
                        item(key = "chat_streaming_item") {
                            StreamingBubble(
                                aiName = persona.aiName,
                                partialText = streamingText,
                                accentColor = IndigoPulse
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
            attachedFiles = emptyList(),
            attachedImages = attachedImages,
            onRemoveFile = {},
            onRemoveImage = { viewModel.removeAttachedImage(it) }
        )

        // Airy Pill Chat Composer
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_attach_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = "Şəkil əlavə et",
                            tint = IndigoPulse
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = "İstədiyini soruş və ya səsli danış...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = IndigoPulse,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_prompt_input")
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
                            .testTag("chat_voice_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isListening) "Səsi dayandır" else "Səsli danış",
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
                                if (canSend) Brush.linearGradient(listOf(IndigoPulse, ElectricCyan))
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
                                viewModel.sendMessage(text, WorkspaceMode.CHAT)
                            }
                            .testTag("send_chat_prompt_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Göndər",
                            tint = if (canSend) Color(0xFF04101A) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showSessionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSessionsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            SessionsHistorySheetContent(
                title = "Söhbət Tarixçəsi",
                sessions = chatSessions,
                activeSessionId = activeChatSessionId,
                onSelect = { id ->
                    viewModel.selectSession(id, WorkspaceMode.CHAT)
                    showSessionsSheet = false
                },
                onDelete = { id -> viewModel.deleteSession(id) },
                onNewChat = {
                    viewModel.startNewSession(WorkspaceMode.CHAT)
                    showSessionsSheet = false
                }
            )
        }
    }
}

@Composable
private fun EmptyChatHero(
    aiName: String,
    onQuickPrompt: (String) -> Unit
) {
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
                .size(92.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(IndigoPulse.copy(alpha = 0.3f), ElectricCyan.copy(alpha = 0.1f))
                    )
                )
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(IndigoPulse, ElectricCyan)),
                    CircleShape
                )
                .padding(5.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_koda_avatar_1796737998286),
                contentDescription = "AI Avatar",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Salam! Mən $aiName",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Normal söhbət məkanındasan — sual ver, tərcümə et, ideya al və ya telefon əmrlərini icra et. Kod yazmaq üçün altdan Kod bölməsinə keçə bilərsən.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 460.dp)
        )

        Spacer(modifier = Modifier.height(22.dp))

        val starters = listOf(
            "Bu gün üçün məhsuldar gündəlik plan qur",
            "Kvant kompüterlərini sadə və aydın dillə izah et",
            "Sabah saat 08:00-a 'Sabah planı' budilniki qur",
            "İngiliscə iş görüşməsi üçün peşəkar mesaj yaz"
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            starters.forEach { sample ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, IndigoPulse.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onQuickPrompt(sample) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = IndigoPulse,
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
