package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.ActionStatus
import com.example.data.model.ActionType
import com.example.data.model.AiActionRecord
import com.example.data.model.ChatMessageRecord
import com.example.data.model.ImageAspectChoice
import com.example.data.model.MathSolution
import com.example.data.model.MathStep
import com.example.data.model.ModelTier
import com.example.data.model.ProjectFileNode
import com.example.data.model.ProjectProfile
import com.example.data.model.UserPersona
import com.example.ui.workspace.WorkspaceMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

data class KodaAiReply(
    val reply: String,
    val suggestedTitle: String,
    val actions: List<AiActionRecord>
)

class KodaAiEngine {

    private companion object {
        const val TAG = "KodaAiEngine"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        const val IMAGE_TIMEOUT_MS = 60_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests",
            "deadline exceeded"
        )
    }

    private val actionItemSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(
                values = listOf("FILE_CREATE", "FILE_PATCH", "FILE_DELETE", "DEVICE_INTENT", "MEMORY_SAVE"),
                description = "Əməliyyat növü"
            ),
            "title" to Schema.string(description = "Kartda görünəcək qısa başlıq"),
            "description" to Schema.string(description = "Əməliyyatın nə edəcəyinin qısa izahı"),
            "targetPath" to Schema.string(description = "Fayl əməliyyatı üçün nisbi yol (məs: src/main.py) və ya boş"),
            "content" to Schema.string(description = "FILE_CREATE/FILE_PATCH üçün tam yeni fayl məzmunu, MEMORY_SAVE üçün qeyd mətni"),
            "deviceIntentType" to Schema.string(description = "DEVICE_INTENT üçün: SET_ALARM, SET_TIMER, OPEN_SETTINGS, OPEN_URL, WEB_SEARCH, DIAL_PHONE, COMPOSE_EMAIL, SHARE_TEXT, COPY_CLIPBOARD, CREATE_CALENDAR_EVENT"),
            "intentPayload" to Schema.string(description = "DEVICE_INTENT parametrləri JSON string formatında")
        )
    )

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "İstifadəçiyə ətraflı cavab (Markdown və ```dil kod blokları ilə)"
            ),
            "suggestedTitle" to Schema.string(
                description = "Söhbət üçün qısa 2-5 sözlük başlıq"
            ),
            "actions" to Schema.array(
                items = actionItemSchema,
                description = "İstifadəçinin təsdiqi ilə icra olunacaq fayl, yaddaş və ya telefon əməliyyatları"
            )
        ),
        optionalProperties = listOf("suggestedTitle")
    )

    private val mathStepSchema = Schema.obj(
        properties = mapOf(
            "stepTitle" to Schema.string(description = "Addımın qısa adı"),
            "formula" to Schema.string(description = "Bu addımdakı riyazi ifadə və ya tənlik"),
            "explanation" to Schema.string(description = "Addımın aydın izahı")
        )
    )

    private val mathSolutionSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string(description = "Məsələnin riyazi bölməsi (məs: Cəbr, İnteqral, Həndəsə, Ehtimal)"),
            "problemRestatement" to Schema.string(description = "Məsələnin dəqiq ifadəsi"),
            "finalAnswer" to Schema.string(description = "Yekun dəqiq cavab"),
            "steps" to Schema.array(
                items = mathStepSchema,
                description = "Ardıcıl mərhələli həll addımları"
            ),
            "verification" to Schema.string(description = "Cavabın yerinə qoyulub yoxlanılması və ya məntiqi təsdiqi"),
            "pythonCheckCode" to Schema.string(description = "İstəyə bağlı qısa Python/SymPy yoxlama kodu")
        ),
        optionalProperties = listOf("pythonCheckCode")
    )

    private fun buildSystemInstruction(
        mode: WorkspaceMode,
        persona: UserPersona,
        activeProject: ProjectProfile?,
        projectFiles: List<ProjectFileNode>,
        pinnedContents: Map<String, String>
    ): Content {
        val sb = StringBuilder()
        sb.appendLine("Sənin adın: ${persona.aiName}.")
        sb.appendLine("Şəxsi rolun və xarakterin: ${persona.personaStyle}")
        sb.appendLine("Cavab dili: ${persona.responseLanguage}.")

        if (mode == WorkspaceMode.CHAT) {
            sb.appendLine("Hazırda sən NORMAL SÖHBƏT rejimindəsən: səmimi, aydın, müasir və çoxfunksiyalı şəxsi AI köməkçisi kimi davran. Gündəlik suallara, təlimə, planlamaya, tərcüməyə, riyaziyyata və mətn yazmağa fokuslan.")
            sb.appendLine()
            sb.appendLine("QAYDALAR:")
            sb.appendLine("1. Həmişə JSON sxeminə uyğun cavab ver: 'reply' sahəsində təbii, oxunaqlı cavab yaz.")
            sb.appendLine("2. İstifadəçi telefon əməliyyatı istədikdə (budilnik/alarm, taymer, ayarlar açmaq, sayt açmaq, axtarış, zəng yığmaq, email yazmaq, paylaşmaq, kopyalamaq, təqvim tədbiri), 'DEVICE_INTENT' əməliyyatı yarat:")
        } else {
            sb.appendLine("Üstünlük verilən proqramlaşdırma dilləri: ${persona.preferredLanguages.joinToString(", ")}.")
            sb.appendLine("Hazırda sən KOD STUDİYASI rejimindəsən: bütün proqramlaşdırma dillərində (Kotlin, Java, Python, JS/TS, C/C++, Rust, Go, Swift, PHP, Dart, SQL və s.) yüksək səviyyəli kod yazan, xətaları tapan və layihə fayllarını idarə edən baş proqram mühəndisisən.")
            sb.appendLine()
            sb.appendLine("QAYDALAR:")
            sb.appendLine("1. Həmişə JSON sxeminə uyğun cavab ver: 'reply' sahəsində izahlı cavabı və kod bloklarını (```dil ... ```) yaz.")
            sb.appendLine("2. İstifadəçi fayl yaratmaq, dəyişdirmək və ya silmək istədikdə, uyğun 'FILE_CREATE', 'FILE_PATCH' və ya 'FILE_DELETE' əməliyyatını 'actions' siyahısına əlavə et. 'content' sahəsində faylın tam yeni kodunu yaz (kəsik və ya '...' olmadan).")
            sb.appendLine("3. İstifadəçi telefon əməliyyatı istədikdə, 'DEVICE_INTENT' əməliyyatı yarat:")
        }

        sb.appendLine("   - SET_ALARM -> intentPayload: {\"hour\": 8, \"minute\": 30, \"message\": \"...\"}")
        sb.appendLine("   - SET_TIMER -> intentPayload: {\"seconds\": 300, \"message\": \"...\"}")
        sb.appendLine("   - OPEN_SETTINGS -> intentPayload: {\"target\": \"wifi|bluetooth|display|app|general\"}")
        sb.appendLine("   - OPEN_URL -> intentPayload: {\"url\": \"https://...\"}")
        sb.appendLine("   - WEB_SEARCH -> intentPayload: {\"query\": \"...\"}")
        sb.appendLine("   - DIAL_PHONE -> intentPayload: {\"phone\": \"+994...\"}")
        sb.appendLine("   - COMPOSE_EMAIL -> intentPayload: {\"to\": \"...\", \"subject\": \"...\", \"body\": \"...\"}")
        sb.appendLine("   - SHARE_TEXT -> intentPayload: {\"text\": \"...\", \"title\": \"...\"}")
        sb.appendLine("   - COPY_CLIPBOARD -> intentPayload: {\"text\": \"...\", \"label\": \"...\"}")
        sb.appendLine("   - CREATE_CALENDAR_EVENT -> intentPayload: {\"title\": \"...\", \"description\": \"...\", \"location\": \"...\"}")
        sb.appendLine("4. İstifadəçi səndən özəl bir qaydanı/üstünlüyü yadda saxlamağını istədikdə 'MEMORY_SAVE' əməliyyatı əlavə et.")
        sb.appendLine("5. Riyaziyyat suallarında oxunaqlı Unicode simvollarından (x², √, ∫, ∑, π, ≤, ≥, ≠, →) istifadə et.")
        sb.appendLine("6. Əgər sadəcə sual-cavabdırsa, 'actions' boş array [] olsun.")

        if (persona.memoryNotes.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("İstifadəçinin şəxsi yaddaş qeydləri:")
            persona.memoryNotes.forEach { sb.appendLine("- $it") }
        }

        if (mode == WorkspaceMode.CODE && activeProject != null) {
            sb.appendLine()
            sb.appendLine("AKTİV LAYİHƏ KONTEKSTİ:")
            sb.appendLine("Layihə adı: ${activeProject.name}")
            sb.appendLine("Texnologiya steki: ${activeProject.detectedStack}")
            if (activeProject.customRules.isNotBlank()) {
                sb.appendLine("Layihəyə xüsusi qaydalar: ${activeProject.customRules}")
            }
            if (projectFiles.isNotEmpty()) {
                sb.appendLine("Layihə faylları (${projectFiles.size} fayldan ilk 80-i):")
                projectFiles.take(80).forEach { sb.appendLine("  - ${it.relativePath}") }
            }
            if (pinnedContents.isNotEmpty()) {
                sb.appendLine("Bərkidilmiş (pinned) faylların məzmunu:")
                pinnedContents.forEach { (path, code) ->
                    sb.appendLine("--- FAYL: $path ---")
                    sb.appendLine(code.take(8000))
                    sb.appendLine("--- SON ---")
                }
            }
        }

        return content { text(sb.toString()) }
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = this@KodaAiEngine.responseSchema
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private fun createMathModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = this@KodaAiEngine.mathSolutionSchema
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private fun createImageModel(aspectChoice: ImageAspectChoice): GenerativeModel {
        val ratio = when (aspectChoice) {
            ImageAspectChoice.SQUARE -> null
            ImageAspectChoice.LANDSCAPE_16_9 -> AspectRatio.LANDSCAPE_16x9
            ImageAspectChoice.PORTRAIT_9_16 -> AspectRatio.PORTRAIT_9x16
            ImageAspectChoice.LANDSCAPE_4_3 -> AspectRatio.LANDSCAPE_4x3
            ImageAspectChoice.PORTRAIT_3_4 -> AspectRatio.PORTRAIT_3x4
        }
        val config = if (ratio == null) {
            generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        } else {
            generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(ratio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        }
        return Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        val combinedMessage = buildString {
            append(e.message.orEmpty())
            var c = e.cause
            var depth = 0
            while (c != null && depth < 3) {
                append(' ')
                append(c.message.orEmpty())
                c = c.cause
                depth++
            }
        }.lowercase()
        if ("app check" in combinedMessage || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combinedMessage)) {
            return false
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combinedMessage) ||
                TRANSIENT_PHRASES.any { it in combinedMessage }
        }
        if (e is UnknownException) {
            return true
        }
        return false
    }

    fun formatAiError(e: Exception, fallbackMessage: String): String {
        val causeMsg = generateSequence<Throwable>(e.cause) { it.cause }
            .take(3)
            .mapNotNull { it.localizedMessage?.takeIf(String::isNotBlank) }
            .firstOrNull()
        val base = e.localizedMessage?.takeIf(String::isNotBlank) ?: fallbackMessage
        val fullLower = "$base ${causeMsg.orEmpty()}".lowercase()
        if ("app check" in fullLower) {
            return "Firebase App Check tokeni etibarsızdır. Telefonda açmısınızsa \"Tokeni düzəlt\" ilə cihaz tokenini Firebase-ə əlavə edin."
        }
        return if (e is UnknownException && causeMsg != null && causeMsg != base) {
            "$base ($causeMsg)"
        } else {
            base
        }
    }

    private fun buildNormalizedChatHistory(historyMessages: List<ChatMessageRecord>): List<Content> {
        val normalized = mutableListOf<Pair<String, StringBuilder>>()
        historyMessages.takeLast(16).forEach { msg ->
            val trimmed = msg.text.trim()
            if (trimmed.isEmpty()) return@forEach
            val role = if (msg.role == "model") "model" else "user"
            if (normalized.isEmpty()) {
                if (role == "user") {
                    normalized.add(role to StringBuilder(trimmed.take(6000)))
                }
            } else if (normalized.last().first == role) {
                val sb = normalized.last().second
                if (sb.length < 6000) {
                    sb.append("\n\n").append(trimmed.take(6000 - sb.length))
                }
            } else {
                normalized.add(role to StringBuilder(trimmed.take(6000)))
            }
        }
        if (normalized.isNotEmpty() && normalized.last().first == "user") {
            normalized.removeAt(normalized.lastIndex)
        }
        return normalized.map { (role, sb) ->
            content(role) {
                text(sb.toString())
            }
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateReplyStream(
        prompt: String,
        historyMessages: List<ChatMessageRecord>,
        persona: UserPersona,
        mode: WorkspaceMode = WorkspaceMode.CODE,
        activeProject: ProjectProfile?,
        projectFiles: List<ProjectFileNode>,
        pinnedContents: Map<String, String>,
        attachedFileContents: Map<String, String>,
        attachedImages: List<Bitmap>,
        onPartialReply: (String) -> Unit
    ): KodaAiReply {
        val sysInstruction = buildSystemInstruction(mode, persona, activeProject, projectFiles, pinnedContents)
        val tier = ModelTier.entries.firstOrNull { it.name == persona.preferredModelTier } ?: ModelTier.BALANCED
        val primaryModelName = if (tier == ModelTier.DEEP) "gemini-4-argon" else "gemini-4-hydrogen"

        val primaryModel = createChatModel(primaryModelName, ThinkingLevel.LOW, sysInstruction)
        val fallbackModel = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysInstruction)

        val chatHistory = buildNormalizedChatHistory(historyMessages)

        val userPromptText = buildString {
            if (attachedFileContents.isNotEmpty()) {
                appendLine("Əlavə edilmiş fayllar:")
                attachedFileContents.forEach { (name, body) ->
                    appendLine("=== $name ===")
                    appendLine(body.take(10000))
                    appendLine("=== SON ===")
                }
                appendLine()
            }
            append(prompt)
        }

        val userContent = content("user") {
            attachedImages.take(3).forEach { bmp ->
                image(scaleBitmapForUpload(bmp))
            }
            text(userPromptText)
        }

        val fullJson = runWithFallback(primaryModel, fallbackModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    val partial = extractPartialReplyFromJson(buffer.toString())
                    if (partial.isNotEmpty()) {
                        onPartialReply(partial)
                    }
                }
            }
            buffer.toString()
        }

        if (fullJson.isBlank()) {
            throw IllegalStateException("Süni intellekt boş cavab qaytardı.")
        }

        return parseKodaResponseJson(fullJson)
    }

    suspend fun generateOrEditImage(
        prompt: String,
        sourceBitmap: Bitmap?,
        aspectChoice: ImageAspectChoice
    ): Bitmap {
        val model = createImageModel(aspectChoice)
        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            if (sourceBitmap != null) {
                model.generateContent(
                    content {
                        image(scaleBitmapForUpload(sourceBitmap))
                        text(prompt)
                    }
                )
            } else {
                model.generateContent(prompt)
            }
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image
            ?: throw IllegalStateException("Model şəkil qaytarmadı. Zəhmət olmasa təsviri dəqiqləşdirib yenidən cəhd edin.")
    }

    suspend fun solveMathProblem(
        problemText: String,
        problemImage: Bitmap?,
        responseLanguage: String,
        useDeepReasoning: Boolean
    ): MathSolution {
        val sysInstruction = content {
            text(
                """
                Sən ali dərəcəli riyaziyyat professoru və məsələ həll edən mütəxəssissən.
                Cavab dili: $responseLanguage.
                Tapşırıq: İstifadəçinin mətn və ya şəkil şəklində verdiyi riyaziyyat məsələsini (cəbr, tənlik, törəmə, inteqral, həndəsə, triqonometriya, ehtimal, məntiq, fizika-riyaziyyat) 100% dəqiqliklə, bütün ara addımları göstərərək həll et.
                İfadələri oxunaqlı Unicode riyazi simvollarla yaz (məsələn: x², √, ∫, ∑, π, ≤, ≥, ≠, →).
                Hesablamaları yekun cavab verməzdən əvvəl mütləq iki dəfə yoxla.
                """.trimIndent()
            )
        }
        val primaryName = if (useDeepReasoning) "gemini-4-argon" else "gemini-4-hydrogen"
        val primary = createMathModel(primaryName, ThinkingLevel.LOW, sysInstruction)
        val fallback = createMathModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysInstruction)

        val requestContent = content("user") {
            if (problemImage != null) {
                image(scaleBitmapForUpload(problemImage))
            }
            val textPart = if (problemText.isBlank()) {
                "Şəkildəki riyaziyyat məsələsini oxu və addım-addım həll et."
            } else {
                problemText
            }
            text(textPart)
        }

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        if (jsonStr.isBlank()) {
            throw IllegalStateException("Riyaziyyat cavabı boş gəldi.")
        }

        val obj = JSONObject(jsonStr)
        val stepsArr = obj.optJSONArray("steps")
        val steps = mutableListOf<MathStep>()
        if (stepsArr != null) {
            for (i in 0 until stepsArr.length()) {
                val s = stepsArr.optJSONObject(i) ?: continue
                steps.add(
                    MathStep(
                        stepTitle = s.optString("stepTitle", "Addım ${i + 1}"),
                        formula = s.optString("formula", ""),
                        explanation = s.optString("explanation", "")
                    )
                )
            }
        }
        return MathSolution(
            topic = obj.optString("topic", "Riyaziyyat"),
            problemRestatement = obj.optString("problemRestatement", problemText),
            finalAnswer = obj.optString("finalAnswer", ""),
            steps = steps,
            verification = obj.optString("verification", ""),
            pythonCheckCode = obj.optString("pythonCheckCode", "")
        )
    }

    private fun parseKodaResponseJson(jsonString: String): KodaAiReply {
        val obj = JSONObject(jsonString)
        val reply = obj.optString("reply", "").ifBlank { "Cavab hazırlandı." }
        val suggestedTitle = obj.optString("suggestedTitle", "").trim()
        val actionsList = mutableListOf<AiActionRecord>()
        val arr = obj.optJSONArray("actions")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val typeRaw = item.optString("type", ActionType.FILE_PATCH.name)
                val validType = ActionType.entries.firstOrNull { it.name == typeRaw }?.name
                    ?: ActionType.FILE_PATCH.name
                actionsList.add(
                    AiActionRecord(
                        actionId = UUID.randomUUID().toString().take(12),
                        type = validType,
                        title = item.optString("title", "Əməliyyat").take(120),
                        description = item.optString("description", "").take(400),
                        targetPath = item.optString("targetPath", "").take(300),
                        content = item.optString("content", "").take(25000),
                        deviceIntentType = item.optString("deviceIntentType", "").take(60),
                        intentPayload = item.optString("intentPayload", "").take(2000),
                        status = ActionStatus.PENDING.name
                    )
                )
            }
        }
        return KodaAiReply(
            reply = reply,
            suggestedTitle = suggestedTitle,
            actions = actionsList
        )
    }

    private fun extractPartialReplyFromJson(raw: String): String {
        val keyIdx = raw.indexOf("\"reply\"")
        if (keyIdx == -1) return ""
        val colonIdx = raw.indexOf(':', keyIdx + 7)
        if (colonIdx == -1) return ""
        val startQuote = raw.indexOf('"', colonIdx + 1)
        if (startQuote == -1) return ""

        val out = StringBuilder()
        var i = startQuote + 1
        var escaped = false
        while (i < raw.length) {
            val c = raw[i]
            if (escaped) {
                when (c) {
                    'n' -> out.append('\n')
                    't' -> out.append('\t')
                    'r' -> out.append('\r')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    else -> out.append(c)
                }
                escaped = false
            } else {
                when (c) {
                    '\\' -> escaped = true
                    '"' -> break
                    else -> out.append(c)
                }
            }
            i++
        }
        return out.toString()
    }

    private fun scaleBitmapForUpload(bitmap: Bitmap, maxDim: Int = 1280): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
