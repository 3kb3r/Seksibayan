package com.example.ui.tools

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.KodaAiEngine
import com.example.data.model.AiActionRecord
import com.example.data.model.ImageAspectChoice
import com.example.data.model.ImageGenUiState
import com.example.data.model.MathUiState
import com.example.device.DeviceActionExecutor
import com.example.device.MediaStoreImageSaver
import com.example.ui.math.LocalMathEvaluator
import com.google.firebase.ai.type.QuotaExceededException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ToolsViewModel(
    private val aiEngine: KodaAiEngine,
    private val imageSaver: MediaStoreImageSaver,
    private val deviceExecutor: DeviceActionExecutor
) : ViewModel() {

    private companion object {
        const val TAG = "ToolsViewModel"
    }

    private val _mathState = MutableStateFlow<MathUiState>(MathUiState.Idle)
    val mathState: StateFlow<MathUiState> = _mathState.asStateFlow()

    private val _localMathPreview = MutableStateFlow<String?>(null)
    val localMathPreview: StateFlow<String?> = _localMathPreview.asStateFlow()

    private val _imageState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val imageState: StateFlow<ImageGenUiState> = _imageState.asStateFlow()

    private val _isSavingImage = MutableStateFlow(false)
    val isSavingImage: StateFlow<Boolean> = _isSavingImage.asStateFlow()

    private val _toolBanner = MutableStateFlow<String?>(null)
    val toolBanner: StateFlow<String?> = _toolBanner.asStateFlow()

    fun dismissBanner() {
        _toolBanner.value = null
    }

    fun evaluateLocalExpression(raw: String) {
        val evaluated = LocalMathEvaluator.evaluateIfPureExpression(raw)
        _localMathPreview.value = evaluated?.let { LocalMathEvaluator.formatResult(it) }
    }

    fun solveMathProblem(
        problemText: String,
        problemImage: Bitmap?,
        responseLanguage: String,
        useDeepReasoning: Boolean
    ) {
        if (problemText.isBlank() && problemImage == null) {
            _toolBanner.value = "Məsələni yazın və ya şəkil əlavə edin."
            return
        }
        if (_mathState.value is MathUiState.Loading) return

        viewModelScope.launch {
            _mathState.value = MathUiState.Loading
            try {
                val solution = aiEngine.solveMathProblem(
                    problemText = problemText.trim(),
                    problemImage = problemImage,
                    responseLanguage = responseLanguage,
                    useDeepReasoning = useDeepReasoning
                )
                _mathState.value = MathUiState.Success(solution)
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Math solver timed out", e)
                _mathState.value = MathUiState.Error("Hesablama vaxtı bitdi. Yenidən cəhd edin.")
            } catch (e: QuotaExceededException) {
                Log.w(TAG, "Math quota exceeded", e)
                _mathState.value = MathUiState.Error("Sorğu limiti doldu. Bir az sonra yenidən cəhd edin.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Math solving failed (cause=${e.cause?.javaClass?.simpleName}: ${e.cause?.message})", e)
                _mathState.value = MathUiState.Error(
                    aiEngine.formatAiError(e, "Riyaziyyat məsələsi həll edilərkən xəta baş verdi.")
                )
            }
        }
    }

    fun clearMathSolution() {
        _mathState.value = MathUiState.Idle
    }

    fun generateOrEditImage(
        prompt: String,
        sourceBitmap: Bitmap?,
        aspectChoice: ImageAspectChoice
    ) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            _toolBanner.value = "Şəkil yaratmaq və ya redaktə etmək üçün təsvir yazın."
            return
        }
        if (_imageState.value is ImageGenUiState.Loading) return

        viewModelScope.launch {
            _imageState.value = ImageGenUiState.Loading
            try {
                val generated = aiEngine.generateOrEditImage(
                    prompt = trimmed,
                    sourceBitmap = sourceBitmap,
                    aspectChoice = aspectChoice
                )
                _imageState.value = ImageGenUiState.Success(
                    bitmap = generated,
                    prompt = trimmed,
                    savedUriString = null
                )
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Image generation timed out", e)
                _imageState.value = ImageGenUiState.Error("Şəkil yaratma 60 saniyədən çox çəkdi və dayandırıldı. Yenidən cəhd edin.")
            } catch (e: QuotaExceededException) {
                Log.w(TAG, "Image generation quota exceeded", e)
                _imageState.value = ImageGenUiState.Error(
                    "Şəkil yaratma kvotası doldu və ya Firebase layihəsi Blaze planında deyil."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed (cause=${e.cause?.javaClass?.simpleName}: ${e.cause?.message})", e)
                _imageState.value = ImageGenUiState.Error(
                    aiEngine.formatAiError(e, "Şəkil yaradılarkən xəta baş verdi.")
                )
            }
        }
    }

    fun saveGeneratedImageToGallery() {
        val current = _imageState.value as? ImageGenUiState.Success ?: return
        if (_isSavingImage.value) return
        if (current.savedUriString != null) {
            _toolBanner.value = "Şəkil artıq qalereyada yadda saxlanılıb."
            return
        }

        viewModelScope.launch {
            _isSavingImage.value = true
            val result = imageSaver.saveBitmapToGallery(current.bitmap)
            result.onSuccess { uri ->
                _imageState.value = current.copy(savedUriString = uri.toString())
                _toolBanner.value = "Şəkil qalereyaya (Pictures/KodaAI) yadda saxlanıldı."
            }.onFailure { err ->
                _toolBanner.value = err.localizedMessage ?: "Şəkil qalereyaya yazıla bilmədi."
            }
            _isSavingImage.value = false
        }
    }

    fun shareGeneratedImage() {
        val current = _imageState.value as? ImageGenUiState.Success ?: return
        if (_isSavingImage.value) return

        val existingUri = current.savedUriString
        if (existingUri != null) {
            runCatching { imageSaver.shareImageUri(Uri.parse(existingUri)) }
                .onFailure { _toolBanner.value = it.localizedMessage ?: "Paylaşım açıla bilmədi." }
            return
        }

        viewModelScope.launch {
            _isSavingImage.value = true
            val saveRes = imageSaver.saveBitmapToGallery(current.bitmap)
            saveRes.onSuccess { uri ->
                _imageState.value = current.copy(savedUriString = uri.toString())
                runCatching { imageSaver.shareImageUri(uri) }
                    .onFailure { _toolBanner.value = it.localizedMessage ?: "Paylaşım açıla bilmədi." }
            }.onFailure { err ->
                _toolBanner.value = err.localizedMessage ?: "Paylaşım üçün şəkil hazırlana bilmədi."
            }
            _isSavingImage.value = false
        }
    }

    fun resetImageState() {
        _imageState.value = ImageGenUiState.Idle
    }

    fun executeQuickDeviceAction(action: AiActionRecord) {
        deviceExecutor.execute(action)
            .onSuccess { msg -> _toolBanner.value = msg }
            .onFailure { err -> _toolBanner.value = err.localizedMessage ?: "Əməliyyat icra edilə bilmədi." }
    }
}
