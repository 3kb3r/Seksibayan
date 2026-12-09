package com.example.ui.workspace

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.ActionStatus
import com.example.data.model.AiActionRecord
import com.example.data.model.ChatMessageRecord
import com.example.data.model.ChatSession
import com.example.data.model.ProjectFileNode
import com.example.device.VoiceListeningState
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoPulse
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.AttachedBitmapItem
import com.example.ui.viewmodel.AttachedFileItem
import com.example.ui.viewmodel.DiffPreviewState

@Composable
fun ChatMessageBubble(
    message: ChatMessageRecord,
    aiName: String,
    mode: WorkspaceMode,
    isSpeaking: Boolean,
    hasActiveProject: Boolean,
    undoKeys: Set<String>,
    onToggleSpeak: () -> Unit,
    onPreviewDiff: (AiActionRecord) -> Unit,
    onExecuteAction: (AiActionRecord) -> Unit,
    onUndoAction: (AiActionRecord) -> Unit,
    onDismissAction: (String) -> Unit
) {
    val context = LocalContext.current
    val isUser = message.role == "user"
    var copiedReply by remember(message.id, message.text) { mutableStateOf(false) }

    val modeAccent = if (mode == WorkspaceMode.CHAT) IndigoPulse else EmeraldMint
    val userBrush = if (mode == WorkspaceMode.CHAT) {
        Brush.linearGradient(listOf(IndigoContainer, CyanContainer))
    } else {
        Brush.linearGradient(listOf(Color(0xFF0A3327), CyanContainer))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (isUser) Color.Transparent else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            border = BorderStroke(
                1.dp,
                if (isUser) modeAccent.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
            ),
            modifier = Modifier
                .widthIn(max = 620.dp)
                .then(
                    if (isUser) {
                        Modifier.background(
                            brush = userBrush,
                            shape = RoundedCornerShape(
                                topStart = 20.dp,
                                topEnd = 20.dp,
                                bottomStart = 20.dp,
                                bottomEnd = 6.dp
                            )
                        )
                    } else Modifier
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_koda_avatar_1796737998286),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                text = aiName,
                                style = MaterialTheme.typography.titleSmall,
                                color = ElectricCyan
                            )
                            Surface(
                                color = modeAccent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (mode == WorkspaceMode.CHAT) "Söhbət" else "Kod",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = modeAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("reply", message.text))
                                    copiedReply = true
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (copiedReply) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = "Cavabı kopyala",
                                    tint = if (copiedReply) EmeraldMint else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = onToggleSpeak,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("tts_speak_button_${message.id}")
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (isSpeaking) "Səsi dayandır" else "Səsli oxu",
                                    tint = if (isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (message.attachedFileNames.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.attachedFileNames.forEach { fname ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = fname,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                if (isUser) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                } else {
                    FormattedAiContent(rawText = message.text)
                }

                message.actions.forEach { action ->
                    if (action.statusEnum() != ActionStatus.DISMISSED) {
                        ActionProposalCard(
                            action = action,
                            canUndo = action.actionId in undoKeys,
                            hasActiveProject = hasActiveProject,
                            onPreviewDiff = { onPreviewDiff(action) },
                            onExecute = { onExecuteAction(action) },
                            onUndo = { onUndoAction(action) },
                            onDismiss = { onDismissAction(action.actionId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StreamingBubble(
    aiName: String,
    partialText: String,
    accentColor: Color = ElectricCyan
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 620.dp)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = accentColor
                )
                Text(
                    text = "$aiName düşünür və yazır...",
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor
                )
            }
            if (partialText.isNotBlank()) {
                FormattedAiContent(rawText = partialText)
            }
        }
    }
}

@Composable
fun AiErrorBanner(
    aiError: String?,
    onFixAppCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(visible = aiError != null) {
        val isAppCheckError = aiError?.contains("app check", ignoreCase = true) == true
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = aiError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                if (isAppCheckError && BuildConfig.DEBUG) {
                    TextButton(
                        onClick = onFixAppCheck,
                        modifier = Modifier.testTag("fix_appcheck_error_button")
                    ) {
                        Text(
                            text = "Tokeni düzəlt",
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Xətanı bağla",
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceStateBanner(
    voiceState: VoiceListeningState,
    onStopListening: () -> Unit,
    onClearError: () -> Unit
) {
    AnimatedVisibility(visible = voiceState !is VoiceListeningState.Idle) {
        when (voiceState) {
            is VoiceListeningState.Listening -> {
                VoicePulseBar(
                    partialText = voiceState.partialText,
                    onStop = onStopListening
                )
            }
            is VoiceListeningState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = voiceState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearError) {
                            Text("Bağla")
                        }
                    }
                }
            }
            VoiceListeningState.Idle -> Unit
        }
    }
}

@Composable
fun VoicePulseBar(
    partialText: String,
    onStop: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "voice_pulse")
    val scale by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Dinləyir",
                tint = ElectricCyan,
                modifier = Modifier
                    .size(24.dp)
                    .scale(scale)
            )
            Text(
                text = partialText.ifBlank { "Dinləyirəm, danışın..." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onStop) {
                Text("Dayandır")
            }
        }
    }
}

@Composable
fun AttachedMediaStrip(
    attachedFiles: List<AttachedFileItem>,
    attachedImages: List<AttachedBitmapItem>,
    onRemoveFile: (String) -> Unit,
    onRemoveImage: (String) -> Unit
) {
    if (attachedFiles.isEmpty() && attachedImages.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        attachedFiles.forEach { file ->
            AssistChip(
                onClick = { onRemoveFile(file.relativePath) },
                label = { Text(file.name, maxLines = 1) },
                trailingIcon = {
                    Icon(Icons.Rounded.Close, contentDescription = "Sil", modifier = Modifier.size(16.dp))
                }
            )
        }
        attachedImages.forEach { img ->
            Box(modifier = Modifier.size(52.dp)) {
                Image(
                    bitmap = img.bitmap.asImageBitmap(),
                    contentDescription = img.label,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clickable { onRemoveImage(img.id) }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Şəkli sil",
                        tint = Color.White,
                        modifier = Modifier.padding(3.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiffPreviewBottomSheet(
    preview: DiffPreviewState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Fayl Dəyişikliyi Önizləməsi",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = preview.action.targetPath,
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )

            Surface(
                color = Color(0xFF06090F),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    if (preview.beforeContent != null) {
                        Text(
                            text = "--- ƏVVƏLKİ (mövcud) ---",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = preview.beforeContent.take(3000),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color(0xFFFCA5A5)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text(
                        text = "+++ YENİ MƏZMUN +++",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldMint
                    )
                    Text(
                        text = preview.afterContent.ifBlank { "(Fayl silinəcək)" }.take(4000),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = Color(0xFFA7F3D0)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Bağla")
                }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_diff_apply_button")
                ) {
                    Text("Təsdiqlə və Yaz")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun SessionsHistorySheetContent(
    title: String,
    sessions: List<ChatSession>,
    activeSessionId: String?,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onNewChat: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onNewChat) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Yeni")
            }
        }
        if (sessions.isEmpty()) {
            Text(
                text = "Hələ qeyd yoxdur.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 18.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    val selected = session.id == activeSessionId
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(session.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (session.lastPreview.isNotBlank()) {
                                    Text(
                                        text = session.lastPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { onDelete(session.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Sil",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun AttachFileSheetContent(
    projectName: String,
    files: List<ProjectFileNode>,
    onSelectFile: (ProjectFileNode) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(files, query) {
        if (query.isBlank()) files else files.filter {
            it.relativePath.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "$projectName — Fayl Əlavə Et",
            style = MaterialTheme.typography.titleLarge
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Fayl axtar...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(
            modifier = Modifier.heightIn(max = 340.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filtered.take(80), key = { it.relativePath }) { node ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFile(node) }
                ) {
                    Text(
                        text = node.relativePath,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
