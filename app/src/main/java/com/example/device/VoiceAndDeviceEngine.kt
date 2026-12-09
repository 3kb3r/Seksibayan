package com.example.device

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.model.AiActionRecord
import com.example.data.model.DeviceIntentType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.Locale

sealed interface VoiceListeningState {
    data object Idle : VoiceListeningState
    data class Listening(val partialText: String = "", val rmsDb: Float = 0f) : VoiceListeningState
    data class Error(val message: String) : VoiceListeningState
}

class VoiceConversationManager(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _listeningState = MutableStateFlow<VoiceListeningState>(VoiceListeningState.Idle)
    val listeningState: StateFlow<VoiceListeningState> = _listeningState.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val azLocale = Locale.forLanguageTag("az-AZ")
                val trLocale = Locale.forLanguageTag("tr-TR")
                val result = engine.setLanguage(azLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    val trRes = engine.setLanguage(trLocale)
                    if (trRes == TextToSpeech.LANG_MISSING_DATA || trRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale.getDefault())
                    }
                }
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        _speakingMessageId.value = null
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _speakingMessageId.value = null
                    }
                })
                ttsReady = true
            }
        }
    }

    fun startListening(onFinalResult: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _listeningState.value = VoiceListeningState.Error("Bu cihazda səs tanıma xidməti tapılmadı.")
            return
        }
        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
            speechRecognizer = it
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _listeningState.value = VoiceListeningState.Listening()
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                val curr = _listeningState.value
                if (curr is VoiceListeningState.Listening) {
                    _listeningState.value = curr.copy(rmsDb = rmsdB)
                }
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Mikrofon səs yazma xətası."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Şəbəkə xətası."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Nitq eşidilmədi, yenidən cəhd edin."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon icazəsi verilməyib."
                    else -> "Səs tanıma xətası ($error)."
                }
                _listeningState.value = VoiceListeningState.Error(msg)
            }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull().orEmpty().trim()
                _listeningState.value = VoiceListeningState.Idle
                if (text.isNotEmpty()) {
                    onFinalResult(text)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull().orEmpty()
                if (partial.isNotEmpty()) {
                    val curr = _listeningState.value
                    val rms = (curr as? VoiceListeningState.Listening)?.rmsDb ?: 0f
                    _listeningState.value = VoiceListeningState.Listening(partialText = partial, rmsDb = rms)
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "az-AZ")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "az-AZ")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        _listeningState.value = VoiceListeningState.Listening()
        recognizer.startListening(intent)
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        if (_listeningState.value is VoiceListeningState.Listening) {
            _listeningState.value = VoiceListeningState.Idle
        }
    }

    fun clearError() {
        if (_listeningState.value is VoiceListeningState.Error) {
            _listeningState.value = VoiceListeningState.Idle
        }
    }

    fun speak(messageId: String, rawText: String) {
        if (!ttsReady) return
        val cleaned = rawText
            .replace(Regex("```[\\s\\S]*?```"), " Kod blokunu ekranda görə bilərsiniz. ")
            .replace(Regex("[`*#_~]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(3500)
        if (cleaned.isEmpty()) return
        _speakingMessageId.value = messageId
        tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, messageId)
    }

    fun stopSpeaking() {
        tts?.stop()
        _speakingMessageId.value = null
    }

    fun release() {
        stopListening()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

class DeviceActionExecutor(private val context: Context) {

    fun execute(action: AiActionRecord): Result<String> {
        return try {
            val payload = runCatching {
                if (action.intentPayload.isNotBlank()) JSONObject(action.intentPayload) else JSONObject()
            }.getOrDefault(JSONObject())

            when (action.deviceIntentEnum()) {
                DeviceIntentType.SET_ALARM -> {
                    val hour = payload.optInt("hour", 8).coerceIn(0, 23)
                    val minute = payload.optInt("minute", 0).coerceIn(0, 59)
                    val message = payload.optString("message", action.title.ifBlank { "KodaAI Xatırlatma" })
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, minute)
                        putExtra(AlarmClock.EXTRA_MESSAGE, message)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchIntent(intent, "Zəngli saat açıldı (${"%02d:%02d".format(hour, minute)})")
                }

                DeviceIntentType.SET_TIMER -> {
                    val seconds = payload.optInt("seconds", 60).coerceAtLeast(1)
                    val message = payload.optString("message", action.title.ifBlank { "KodaAI Taymer" })
                    val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                        putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                        putExtra(AlarmClock.EXTRA_MESSAGE, message)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchIntent(intent, "Taymer quruldu ($seconds saniyə)")
                }

                DeviceIntentType.OPEN_SETTINGS -> {
                    val target = payload.optString("target", "general").lowercase()
                    val settingsAction = when (target) {
                        "wifi" -> Settings.ACTION_WIFI_SETTINGS
                        "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                        "display" -> Settings.ACTION_DISPLAY_SETTINGS
                        "sound" -> Settings.ACTION_SOUND_SETTINGS
                        "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
                        "app" -> Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                        else -> Settings.ACTION_SETTINGS
                    }
                    val intent = Intent(settingsAction).apply {
                        if (settingsAction == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchIntent(intent, "Telefon parametrləri açıldı")
                }

                DeviceIntentType.OPEN_URL -> {
                    var url = payload.optString("url", "").trim()
                    if (url.isBlank()) return Result.failure(IllegalArgumentException("URL göstərilməyib."))
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        url = "https://$url"
                    }
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchIntent(intent, "Link brauzerdə açıldı")
                }

                DeviceIntentType.WEB_SEARCH -> {
                    val query = payload.optString("query", action.description).trim()
                    val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                        putExtra(SearchManager.QUERY, query)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchIntent(intent, "Veb axtarışı başladıldı")
                }

                DeviceIntentType.DIAL_PHONE -> {
                    val phone = payload.optString("phone", "").trim()
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchIntent(intent, "Zəng ekranı açıldı")
                }

                DeviceIntentType.COMPOSE_EMAIL -> {
                    val to = payload.optString("to", "")
                    val subject = payload.optString("subject", "")
                    val body = payload.optString("body", "")
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$to")).apply {
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        putExtra(Intent.EXTRA_TEXT, body)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchIntent(intent, "E-poçt qaralaması açıldı")
                }

                DeviceIntentType.SHARE_TEXT -> {
                    val text = payload.optString("text", action.content.ifBlank { action.description })
                    val title = payload.optString("title", action.title)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    val chooser = Intent.createChooser(sendIntent, title).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchIntent(chooser, "Paylaşım menyusu açıldı")
                }

                DeviceIntentType.COPY_CLIPBOARD -> {
                    val text = payload.optString("text", action.content.ifBlank { action.description })
                    val label = payload.optString("label", action.title.ifBlank { "KodaAI" })
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
                    Result.success("Mətn mübadilə buferinə kopyalandı")
                }

                DeviceIntentType.CREATE_CALENDAR_EVENT -> {
                    val title = payload.optString("title", action.title)
                    val desc = payload.optString("description", action.description)
                    val location = payload.optString("location", "")
                    val intent = Intent(Intent.ACTION_INSERT).apply {
                        data = CalendarContract.Events.CONTENT_URI
                        putExtra(CalendarContract.Events.TITLE, title)
                        putExtra(CalendarContract.Events.DESCRIPTION, desc)
                        if (location.isNotBlank()) {
                            putExtra(CalendarContract.Events.EVENT_LOCATION, location)
                        }
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchIntent(intent, "Təqvim tədbiri açıldı")
                }

                DeviceIntentType.UNKNOWN -> {
                    Log.w("DeviceActionExecutor", "Unknown device intent: ${action.deviceIntentType}")
                    Result.failure(IllegalStateException("Naməlum cihaz əmri: ${action.deviceIntentType}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun launchIntent(intent: Intent, successMessage: String): Result<String> {
        return try {
            context.startActivity(intent)
            Result.success(successMessage)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Bu əməliyyat üçün uyğun tətbiq tapılmadı: ${e.localizedMessage}"))
        }
    }
}
