package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AiActionRecord
import com.example.data.model.ChatMessageRecord
import com.example.data.model.ChatSession
import com.example.data.model.ModelTier
import com.example.data.model.ProjectProfile
import com.example.data.model.UserPersona
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class KodaFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : KodaSessionRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google hesabı ilə daxil olmaq tələb olunur.")
    }

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    override fun observePersona(userId: String): Flow<UserPersona?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "İstifadəçi uyğunsuzluğu." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPersona::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, uid) }
        )
    }

    override suspend fun ensureDefaultPersona(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val defaults = UserPersona(userId = uid)
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "aiName" to defaults.aiName,
                        "personaStyle" to defaults.personaStyle,
                        "preferredLanguages" to defaults.preferredLanguages,
                        "responseLanguage" to defaults.responseLanguage,
                        "autoSpeakReplies" to defaults.autoSpeakReplies,
                        "preferredModelTier" to ModelTier.BALANCED.name,
                        "memoryNotes" to defaults.memoryNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun savePersona(userId: String, persona: UserPersona): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeAiName = persona.aiName.trim().ifEmpty { "Koda" }.take(40)
            val safeStyle = persona.personaStyle.trim().take(500)
            val safeLangs = persona.preferredLanguages.map { it.trim() }.filter { it.isNotEmpty() }.take(20)
            val safeRespLang = persona.responseLanguage.trim().ifEmpty { "Azərbaycan dili" }.take(80)
            val safeTier = if (persona.preferredModelTier in listOf(ModelTier.BALANCED.name, ModelTier.DEEP.name)) {
                persona.preferredModelTier
            } else ModelTier.BALANCED.name
            val safeNotes = persona.memoryNotes.map { it.trim() }.filter { it.isNotEmpty() }.take(30)

            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "aiName" to safeAiName,
                        "personaStyle" to safeStyle,
                        "preferredLanguages" to safeLangs,
                        "responseLanguage" to safeRespLang,
                        "autoSpeakReplies" to persona.autoSpeakReplies,
                        "preferredModelTier" to safeTier,
                        "memoryNotes" to safeNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "aiName" to safeAiName,
                        "personaStyle" to safeStyle,
                        "preferredLanguages" to safeLangs,
                        "responseLanguage" to safeRespLang,
                        "autoSpeakReplies" to persona.autoSpeakReplies,
                        "preferredModelTier" to safeTier,
                        "memoryNotes" to safeNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeProjects(userId: String): Flow<List<ProjectProfile>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProjectProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override suspend fun upsertProject(
        userId: String,
        projectId: String?,
        name: String,
        detectedStack: String,
        customRules: String,
        pinnedPaths: List<String>,
        fileCount: Long
    ): Result<String> {
        var path = "users/$userId/projects"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeName = name.trim().ifEmpty { "Layihə" }.take(80)
            val safeStack = detectedStack.trim().take(200)
            val safeRules = customRules.trim().take(2000)
            val safePinned = pinnedPaths.map { it.trim() }.filter { it.isNotEmpty() }.take(30)
            val safeCount = fileCount.coerceIn(0L, 100000L)

            val col = db.collection("users").document(uid).collection("projects")
            val docRef = if (projectId.isNullOrBlank()) col.document() else col.document(projectId)
            path = docRef.path

            val snap = if (!projectId.isNullOrBlank()) docRef.get().await() else null
            if (snap == null || !snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to safeName,
                        "detectedStack" to safeStack,
                        "customRules" to safeRules,
                        "pinnedPaths" to safePinned,
                        "fileCount" to safeCount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "detectedStack" to safeStack,
                        "customRules" to safeRules,
                        "pinnedPaths" to safePinned,
                        "fileCount" to safeCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(projectId.isNotBlank())
            db.collection("users").document(uid).collection("projects")
                .document(projectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeSessions(userId: String): Flow<List<ChatSession>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/sessions"
        emitAll(
            db.collection("users").document(uid).collection("sessions")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override suspend fun createSession(userId: String, title: String, projectId: String): Result<String> {
        var path = "users/$userId/sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("sessions").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifEmpty { "Yeni Söhbət" }.take(120),
                    "projectId" to projectId.trim().take(128),
                    "lastPreview" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateSessionSummary(
        userId: String,
        sessionId: String,
        title: String?,
        lastPreview: String?,
        projectId: String?
    ): Result<Unit> {
        val path = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(sessionId.isNotBlank())
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            title?.let { updates["title"] = it.trim().ifEmpty { "Yeni Söhbət" }.take(120) }
            lastPreview?.let { updates["lastPreview"] = it.trim().take(200) }
            projectId?.let { updates["projectId"] = it.trim().take(128) }
            db.collection("users").document(uid).collection("sessions")
                .document(sessionId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteSession(userId: String, sessionId: String): Result<Unit> {
        val path = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(sessionId.isNotBlank())
            db.collection("users").document(uid).collection("sessions")
                .document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeMessages(userId: String, sessionId: String): Flow<List<ChatMessageRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/sessions/$sessionId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("sessions").document(sessionId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessageRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    override suspend fun addMessage(
        userId: String,
        sessionId: String,
        role: String,
        text: String,
        attachedFileNames: List<String>,
        actions: List<AiActionRecord>
    ): Result<String> {
        var path = "users/$userId/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(sessionId.isNotBlank())
            val safeRole = if (role == "model") "model" else "user"
            val docRef = db.collection("users").document(uid)
                .collection("sessions").document(sessionId)
                .collection("messages").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "role" to safeRole,
                    "text" to text.take(30000),
                    "attachedFileNames" to attachedFileNames.take(20),
                    "actions" to actions.take(15).map { it.toFirestoreMap() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateMessageActions(
        userId: String,
        sessionId: String,
        messageId: String,
        actions: List<AiActionRecord>
    ): Result<Unit> {
        val path = "users/$userId/sessions/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(sessionId.isNotBlank() && messageId.isNotBlank())
            db.collection("users").document(uid)
                .collection("sessions").document(sessionId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "actions" to actions.take(15).map { it.toFirestoreMap() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
