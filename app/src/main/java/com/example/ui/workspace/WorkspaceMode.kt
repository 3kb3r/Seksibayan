package com.example.ui.workspace

enum class WorkspaceMode {
    CHAT,
    CODE
}

const val CHAT_SESSION_MARKER = "__chat__"
const val CODE_SESSION_MARKER = "__code__"

fun isChatSessionProjectId(projectId: String): Boolean {
    return projectId == CHAT_SESSION_MARKER || projectId.isBlank()
}
