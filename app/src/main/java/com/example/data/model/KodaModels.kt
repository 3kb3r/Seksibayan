package com.example.data.model

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ModelTier(val displayLabel: String) {
    BALANCED("Sürətli və Ağıllı"),
    DEEP("Dərin Analiz")
}

enum class ActionType {
    FILE_CREATE,
    FILE_PATCH,
    FILE_DELETE,
    DEVICE_INTENT,
    MEMORY_SAVE
}

enum class ActionStatus {
    PENDING,
    APPLIED,
    DISMISSED,
    FAILED
}

enum class DeviceIntentType {
    SET_ALARM,
    SET_TIMER,
    OPEN_SETTINGS,
    OPEN_URL,
    WEB_SEARCH,
    DIAL_PHONE,
    COMPOSE_EMAIL,
    SHARE_TEXT,
    COPY_CLIPBOARD,
    CREATE_CALENDAR_EVENT,
    UNKNOWN
}

enum class ImageAspectChoice(val label: String) {
    SQUARE("1:1 Kvadrat"),
    LANDSCAPE_16_9("16:9 Geniş"),
    PORTRAIT_9_16("9:16 Şaquli"),
    LANDSCAPE_4_3("4:3 Standart"),
    PORTRAIT_3_4("3:4 Portret")
}

@Keep
@IgnoreExtraProperties
data class UserPersona(
    @DocumentId val id: String = "",
    val userId: String = "",
    val aiName: String = "Koda",
    val personaStyle: String = "Mənim şəxsi senior proqramçı, riyaziyyat və telefon köməkçim. Bütün proqramlaşdırma dillərində təmiz, təhlükəsiz və izahlı kod yazır.",
    val preferredLanguages: List<String> = listOf("Kotlin", "Python", "TypeScript"),
    val responseLanguage: String = "Azərbaycan dili (kod terminləri ingiliscə)",
    val autoSpeakReplies: Boolean = false,
    val preferredModelTier: String = ModelTier.BALANCED.name,
    val memoryNotes: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val detectedStack: String = "",
    val customRules: String = "",
    val pinnedPaths: List<String> = emptyList(),
    val fileCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Yeni Söhbət",
    val projectId: String = "",
    val lastPreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiActionRecord(
    val actionId: String = "",
    val type: String = ActionType.FILE_PATCH.name,
    val title: String = "",
    val description: String = "",
    val targetPath: String = "",
    val content: String = "",
    val deviceIntentType: String = "",
    val intentPayload: String = "",
    val status: String = ActionStatus.PENDING.name
) {
    fun actionTypeEnum(): ActionType =
        ActionType.entries.firstOrNull { it.name == type } ?: ActionType.FILE_PATCH

    fun statusEnum(): ActionStatus =
        ActionStatus.entries.firstOrNull { it.name == status } ?: ActionStatus.PENDING

    fun deviceIntentEnum(): DeviceIntentType =
        DeviceIntentType.entries.firstOrNull { it.name == deviceIntentType } ?: DeviceIntentType.UNKNOWN

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "actionId" to actionId,
        "type" to type,
        "title" to title,
        "description" to description,
        "targetPath" to targetPath,
        "content" to content,
        "deviceIntentType" to deviceIntentType,
        "intentPayload" to intentPayload,
        "status" to status
    )
}

@Keep
@IgnoreExtraProperties
data class ChatMessageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val attachedFileNames: List<String> = emptyList(),
    val actions: List<AiActionRecord> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ProjectFileNode(
    val uriString: String,
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val extension: String
)

data class IndexedProjectResult(
    val rootName: String,
    val files: List<ProjectFileNode>,
    val detectedStack: String
)

data class FileBackupSnapshot(
    val projectId: String,
    val relativePath: String,
    val existedBefore: Boolean,
    val previousContent: String?
)

data class MathStep(
    val stepTitle: String,
    val formula: String,
    val explanation: String
)

data class MathSolution(
    val topic: String,
    val problemRestatement: String,
    val finalAnswer: String,
    val steps: List<MathStep>,
    val verification: String,
    val pythonCheckCode: String
)

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(
        val bitmap: Bitmap,
        val prompt: String,
        val savedUriString: String? = null
    ) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

sealed interface MathUiState {
    data object Idle : MathUiState
    data object Loading : MathUiState
    data class Success(val solution: MathSolution) : MathUiState
    data class Error(val message: String) : MathUiState
}
