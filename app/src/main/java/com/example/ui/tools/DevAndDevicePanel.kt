package com.example.ui.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ActionType
import com.example.data.model.AiActionRecord
import com.example.data.model.DeviceIntentType
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

private enum class DevUtilityKind(val label: String) {
    JSON("JSON"),
    BASE64("Base64"),
    REGEX("Regex"),
    CRYPTO("UUID & Hash")
}

@Composable
fun DevAndDevicePanel(
    onExecuteDeviceAction: (AiActionRecord) -> Unit,
    onSendToWorkspace: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedUtility by remember { mutableStateOf(DevUtilityKind.JSON) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick Phone & Pomodoro Timer Card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Fokus Taymerləri & Sürətli Telefon İdarəsi",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Bir toxunuşla kodlaşdırma taymeri qurun və ya sistem ayarlarını açın",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionButton(
                        label = "25 dəq Fokus",
                        icon = Icons.Rounded.Timer,
                        testTag = "quick_timer_25m",
                        onClick = {
                            onExecuteDeviceAction(
                                AiActionRecord(
                                    actionId = "timer_25",
                                    type = ActionType.DEVICE_INTENT.name,
                                    title = "Kodlaşdırma Fokus (25 dəq)",
                                    deviceIntentType = DeviceIntentType.SET_TIMER.name,
                                    intentPayload = """{"seconds":1500,"message":"KodaAI Fokus Vaxtı"}"""
                                )
                            )
                        }
                    )
                    QuickActionButton(
                        label = "5 dəq Fasilə",
                        icon = Icons.Rounded.Timer,
                        testTag = "quick_timer_5m",
                        onClick = {
                            onExecuteDeviceAction(
                                AiActionRecord(
                                    actionId = "timer_5",
                                    type = ActionType.DEVICE_INTENT.name,
                                    title = "Qısa Fasilə (5 dəq)",
                                    deviceIntentType = DeviceIntentType.SET_TIMER.name,
                                    intentPayload = """{"seconds":300,"message":"KodaAI Fasilə"}"""
                                )
                            )
                        }
                    )
                    QuickActionButton(
                        label = "08:00 Budilnik",
                        icon = Icons.Rounded.Alarm,
                        testTag = "quick_alarm_0800",
                        onClick = {
                            onExecuteDeviceAction(
                                AiActionRecord(
                                    actionId = "alarm_8",
                                    type = ActionType.DEVICE_INTENT.name,
                                    title = "Səhər Kodlaşdırma",
                                    deviceIntentType = DeviceIntentType.SET_ALARM.name,
                                    intentPayload = """{"hour":8,"minute":0,"message":"Səhər İş Vaxtı"}"""
                                )
                            )
                        }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickSettingsChip("Wi-Fi", Icons.Rounded.Wifi, "wifi", onExecuteDeviceAction)
                    QuickSettingsChip("Bluetooth", Icons.Rounded.Bluetooth, "bluetooth", onExecuteDeviceAction)
                    QuickSettingsChip("Ekran", Icons.Rounded.Brightness6, "display", onExecuteDeviceAction)
                    QuickSettingsChip("Batareya", Icons.Rounded.BatteryChargingFull, "battery", onExecuteDeviceAction)
                }
            }
        }

        // Offline Developer Toolkit
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = EmeraldMint,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Offline Proqramçı Alətləri",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "İnternet olmadan JSON, Base64, Regex və SHA-256/UUID ilə işləyin",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DevUtilityKind.entries.forEach { kind ->
                        FilterChip(
                            selected = selectedUtility == kind,
                            onClick = { selectedUtility = kind },
                            label = { Text(kind.label) },
                            modifier = Modifier.testTag("dev_tool_chip_${kind.name.lowercase()}")
                        )
                    }
                }

                when (selectedUtility) {
                    DevUtilityKind.JSON -> JsonFormatterCard(
                        context = context,
                        onNotify = onNotify,
                        onSendToWorkspace = onSendToWorkspace
                    )
                    DevUtilityKind.BASE64 -> Base64ToolCard(context = context, onNotify = onNotify)
                    DevUtilityKind.REGEX -> RegexTesterCard()
                    DevUtilityKind.CRYPTO -> CryptoUuidCard(context = context, onNotify = onNotify)
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label)
    }
}

@Composable
private fun QuickSettingsChip(
    label: String,
    icon: ImageVector,
    target: String,
    onExecute: (AiActionRecord) -> Unit
) {
    FilterChip(
        selected = false,
        onClick = {
            onExecute(
                AiActionRecord(
                    actionId = "settings_$target",
                    type = ActionType.DEVICE_INTENT.name,
                    title = "$label ayarları",
                    deviceIntentType = DeviceIntentType.OPEN_SETTINGS.name,
                    intentPayload = """{"target":"$target"}"""
                )
            )
        },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = { Text(label) },
        modifier = Modifier.testTag("quick_settings_$target")
    )
}

@Composable
private fun JsonFormatterCard(
    context: Context,
    onNotify: (String) -> Unit,
    onSendToWorkspace: (String) -> Unit
) {
    var input by remember { mutableStateOf("""{"app":"KodaAI","languages":["Kotlin","Python","Rust"],"secure":true}""") }
    var output by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("JSON mətni") },
            minLines = 3,
            maxLines = 7,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dev_json_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val trimmed = input.trim()
                    runCatching {
                        when {
                            trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
                            trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
                            else -> error("JSON '{' və ya '[' ilə başlamalıdır.")
                        }
                    }.onSuccess {
                        output = it
                        errorMsg = null
                    }.onFailure {
                        errorMsg = it.localizedMessage ?: "Yanlış JSON sintaksisi"
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("dev_json_format_button")
            ) {
                Icon(Icons.Rounded.DataObject, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Formatla")
            }

            OutlinedButton(
                onClick = {
                    val trimmed = input.trim()
                    runCatching {
                        when {
                            trimmed.startsWith("{") -> JSONObject(trimmed).toString()
                            trimmed.startsWith("[") -> JSONArray(trimmed).toString()
                            else -> error("JSON '{' və ya '[' ilə başlamalıdır.")
                        }
                    }.onSuccess {
                        output = it
                        errorMsg = null
                    }.onFailure {
                        errorMsg = it.localizedMessage ?: "Yanlış JSON sintaksisi"
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("dev_json_minify_button")
            ) {
                Text("Sıxışdır")
            }
        }

        errorMsg?.let { err ->
            Text(
                text = "Sintaksis xətası: $err",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (output.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Düzgün JSON", style = MaterialTheme.typography.labelMedium, color = EmeraldMint)
                        Row {
                            IconButton(
                                onClick = {
                                    copyToClipboardTool(context, "JSON", output)
                                    onNotify("JSON kopyalandı")
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Kopyala")
                            }
                            IconButton(
                                onClick = {
                                    onSendToWorkspace("Bu JSON strukturu üçün Kotlin və TypeScript data modelləri yarat:\n```json\n$output\n```")
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Studiyoda model yarat", tint = ElectricCyan)
                            }
                        }
                    }
                    Text(
                        text = output,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    )
                }
            }
        }
    }
}

@Composable
private fun Base64ToolCard(
    context: Context,
    onNotify: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("Mətn və ya Base64 sətri") },
            minLines = 3,
            maxLines = 6,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dev_base64_input")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    output = Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                    errorMsg = null
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("dev_base64_encode_button")
            ) {
                Text("Encode")
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        String(Base64.decode(input.trim(), Base64.DEFAULT), Charsets.UTF_8)
                    }.onSuccess {
                        output = it
                        errorMsg = null
                    }.onFailure {
                        errorMsg = "Keçərli Base64 sətri deyil."
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("dev_base64_decode_button")
            ) {
                Text("Decode")
            }
        }
        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        if (output.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = output,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            copyToClipboardTool(context, "Base64", output)
                            onNotify("Nəticə kopyalandı")
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Kopyala")
                    }
                }
            }
        }
    }
}

@Composable
private fun RegexTesterCard() {
    var pattern by remember { mutableStateOf("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b""") }
    var sampleText by remember { mutableStateOf("Əlaqə: dev@koda.az və ya info@example.com") }

    val matchesResult = remember(pattern, sampleText) {
        runCatching {
            if (pattern.isEmpty()) emptyList()
            else Regex(pattern).findAll(sampleText).map { it.value to it.range }.toList()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = pattern,
            onValueChange = { pattern = it },
            label = { Text("Regex şablonu") },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dev_regex_pattern_input")
        )
        OutlinedTextField(
            value = sampleText,
            onValueChange = { sampleText = it },
            label = { Text("Test mətni") },
            minLines = 2,
            maxLines = 5,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dev_regex_sample_input")
        )

        matchesResult.onSuccess { list ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Tapılan uyğunluq sayı: ${list.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (list.isNotEmpty()) EmeraldMint else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    list.take(12).forEachIndexed { idx, (value, range) ->
                        Text(
                            text = "#${idx + 1} [${range.first}..${range.last}]: $value",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = ElectricCyan
                        )
                    }
                }
            }
        }.onFailure { err ->
            Text(
                text = "Regex xətası: ${err.localizedMessage}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun CryptoUuidCard(
    context: Context,
    onNotify: (String) -> Unit
) {
    var uuidValue by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var hashInput by remember { mutableStateOf("KodaAI") }

    val sha256 = remember(hashInput) { digestHex("SHA-256", hashInput) }
    val md5 = remember(hashInput) { digestHex("MD5", hashInput) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("UUID v4", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Text(
                        text = uuidValue,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = { uuidValue = UUID.randomUUID().toString() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dev_uuid_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Yeni UUID yarat")
                }
                IconButton(
                    onClick = {
                        copyToClipboardTool(context, "UUID", uuidValue)
                        onNotify("UUID kopyalandı")
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "UUID kopyala")
                }
            }
        }

        OutlinedTextField(
            value = hashInput,
            onValueChange = { hashInput = it },
            label = { Text("Hash ediləcək mətn") },
            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dev_hash_input")
        )

        HashRow(title = "SHA-256", value = sha256, context = context, onNotify = onNotify)
        HashRow(title = "MD5", value = md5, context = context, onNotify = onNotify)
    }
}

@Composable
private fun HashRow(
    title: String,
    value: String,
    context: Context,
    onNotify: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelSmall, color = EmeraldMint)
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = {
                    copyToClipboardTool(context, title, value)
                    onNotify("$title kopyalandı")
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "$title kopyala")
            }
        }
    }
}

private fun digestHex(algorithm: String, input: String): String {
    val bytes = MessageDigest.getInstance(algorithm).digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

private fun copyToClipboardTool(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
