package com.example.ui.workspace

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.ui.viewmodel.KodaViewModel

@Composable
fun WorkspaceScreen(
    viewModel: KodaViewModel,
    onNavigateToProjects: () -> Unit,
    mode: WorkspaceMode = WorkspaceMode.CODE,
    modifier: Modifier = Modifier
) {
    when (mode) {
        WorkspaceMode.CHAT -> ChatSpaceScreen(
            viewModel = viewModel,
            modifier = modifier
        )
        WorkspaceMode.CODE -> CodeSpaceScreen(
            viewModel = viewModel,
            onNavigateToProjects = onNavigateToProjects,
            modifier = modifier
        )
    }
}
