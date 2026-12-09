package com.example.data.local

import android.content.Context
import com.example.data.model.ActionStatus
import com.example.data.model.ActionType
import com.example.data.model.AiActionRecord
import com.example.data.model.ChatMessageRecord
import com.example.data.model.ChatSession
import com.example.data.model.ModelTier
import com.example.data.model.ProjectProfile
import com.example.data.model.UserPersona
import com.example.data.repository.KodaSessionRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

class GuestLocalRepository(private val context: Context) : KodaSessionRepository {

    private data class GuestState(
        val persona: UserPersona? = null,
        val projects: List<ProjectProfile> = emptyList(),
        val sessions: List<ChatSession> = emptyList(),
        val messagesBySession: Map<String, List<ChatMessageRecord>> = emptyMap()
    )

    private val mutex = Mutex()
    private val storageFile: File
        get() = File(context.applicationContext.filesDir, "koda_guest_workspace.json")

    private val stateFlow = MutableStateFlow(loadFromDisk())

    private fun nowTimestamp(): Timestamp = Timestamp(Date())

    private fun loadFromDisk(): GuestState {
        return runCatching {
            val file = storageFile
            if (!file.exists()) return GuestState()
            val raw = file.readText()
            if (raw.isBlank()) return GuestState()
            val root = JSONObject(raw)

            val persona = root.optJSONObject("persona")?.let { p ->
                val langsArr = p.optJSONArray("preferredLanguages")
                val langs = buildList {
                    if (langsArr != null) {
                        for (i in 0 until langsArr.length()) {
                            langsArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }.ifEmpty { listOf("Kotlin", "Python", "TypeScript") }

                val notesArr = p.optJSONArray("memoryNotes")
                val notes = buildList {
                    if (notesArr != null) {
                        for (i in 0 until notesArr.length()) {
                            notesArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                UserPersona(
                    id = p.optString("id", "guest_local"),
                    userId = p.optString("userId", "guest_local"),
                    aiName = p.optString("aiName", "Koda"),
                    personaStyle = p.optString("personaStyle"),
                    preferredLanguages = langs,
                    responseLanguage = p.optString("responseLanguage", "Azərbaycan dili (kod terminləri ingiliscə)"),
                    autoSpeakReplies = p.optBoolean("autoSpeakReplies", false),
                    preferredModelTier = p.optString("preferredModelTier", ModelTier.BALANCED.name),
                    memoryNotes = notes,
                    updatedAt = Timestamp(Date(p.optLong("updatedAtMs", System.currentTimeMillis())))
                )
            }

            val projectsArr = root.optJSONArray("projects") ?: JSONArray()
            val projects = buildList {
                for (i in 0 until projectsArr.length()) {
                    val o = projectsArr.optJSONObject(i) ?: continue
                    val pinnedArr = o.optJSONArray("pinnedPaths")
                    val pinned = buildList {
                        if (pinnedArr != null) {
                            for (j in 0 until pinnedArr.length()) {
                                pinnedArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                            }
                        }
                    }
                    add(
                        ProjectProfile(
                            id = o.optString("id"),
                            userId = o.optString("userId", "guest_local"),
                            name = o.optString("name", "Layihə"),
                            detectedStack = o.optString("detectedStack", ""),
                            customRules = o.optString("customRules", ""),
                            pinnedPaths = pinned,
                            fileCount = o.optLong("fileCount", 0L),
                            updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                        )
                    )
                }
            }

            val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
            val sessions = buildList {
                for (i in 0 until sessionsArr.length()) {
                    val o = sessionsArr.optJSONObject(i) ?: continue
                    add(
                        ChatSession(
                            id = o.optString("id"),
                            userId = o.optString("userId", "guest_local"),
                            title = o.optString("title", "Yeni Söhbət"),
                            projectId = o.optString("projectId", ""),
                            lastPreview = o.optString("lastPreview", ""),
                            updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
                        )
                    )
                }
            }

            val msgsRoot = root.optJSONObject("messagesBySession") ?: JSONObject()
            val messagesMap = mutableMapOf<String, List<ChatMessageRecord>>()
            val keys = msgsRoot.keys()
            while (keys.hasNext()) {
                val sessId = keys.next()
                val arr = msgsRoot.optJSONArray(sessId) ?: continue
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val m = arr.optJSONObject(i) ?: continue
                        val attachedArr = m.optJSONArray("attachedFileNames")
                        val attached = buildList {
                            if (attachedArr != null) {
                                for (j in 0 until attachedArr.length()) {
                                    attachedArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                                }
                            }
                        }
                        val actionsArr = m.optJSONArray("actions")
                        val actions = buildList {
                            if (actionsArr != null) {
                                for (j in 0 until actionsArr.length()) {
                                    val a = actionsArr.optJSONObject(j) ?: continue
                                    add(
                                        AiActionRecord(
                                            actionId = a.optString("actionId"),
                                            type = a.optString("type", ActionType.FILE_PATCH.name),
                                            title = a.optString("title"),
                                            description = a.optString("description"),
                                            targetPath = a.optString("targetPath"),
                                            content = a.optString("content"),
                                            deviceIntentType = a.optString("deviceIntentType"),
                                            intentPayload = a.optString("intentPayload"),
                                            status = a.optString("status", ActionStatus.PENDING.name)
                                        )
                                    )
                                }
                            }
                        }
                        add(
                            ChatMessageRecord(
                                id = m.optString("id"),
                                userId = m.optString("userId", "guest_local"),
                                role = m.optString("role", "user"),
                                text = m.optString("text"),
                                attachedFileNames = attached,
                                actions = actions,
                                createdAt = Timestamp(Date(m.optLong("createdAtMs", System.currentTimeMillis())))
                            )
                        )
                    }
                }
                messagesMap[sessId] = list
            }

            GuestState(
                persona = persona,
                projects = projects,
                sessions = sessions,
                messagesBySession = messagesMap
            )
        }.getOrDefault(GuestState())
    }

    private suspend fun persistToDisk(state: GuestState) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject()
            state.persona?.let { p ->
                root.put(
                    "persona",
                    JSONObject().apply {
                        put("id", p.id)
                        put("userId", p.userId)
                        put("aiName", p.aiName)
                        put("personaStyle", p.personaStyle)
                        put("preferredLanguages", JSONArray(p.preferredLanguages))
                        put("responseLanguage", p.responseLanguage)
                        put("autoSpeakReplies", p.autoSpeakReplies)
                        put("preferredModelTier", p.preferredModelTier)
                        put("memoryNotes", JSONArray(p.memoryNotes))
                        put("updatedAtMs", p.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }

            val projectsArr = JSONArray()
            state.projects.forEach { proj ->
                projectsArr.put(
                    JSONObject().apply {
                        put("id", proj.id)
                        put("userId", proj.userId)
                        put("name", proj.name)
                        put("detectedStack", proj.detectedStack)
                        put("customRules", proj.customRules)
                        put("pinnedPaths", JSONArray(proj.pinnedPaths))
                        put("fileCount", proj.fileCount)
                        put("updatedAtMs", proj.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }
            root.put("projects", projectsArr)

            val sessionsArr = JSONArray()
            state.sessions.forEach { sess ->
                sessionsArr.put(
                    JSONObject().apply {
                        put("id", sess.id)
                        put("userId", sess.userId)
                        put("title", sess.title)
                        put("projectId", sess.projectId)
                        put("lastPreview", sess.lastPreview)
                        put("updatedAtMs", sess.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }
            root.put("sessions", sessionsArr)

            val msgsObj = JSONObject()
            state.messagesBySession.forEach { (sessId, list) ->
                val arr = JSONArray()
                list.forEach { msg ->
                    val actionsArr = JSONArray()
                    msg.actions.forEach { act ->
                        actionsArr.put(
                            JSONObject().apply {
                                put("actionId", act.actionId)
                                put("type", act.type)
                                put("title", act.title)
                                put("description", act.description)
                                put("targetPath", act.targetPath)
                                put("content", act.content)
                                put("deviceIntentType", act.deviceIntentType)
                                put("intentPayload", act.intentPayload)
                                put("status", act.status)
                            }
                        )
                    }
                    arr.put(
                        JSONObject().apply {
                            put("id", msg.id)
                            put("userId", msg.userId)
                            put("role", msg.role)
                            put("text", msg.text)
                            put("attachedFileNames", JSONArray(msg.attachedFileNames))
                            put("actions", actionsArr)
                            put("createdAtMs", msg.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        }
                    )
                }
                msgsObj.put(sessId, arr)
            }
            root.put("messagesBySession", msgsObj)
            storageFile.writeText(root.toString())
        }
    }

    override fun observePersona(userId: String): Flow<UserPersona?> =
        stateFlow.map { it.persona }

    override suspend fun ensureDefaultPersona(userId: String): Result<Unit> = mutex.withLock {
        val current = stateFlow.value
        if (current.persona == null) {
            val next = current.copy(persona = UserPersona(id = userId, userId = userId, updatedAt = nowTimestamp()))
            stateFlow.value = next
            persistToDisk(next)
        }
        Result.success(Unit)
    }

    override suspend fun savePersona(userId: String, persona: UserPersona): Result<Unit> = mutex.withLock {
        val safeTier = if (persona.preferredModelTier in listOf(ModelTier.BALANCED.name, ModelTier.DEEP.name)) {
            persona.preferredModelTier
        } else ModelTier.BALANCED.name
        val clean = persona.copy(
            id = userId,
            userId = userId,
            aiName = persona.aiName.trim().ifEmpty { "Koda" }.take(40),
            personaStyle = persona.personaStyle.trim().take(500),
            preferredLanguages = persona.preferredLanguages.map { it.trim() }.filter { it.isNotEmpty() }.take(20),
            responseLanguage = persona.responseLanguage.trim().ifEmpty { "Azərbaycan dili" }.take(80),
            preferredModelTier = safeTier,
            memoryNotes = persona.memoryNotes.map { it.trim() }.filter { it.isNotEmpty() }.take(30),
            updatedAt = nowTimestamp()
        )
        val next = stateFlow.value.copy(persona = clean)
        stateFlow.value = next
        persistToDisk(next)
        Result.success(Unit)
    }

    override fun observeProjects(userId: String): Flow<List<ProjectProfile>> =
        stateFlow.map { it.projects }

    override suspend fun upsertProject(
        userId: String,
        projectId: String?,
        name: String,
        detectedStack: String,
        customRules: String,
        pinnedPaths: List<String>,
        fileCount: Long
    ): Result<String> = mutex.withLock {
        val id = projectId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().take(12)
        val profile = ProjectProfile(
            id = id,
            userId = userId,
            name = name.trim().ifEmpty { "Layihə" }.take(80),
            detectedStack = detectedStack.trim().take(200),
            customRules = customRules.trim().take(2000),
            pinnedPaths = pinnedPaths.map { it.trim() }.filter { it.isNotEmpty() }.take(30),
            fileCount = fileCount.coerceIn(0L, 100000L),
            updatedAt = nowTimestamp()
        )
        val current = stateFlow.value
        val updatedList = listOf(profile) + current.projects.filterNot { it.id == id }
        val next = current.copy(projects = updatedList)
        stateFlow.value = next
        persistToDisk(next)
        Result.success(id)
    }

    override suspend fun deleteProject(userId: String, projectId: String): Result<Unit> = mutex.withLock {
        val current = stateFlow.value
        val next = current.copy(projects = current.projects.filterNot { it.id == projectId })
        stateFlow.value = next
        persistToDisk(next)
        Result.success(Unit)
    }

    override fun observeSessions(userId: String): Flow<List<ChatSession>> =
        stateFlow.map { it.sessions }

    override suspend fun createSession(userId: String, title: String, projectId: String): Result<String> = mutex.withLock {
        val id = UUID.randomUUID().toString().take(12)
        val session = ChatSession(
            id = id,
            userId = userId,
            title = title.trim().ifEmpty { "Yeni Söhbət" }.take(120),
            projectId = projectId.trim().take(128),
            lastPreview = "",
            createdAt = nowTimestamp(),
            updatedAt = nowTimestamp()
        )
        val current = stateFlow.value
        val next = current.copy(sessions = listOf(session) + current.sessions)
        stateFlow.value = next
        persistToDisk(next)
        Result.success(id)
    }

    override suspend fun updateSessionSummary(
        userId: String,
        sessionId: String,
        title: String?,
        lastPreview: String?,
        projectId: String?
    ): Result<Unit> = mutex.withLock {
        val current = stateFlow.value
        val target = current.sessions.firstOrNull { it.id == sessionId } ?: return Result.success(Unit)
        val updated = target.copy(
            title = title?.trim()?.ifEmpty { "Yeni Söhbət" }?.take(120) ?: target.title,
            lastPreview = lastPreview?.trim()?.take(200) ?: target.lastPreview,
            projectId = projectId?.trim()?.take(128) ?: target.projectId,
            updatedAt = nowTimestamp()
        )
        val next = current.copy(sessions = listOf(updated) + current.sessions.filterNot { it.id == sessionId })
        stateFlow.value = next
        persistToDisk(next)
        Result.success(Unit)
    }

    override suspend fun deleteSession(userId: String, sessionId: String): Result<Unit> = mutex.withLock {
        val current = stateFlow.value
        val next = current.copy(
            sessions = current.sessions.filterNot { it.id == sessionId },
            messagesBySession = current.messagesBySession - sessionId
        )
        stateFlow.value = next
        persistToDisk(next)
        Result.success(Unit)
    }

    override fun observeMessages(userId: String, sessionId: String): Flow<List<ChatMessageRecord>> =
        stateFlow.map { it.messagesBySession[sessionId].orEmpty() }

    override suspend fun addMessage(
        userId: String,
        sessionId: String,
        role: String,
        text: String,
        attachedFileNames: List<String>,
        actions: List<AiActionRecord>
    ): Result<String> = mutex.withLock {
        val msgId = UUID.randomUUID().toString().take(12)
        val msg = ChatMessageRecord(
            id = msgId,
            userId = userId,
            role = if (role == "model") "model" else "user",
            text = text.take(30000),
            attachedFileNames = attachedFileNames.take(20),
            actions = actions.take(15),
            createdAt = nowTimestamp(),
            updatedAt = nowTimestamp()
        )
        val current = stateFlow.value
        val existing = current.messagesBySession[sessionId].orEmpty()
        val next = current.copy(
            messagesBySession = current.messagesBySession + (sessionId to (existing + msg))
        )
        stateFlow.value = next
        persistToDisk(next)
        Result.success(msgId)
    }

    override suspend fun updateMessageActions(
        userId: String,
        sessionId: String,
        messageId: String,
        actions: List<AiActionRecord>
    ): Result<Unit> = mutex.withLock {
        val current = stateFlow.value
        val list = current.messagesBySession[sessionId].orEmpty().map { msg ->
            if (msg.id == messageId) msg.copy(actions = actions.take(15), updatedAt = nowTimestamp())
            else msg
        }
        val next = current.copy(messagesBySession = current.messagesBySession + (sessionId to list))
        stateFlow.value = next
        persistToDisk(next)
        Result.success(Unit)
    }
}
