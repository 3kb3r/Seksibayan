package com.example.data.repository

import com.example.data.model.AiActionRecord
import com.example.data.model.ChatMessageRecord
import com.example.data.model.ChatSession
import com.example.data.model.ProjectProfile
import com.example.data.model.UserPersona
import kotlinx.coroutines.flow.Flow

interface KodaSessionRepository {
    fun observePersona(userId: String): Flow<UserPersona?>
    suspend fun ensureDefaultPersona(userId: String): Result<Unit>
    suspend fun savePersona(userId: String, persona: UserPersona): Result<Unit>

    fun observeProjects(userId: String): Flow<List<ProjectProfile>>
    suspend fun upsertProject(
        userId: String,
        projectId: String?,
        name: String,
        detectedStack: String,
        customRules: String,
        pinnedPaths: List<String>,
        fileCount: Long
    ): Result<String>
    suspend fun deleteProject(userId: String, projectId: String): Result<Unit>

    fun observeSessions(userId: String): Flow<List<ChatSession>>
    suspend fun createSession(userId: String, title: String, projectId: String): Result<String>
    suspend fun updateSessionSummary(
        userId: String,
        sessionId: String,
        title: String? = null,
        lastPreview: String? = null,
        projectId: String? = null
    ): Result<Unit>
    suspend fun deleteSession(userId: String, sessionId: String): Result<Unit>

    fun observeMessages(userId: String, sessionId: String): Flow<List<ChatMessageRecord>>
    suspend fun addMessage(
        userId: String,
        sessionId: String,
        role: String,
        text: String,
        attachedFileNames: List<String> = emptyList(),
        actions: List<AiActionRecord> = emptyList()
    ): Result<String>
    suspend fun updateMessageActions(
        userId: String,
        sessionId: String,
        messageId: String,
        actions: List<AiActionRecord>
    ): Result<Unit>
}
