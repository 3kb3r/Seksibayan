package com.example.ui.workspace

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Difference
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.model.ActionStatus
import com.example.data.model.ActionType
import com.example.data.model.AiActionRecord
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFontFamily

sealed interface MessageSegment {
    data class Prose(val text: String) : MessageSegment
    data class CodeBlock(val language: String, val code: String) : MessageSegment
}

fun parseMessageSegments(raw: String): List<MessageSegment> {
    val segments = mutableListOf<MessageSegment>()
    val regex = Regex("```([a-zA-Z0-9_+\\-#.]*)\\s*\\n([\\s\\S]*?)```")
    var lastIndex = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > lastIndex) {
            val prose = raw.substring(lastIndex, match.range.first).trim()
            if (prose.isNotEmpty()) segments.add(MessageSegment.Prose(prose))
        }
        val lang = match.groupValues[1].ifBlank { "code" }
        val code = match.groupValues[2].trimEnd()
        segments.add(MessageSegment.CodeBlock(lang, code))
        lastIndex = match.range.last + 1
    }
    if (lastIndex < raw.length) {
        val tail = raw.substring(lastIndex).trim()
        if (tail.isNotEmpty()) segments.add(MessageSegment.Prose(tail))
    }
    if (segments.isEmpty() && raw.isNotBlank()) {
        segments.add(MessageSegment.Prose(raw))
    }
    return segments
}

@Composable
fun FormattedAiContent(
    rawText: String,
    modifier: Modifier = Modifier
) {
    val segments = remember(rawText) { parseMessageSegments(rawText) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        segments.forEach { segment ->
            when (segment) {
                is MessageSegment.Prose -> {
                    SelectionContainer {
                        Text(
                            text = formatInlineMarkdown(segment.text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                is MessageSegment.CodeBlock -> {
                    CodeBlockCard(language = segment.language, code = segment.code)
                }
            }
        }
    }
}

private fun formatInlineMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = ElectricCyan,
                            background = Color(0xFF0C222C)
                        )
                    ) {
                        append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                    continue
                }
            }
            append(text[i])
            i++
        }
    }
}

@Composable
fun CodeBlockCard(
    language: String,
    code: String
) {
    val context = LocalContext.current
    var copied by remember(code) { mutableStateOf(false) }
    val lineCount = remember(code) { code.lines().size }

    Surface(
        color = Color(0xFF05080F),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E1524))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = EmeraldMint.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = language.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldMint,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "$lineCount sətir",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (copied) EmeraldMint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("code", code))
                        copied = true
                    },
                    modifier = Modifier.testTag("copy_code_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "Kodu kopyala",
                            tint = if (copied) EmeraldMint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (copied) "Kopyalandı" else "Kopyala",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (copied) EmeraldMint else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = highlightCodeLines(code),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                        ),
                        color = Color(0xFFE2E8F0)
                    )
                }
            }
        }
    }
}

private fun highlightCodeLines(code: String): AnnotatedString {
    val keywords = setOf(
        "fun", "val", "var", "class", "interface", "object", "return", "if", "else",
        "when", "for", "while", "import", "package", "def", "async", "await", "const",
        "let", "function", "export", "from", "struct", "impl", "fn", "pub", "use",
        "public", "private", "void", "int", "String", "Boolean", "true", "false", "null"
    )
    return buildAnnotatedString {
        val lines = code.split('\n')
        lines.forEachIndexed { idx, line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith("//") || trimmed.startsWith("#")) {
                withStyle(SpanStyle(color = Color(0xFF64748B))) {
                    append(line)
                }
            } else {
                val tokenRegex = Regex("(\"[^\"]*\"|'[^']*'|\\b[A-Za-z_][A-Za-z0-9_]*\\b|\\b\\d+\\b)")
                var cursor = 0
                for (m in tokenRegex.findAll(line)) {
                    if (m.range.first > cursor) {
                        append(line.substring(cursor, m.range.first))
                    }
                    val tok = m.value
                    when {
                        tok.startsWith("\"") || tok.startsWith("'") -> {
                            withStyle(SpanStyle(color = EmeraldMint)) { append(tok) }
                        }
                        tok in keywords -> {
                            withStyle(SpanStyle(color = ElectricCyan, fontWeight = FontWeight.Medium)) {
                                append(tok)
                            }
                        }
                        tok.all { it.isDigit() } -> {
                            withStyle(SpanStyle(color = Color(0xFFFBBF24))) { append(tok) }
                        }
                        else -> append(tok)
                    }
                    cursor = m.range.last + 1
                }
                if (cursor < line.length) append(line.substring(cursor))
            }
            if (idx < lines.lastIndex) append('\n')
        }
    }
}

@Composable
fun ActionProposalCard(
    action: AiActionRecord,
    canUndo: Boolean,
    hasActiveProject: Boolean,
    onPreviewDiff: () -> Unit,
    onExecute: () -> Unit,
    onUndo: () -> Unit,
    onDismiss: () -> Unit
) {
    val actionType = action.actionTypeEnum()
    val status = action.statusEnum()

    val icon = when (actionType) {
        ActionType.FILE_CREATE -> Icons.AutoMirrored.Rounded.NoteAdd
        ActionType.FILE_PATCH -> Icons.Rounded.EditNote
        ActionType.FILE_DELETE -> Icons.Rounded.DeleteOutline
        ActionType.DEVICE_INTENT -> Icons.Rounded.SettingsApplications
        ActionType.MEMORY_SAVE -> Icons.Rounded.Psychology
    }

    val accentColor = when (status) {
        ActionStatus.APPLIED -> MaterialTheme.colorScheme.secondary
        ActionStatus.FAILED -> MaterialTheme.colorScheme.error
        ActionStatus.DISMISSED -> MaterialTheme.colorScheme.outline
        ActionStatus.PENDING -> when (actionType) {
            ActionType.FILE_DELETE -> MaterialTheme.colorScheme.error
            ActionType.DEVICE_INTENT -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        }
    }

    val statusText = when (status) {
        ActionStatus.PENDING -> "Təsdiq gözləyir"
        ActionStatus.APPLIED -> "İcra edildi"
        ActionStatus.DISMISSED -> "Ləğv edildi"
        ActionStatus.FAILED -> "Xəta baş verdi"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = accentColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (action.deviceIntentType.contains("ALARM")) Icons.Rounded.Alarm else icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = action.title.ifBlank { "Əməliyyat" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (action.targetPath.isNotBlank()) {
                        Text(
                            text = action.targetPath,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    color = accentColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (action.description.isNotBlank()) {
                Text(
                    text = action.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if ((actionType == ActionType.FILE_CREATE || actionType == ActionType.FILE_PATCH || actionType == ActionType.FILE_DELETE) &&
                !hasActiveProject && status == ActionStatus.PENDING
            ) {
                Text(
                    text = "Qeyd: Fayla yazmaq üçün Layihələr bölməsindən qovluq seçin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            when (status) {
                ActionStatus.PENDING, ActionStatus.FAILED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (actionType in listOf(ActionType.FILE_CREATE, ActionType.FILE_PATCH, ActionType.FILE_DELETE)) {
                            OutlinedButton(
                                onClick = onPreviewDiff,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("preview_diff_button_${action.actionId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Difference,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Önizləmə")
                            }
                        }
                        Button(
                            onClick = onExecute,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color(0xFF071017)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("execute_action_button_${action.actionId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (actionType == ActionType.DEVICE_INTENT) "İcra et" else "Təsdiqlə")
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dismiss_action_button_${action.actionId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Ləğv et",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                ActionStatus.APPLIED -> {
                    if (canUndo) {
                        OutlinedButton(
                            onClick = onUndo,
                            modifier = Modifier.testTag("undo_action_button_${action.actionId}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Geri qaytar (Undo)")
                        }
                    }
                }
                ActionStatus.DISMISSED -> Unit
            }
        }
    }
}
