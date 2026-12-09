package com.example.firebase

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.ElectricCyan

@Composable
fun AppCheckDebugCard(
    modifier: Modifier = Modifier,
    onStatusMessage: (String) -> Unit = {}
) {
    if (!BuildConfig.DEBUG) return

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var currentToken by remember { mutableStateOf(getDebugAppCheckToken(context).orEmpty()) }
    var customTokenInput by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf<String?>(null) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = ElectricCyan)
                Column {
                    Text(
                        text = "Firebase App Check (Real Telefon)",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = "APK telefonda açıldıqda bu cihazın Debug Token-ini Firebase Console → App Check → Manage debug tokens bölməsinə əlavə edin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        text = currentToken.ifBlank { "Token tapılmadı" },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (currentToken.isNotBlank()) {
                            clipboard.setText(AnnotatedString(currentToken))
                            val msg = "Debug token kopyalandı."
                            statusText = msg
                            onStatusMessage(msg)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_appcheck_token_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kopyala")
                }

                OutlinedButton(
                    onClick = {
                        val url = getFirebaseAppCheckConsoleUrl(context)
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_appcheck_console_button")
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("App Check Aç")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            OutlinedTextField(
                value = customTokenInput,
                onValueChange = { customTokenInput = it },
                label = { Text("Və ya Firebase-də yaradılan tokeni yapışdır") },
                placeholder = { Text("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_appcheck_token_input")
            )

            OutlinedButton(
                onClick = {
                    val saved = saveDebugAppCheckToken(context, customTokenInput)
                    if (saved) {
                        currentToken = getDebugAppCheckToken(context).orEmpty()
                        customTokenInput = ""
                        val msg = "Token saxlandı! Tətbiqi bağlayıb yenidən açın."
                        statusText = msg
                        onStatusMessage(msg)
                    } else {
                        statusText = "Keçərli token daxil edin."
                    }
                },
                enabled = customTokenInput.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_appcheck_token_button")
            ) {
                Text("Tokeni Yadda Saxla")
            }

            if (statusText != null) {
                Text(
                    text = statusText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyan
                )
            }
        }
    }
}

@Composable
fun AppCheckDebugDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI Bağlantısı (App Check)") },
        text = {
            AppCheckDebugCard()
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Bağla")
            }
        }
    )
}
