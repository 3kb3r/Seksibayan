package com.example.ui.persona

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ModelTier
import com.example.data.model.UserPersona
import com.example.firebase.AppCheckDebugCard
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutUser
import com.example.ui.theme.ElectricCyan
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.KodaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonaScreen(
    viewModel: KodaViewModel,
    onGoogleLinkedFromGuest: () -> Unit,
    onExitGuestMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val personaState by viewModel.personaState.collectAsStateWithLifecycle()
    val loadedPersona = (personaState as? DataUiState.Success)?.data ?: UserPersona()

    var aiName by remember { mutableStateOf(loadedPersona.aiName) }
    var personaStyle by remember { mutableStateOf(loadedPersona.personaStyle) }
    var responseLanguage by remember { mutableStateOf(loadedPersona.responseLanguage) }
    var selectedLanguages by remember { mutableStateOf(loadedPersona.preferredLanguages) }
    var autoSpeak by remember { mutableStateOf(loadedPersona.autoSpeakReplies) }
    var modelTier by remember { mutableStateOf(loadedPersona.preferredModelTier) }
    var memoryNotes by remember { mutableStateOf(loadedPersona.memoryNotes) }
    var newMemoryNote by remember { mutableStateOf("") }

    LaunchedEffect(loadedPersona.updatedAt, loadedPersona.aiName) {
        aiName = loadedPersona.aiName
        personaStyle = loadedPersona.personaStyle
        responseLanguage = loadedPersona.responseLanguage
        selectedLanguages = loadedPersona.preferredLanguages
        autoSpeak = loadedPersona.autoSpeakReplies
        modelTier = loadedPersona.preferredModelTier
        memoryNotes = loadedPersona.memoryNotes
    }

    val allLanguages = listOf(
        "Kotlin", "Python", "TypeScript", "JavaScript", "Java",
        "C++", "Rust", "Go", "Swift", "Dart", "PHP", "SQL", "C#", "HTML/CSS"
    )

    val currentUser = Firebase.auth.currentUser

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mənim Şəxsi AI-m", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Şəxsiyyət, dillər, səs və daimi yaddaş",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.savePersona(
                                loadedPersona.copy(
                                    aiName = aiName,
                                    personaStyle = personaStyle,
                                    responseLanguage = responseLanguage,
                                    preferredLanguages = selectedLanguages,
                                    autoSpeakReplies = autoSpeak,
                                    preferredModelTier = modelTier,
                                    memoryNotes = memoryNotes
                                )
                            )
                        },
                        modifier = Modifier.testTag("save_persona_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Yadda saxla")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Şəxsi AI Kimliyi", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    OutlinedTextField(
                        value = aiName,
                        onValueChange = { aiName = it },
                        label = { Text("AI-nın Adı") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("persona_name_input")
                    )
                    OutlinedTextField(
                        value = personaStyle,
                        onValueChange = { personaStyle = it },
                        label = { Text("Xarakter və Kodlaşdırma Təlimatı") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = responseLanguage,
                        onValueChange = { responseLanguage = it },
                        label = { Text("Cavab Dili") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Üstünlük Verilən Dillər", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Text(
                        text = "AI bütün proqramlaşdırma dillərini dəstəkləyir; seçdikləriniz əsas prioritet kimi istifadə olunur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        allLanguages.forEach { lang ->
                            val selected = lang in selectedLanguages
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedLanguages = if (selected) selectedLanguages - lang
                                    else (selectedLanguages + lang).take(20)
                                },
                                label = { Text(lang) }
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Səs və Zəka Rejimi", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cavabları avtomatik səsli oxu", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "AI cavab yazdıqdan sonra avtomatik TTS ilə səsləndirsin",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoSpeak,
                            onCheckedChange = { autoSpeak = it },
                            modifier = Modifier.testTag("auto_speak_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Text("Model Səviyyəsi", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModelTier.entries.forEach { tier ->
                            FilterChip(
                                selected = modelTier == tier.name,
                                onClick = { modelTier = tier.name },
                                label = { Text(tier.displayLabel) }
                            )
                        }
                    }
                    if (modelTier == ModelTier.DEEP.name) {
                        Text(
                            text = "Dərin Analiz (gemini-4-argon) mürəkkəb arxitektura üçündür və Firebase Blaze planı tələb edə bilər.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, tint = ElectricCyan)
                        Text("Daimi Şəxsi Yaddaş (${memoryNotes.size}/30)", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newMemoryNote,
                            onValueChange = { newMemoryNote = it },
                            placeholder = { Text("Məs: Həmişə Kotlin-də Jetpack Compose işlət") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val trimmed = newMemoryNote.trim()
                                if (trimmed.isNotEmpty() && trimmed !in memoryNotes) {
                                    memoryNotes = (memoryNotes + trimmed).takeLast(30)
                                    newMemoryNote = ""
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Qeyd əlavə et", tint = ElectricCyan)
                        }
                    }
                    memoryNotes.forEach { note ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { memoryNotes = memoryNotes - note },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Sil",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                if (viewModel.isGuestMode) {
                    var linkingGoogle by remember { mutableStateOf(false) }
                    var linkError by remember { mutableStateOf<String?>(null) }

                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.PersonOutline, contentDescription = null, tint = ElectricCyan)
                            Column {
                                Text(
                                    text = "Misafir Rejimi (Yerli Cihaz)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Söhbətlər və layihələr yalnız bu cihazda saxlanılır",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (linkError != null) {
                            Text(
                                text = linkError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = {
                                linkError = null
                                linkingGoogle = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        linkingGoogle = false
                                        onGoogleLinkedFromGuest()
                                    },
                                    onAuthError = { msg ->
                                        linkingGoogle = false
                                        linkError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = { linkingGoogle = false }
                                )
                            },
                            enabled = !linkingGoogle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guest_upgrade_google_button")
                        ) {
                            if (linkingGoogle) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Google hesabı ilə qoşul")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.voiceManager.release()
                                onExitGuestMode()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exit_guest_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Misafir rejimindən çıx")
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = ElectricCyan)
                            Column {
                                Text(
                                    text = currentUser?.displayName ?: "Google İstifadəçisi",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = currentUser?.email ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.voiceManager.release()
                                signOutUser(credentialManager, scope)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Hesabdan çıx")
                        }
                    }
                }
            }

            AppCheckDebugCard()

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
