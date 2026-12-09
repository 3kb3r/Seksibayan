package com.example.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ModelTier
import com.example.data.model.UserPersona

private enum class ToolsSection(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    MATH("Riyaziyyat", Icons.Rounded.Calculate, "tools_segment_math"),
    IMAGE("Şəkil", Icons.Rounded.Palette, "tools_segment_image"),
    DEV_DEVICE("Dev & Cihaz", Icons.Rounded.Code, "tools_segment_dev")
}

@Composable
fun ToolsScreen(
    toolsViewModel: ToolsViewModel,
    persona: UserPersona,
    onShowSnackbar: (String) -> Unit,
    onSendToWorkspace: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by rememberSaveable { mutableStateOf(ToolsSection.MATH) }
    val mathState by toolsViewModel.mathState.collectAsStateWithLifecycle()
    val localMathPreview by toolsViewModel.localMathPreview.collectAsStateWithLifecycle()
    val imageState by toolsViewModel.imageState.collectAsStateWithLifecycle()
    val isSavingImage by toolsViewModel.isSavingImage.collectAsStateWithLifecycle()
    val toolBanner by toolsViewModel.toolBanner.collectAsStateWithLifecycle()

    LaunchedEffect(toolBanner) {
        val msg = toolBanner
        if (msg != null) {
            onShowSnackbar(msg)
            toolsViewModel.dismissBanner()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Ağıllı Alətlər Studiyası",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                ) {
                    ToolsSection.entries.forEachIndexed { index, section ->
                        SegmentedButton(
                            selected = selectedSection == section,
                            onClick = { selectedSection = section },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ToolsSection.entries.size
                            ),
                            icon = {
                                SegmentedButtonDefaults.Icon(active = selectedSection == section) {
                                    Icon(
                                        imageVector = section.icon,
                                        contentDescription = null
                                    )
                                }
                            },
                            label = { Text(section.label, maxLines = 1) },
                            modifier = Modifier.testTag(section.testTag)
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                when (selectedSection) {
                    ToolsSection.MATH -> MathSolverPanel(
                        mathState = mathState,
                        localPreview = localMathPreview,
                        responseLanguage = persona.responseLanguage,
                        defaultDeepReasoning = persona.preferredModelTier == ModelTier.DEEP.name,
                        onExpressionChanged = toolsViewModel::evaluateLocalExpression,
                        onSolve = toolsViewModel::solveMathProblem,
                        onClearSolution = toolsViewModel::clearMathSolution,
                        onSendToWorkspace = onSendToWorkspace,
                        onNotify = onShowSnackbar
                    )

                    ToolsSection.IMAGE -> ImageStudioPanel(
                        imageState = imageState,
                        isSavingImage = isSavingImage,
                        onGenerateOrEdit = toolsViewModel::generateOrEditImage,
                        onSaveToGallery = toolsViewModel::saveGeneratedImageToGallery,
                        onShareImage = toolsViewModel::shareGeneratedImage,
                        onReset = toolsViewModel::resetImageState,
                        onNotify = onShowSnackbar
                    )

                    ToolsSection.DEV_DEVICE -> DevAndDevicePanel(
                        onExecuteDeviceAction = toolsViewModel::executeQuickDeviceAction,
                        onSendToWorkspace = onSendToWorkspace,
                        onNotify = onShowSnackbar
                    )
                }
            }
        }
    }
}
