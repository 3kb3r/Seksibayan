package com.example.ui.projects

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProjectFileNode
import com.example.data.model.ProjectProfile
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.KodaViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(
    viewModel: KodaViewModel,
    onOpenWorkspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val activeProjectId by viewModel.activeProjectId.collectAsStateWithLifecycle()
    val projectTreeUris by viewModel.projectTreeUris.collectAsStateWithLifecycle()
    val indexedFilesMap by viewModel.indexedFilesByProject.collectAsStateWithLifecycle()

    var editingProject by remember { mutableStateOf<ProjectProfile?>(null) }
    var relinkingProject by remember { mutableStateOf<ProjectProfile?>(null) }
    var viewingFile by remember { mutableStateOf<Pair<ProjectFileNode, String>?>(null) }
    var fileQuery by remember { mutableStateOf("") }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val targetRelink = relinkingProject
            relinkingProject = null
            if (targetRelink != null) {
                viewModel.relinkFolderForProject(targetRelink, uri)
            } else {
                viewModel.linkProjectFolder(uri)
            }
        }
    }

    val projects = (projectsState as? DataUiState.Success)?.data ?: emptyList()
    val activeProj = projects.firstOrNull { it.id == activeProjectId }
    val activeFiles = activeProj?.let { indexedFilesMap[it.id] } ?: emptyList()
    val filteredFiles = remember(activeFiles, fileQuery) {
        if (fileQuery.isBlank()) activeFiles
        else activeFiles.filter { it.relativePath.contains(fileQuery, ignoreCase = true) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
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
                        Text(
                            text = "Layihələr və Şəxsi Fayllar",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "SAF ilə seçilmiş telefon qovluqları təhlükəsiz idarə olunur",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            relinkingProject = null
                            folderPickerLauncher.launch(null)
                        },
                        modifier = Modifier.testTag("add_project_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Qovluq Seç")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        when (projectsState) {
            is DataUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            }
            is DataUiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = (projectsState as DataUiState.Error).message,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is DataUiState.Success -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (projects.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(42.dp)
                                    )
                                    Text(
                                        text = "Hələ qoşulmuş layihə yoxdur",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Telefonunuzdakı istənilən kod qovluğunu seçin. AI fayl strukturunu tanıyacaq, kod üslubunuza uyğunlaşacaq və təsdiqinizlə faylları yeniləyəcək.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(projects, key = { it.id }) { proj ->
                            val isActive = proj.id == activeProjectId
                            val hasLocalUri = projectTreeUris.containsKey(proj.id)
                            ProjectCard(
                                project = proj,
                                isActive = isActive,
                                hasLocalUri = hasLocalUri,
                                onSelect = { viewModel.selectActiveProject(proj.id) },
                                onRelink = {
                                    relinkingProject = proj
                                    folderPickerLauncher.launch(null)
                                },
                                onRefresh = {
                                    projectTreeUris[proj.id]?.let { uriStr ->
                                        viewModel.refreshProjectFiles(proj.id, Uri.parse(uriStr), true)
                                    }
                                },
                                onEditRules = { editingProject = proj },
                                onDelete = { viewModel.deleteProject(proj.id) }
                            )
                        }
                    }

                    if (activeProj != null) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${activeProj.name} Faylları (${activeFiles.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = "Pin = AI kontekstinə bağla",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = fileQuery,
                                onValueChange = { fileQuery = it },
                                placeholder = { Text("Fayl axtar (məs: MainActivity, .py)...") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("project_file_search_input")
                            )
                        }
                        items(filteredFiles.take(120), key = { it.relativePath }) { node ->
                            val isPinned = node.relativePath in activeProj.pinnedPaths
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(
                                    1.dp,
                                    if (isPinned) EmeraldMint.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            val content = viewModel.readProjectFileContent(node)
                                                .getOrElse { "Fayl oxuna bilmədi: ${it.localizedMessage}" }
                                            viewingFile = node to content
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Code,
                                        contentDescription = null,
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = node.relativePath,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${node.sizeBytes} B",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.togglePinnedPath(activeProj, node.relativePath) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = "AI kontekstinə bağla",
                                            tint = if (isPinned) EmeraldMint else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.attachProjectFileToPrompt(activeProj.id, node)
                                            onOpenWorkspace()
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AttachFile,
                                            contentDescription = "Söhbətə əlavə et",
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingProject?.let { proj ->
        EditProjectRulesDialog(
            project = proj,
            onSave = { name, rules ->
                viewModel.updateProjectRules(proj, name, rules)
                editingProject = null
            },
            onDismiss = { editingProject = null }
        )
    }

    viewingFile?.let { (node, content) ->
        ModalBottomSheet(
            onDismissRequest = { viewingFile = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(node.relativePath, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Surface(
                    color = Color(0xFF080B10),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = content,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color(0xFFE2E8F0)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewingFile = null },
                        modifier = Modifier.weight(1f)
                    ) { Text("Bağla") }
                    if (activeProj != null) {
                        Button(
                            onClick = {
                                viewModel.attachProjectFileToPrompt(activeProj.id, node)
                                viewingFile = null
                                onOpenWorkspace()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("AI ilə İşlə") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: ProjectProfile,
    isActive: Boolean,
    hasLocalUri: Boolean,
    onSelect: () -> Unit,
    onRelink: () -> Unit,
    onRefresh: () -> Unit,
    onEditRules: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(
            1.dp,
            if (isActive) ElectricCyan else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = if (isActive) EmeraldMint else ElectricCyan
                    )
                    Column {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${project.detectedStack} · ${project.fileCount} fayl",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    if (hasLocalUri) {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Yenilə")
                        }
                    } else {
                        IconButton(onClick = onRelink) {
                            Icon(Icons.Rounded.Link, contentDescription = "Qovluğu yenidən bağla", tint = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                    IconButton(onClick = onEditRules) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Qaydaları düzəlt")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (project.customRules.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Qaydalar: ${project.customRules}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            if (!hasLocalUri) {
                Text(
                    text = "Bu cihazda qovluq icazəsi yenilənməlidir — bağla ikonasını sıxın.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun EditProjectRulesDialog(
    project: ProjectProfile,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(project.name) }
    var rules by remember { mutableStateOf(project.customRules) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Layihəyə Uyğunlaşma Qaydaları") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Layihə adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rules,
                    onValueChange = { rules = it },
                    label = { Text("AI üçün xüsusi qaydalar (arxitektura, stil, paketlər)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, rules) }) {
                Text("Yadda saxla")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Ləğv et")
            }
        }
    )
}
