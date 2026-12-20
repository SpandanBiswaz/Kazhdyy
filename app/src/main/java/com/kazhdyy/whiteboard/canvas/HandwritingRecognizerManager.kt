package com.kazhdyy.whiteboard.canvas

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import com.kazhdyy.whiteboard.model.StrokeData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface HandwritingResult {
    data class Success(val text: String) : HandwritingResult
    data object ModelNotDownloaded : HandwritingResult
    data object NoMatch : HandwritingResult
    data class Error(val message: String) : HandwritingResult
}

/**
 * Lazy-loaded, on-device offline handwriting recognition backed by ML Kit Digital Ink 19.0.0.
 * Never loads native models until the user explicitly enables Auto Text or taps Convert to Text,
 * and releases resources cleanly when leaving the board to keep 2–4 GB RAM smartboards smooth.
 */
class HandwritingRecognizerManager(
    private val languageTag: String = "en",
) {
    private var model: DigitalInkRecognitionModel? = null
    private var recognizer: DigitalInkRecognizer? = null
    private val modelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }

    private fun ensureModel(): DigitalInkRecognitionModel {
        model?.let { return it }
        val identifier = DigitalInkRecognitionModelIdentifier.fromLanguageTag(languageTag)
            ?: DigitalInkRecognitionModelIdentifier.fromLanguageTag("en")
            ?: throw IllegalStateException("Handwriting language model unavailable")
        return DigitalInkRecognitionModel.builder(identifier).build().also { model = it }
    }

    private fun ensureRecognizer(): DigitalInkRecognizer {
        recognizer?.let { return it }
        val builtModel = ensureModel()
        val options = DigitalInkRecognizerOptions.builder(builtModel).build()
        return DigitalInkRecognition.getClient(options).also { recognizer = it }
    }

    suspend fun isModelDownloaded(): Boolean = withContext(Dispatchers.Default) {
        runCatching {
            modelManager.isModelDownloaded(ensureModel()).awaitResult()
        }.getOrDefault(false)
    }

    suspend fun downloadModel(): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            val conditions = DownloadConditions.Builder().build()
            modelManager.download(ensureModel(), conditions).awaitResult()
            // Reset recognizer so next call binds cleanly to the freshly downloaded model
            runCatching { recognizer?.close() }
            recognizer = null
            Unit
        }
    }

    suspend fun recognizeStrokes(
        strokes: List<StrokeData>,
        writingWidthPx: Float = 0f,
        writingHeightPx: Float = 0f,
    ): HandwritingResult = withContext(Dispatchers.Default) {
        val inkStrokes = strokes.filter { !it.isEraser && it.points.isNotEmpty() }
        if (inkStrokes.isEmpty()) return@withContext HandwritingResult.NoMatch

        val downloadedCheck = runCatching {
            modelManager.isModelDownloaded(ensureModel()).awaitResult()
        }
        if (downloadedCheck.isFailure) {
            return@withContext HandwritingResult.Error(
                "Model check failed: ${downloadedCheck.exceptionOrNull()?.message ?: "unknown"}"
            )
        }
        if (downloadedCheck.getOrDefault(false).not()) {
            return@withContext HandwritingResult.ModelNotDownloaded
        }

        try {
            // Sort strokes chronologically if timestamps are present
            val orderedStrokes = inkStrokes.sortedBy { s ->
                s.points.firstOrNull { it.t > 0L }?.t ?: 0L
            }

            // Rebase timestamps cleanly to 0L and guarantee strictly monotonic order
            val baseTime = orderedStrokes
                .asSequence()
                .flatMap { it.points.asSequence() }
                .map { it.t }
                .firstOrNull { it > 0L } ?: 0L

            val inkBuilder = Ink.builder()
            var lastTs = -1L

            for (stroke in orderedStrokes) {
                val strokeBuilder = Ink.Stroke.builder()
                for (pt in stroke.points) {
                    val candidateTs = if (pt.t > 0L && baseTime > 0L) {
                        (pt.t - baseTime).coerceAtLeast(0L)
                    } else {
                        lastTs + 12L
                    }
                    val ts = if (candidateTs <= lastTs) lastTs + 1L else candidateTs
                    lastTs = ts
                    strokeBuilder.addPoint(Ink.Point.create(pt.x, pt.y, ts))
                }
                // Small inter-stroke gap when moving pen between letters/strokes
                lastTs += 20L
                inkBuilder.addStroke(strokeBuilder.build())
            }

            val ink = inkBuilder.build()
            val context = if (writingWidthPx > 0f && writingHeightPx > 0f) {
                RecognitionContext.builder()
                    .setPreContext("")
                    .setWritingArea(WritingArea(writingWidthPx, writingHeightPx))
                    .build()
            } else {
                null
            }

            val client = ensureRecognizer()
            val primaryTask = if (context != null) {
                client.recognize(ink, context)
            } else {
                client.recognize(ink)
            }
            var best = primaryTask.awaitResult().candidates.firstOrNull()?.text?.trim().orEmpty()
            // Fallback without WritingArea if empty (e.g. strokes drawn while zoomed/panned)
            if (best.isBlank() && context != null) {
                best = client.recognize(ink).awaitResult().candidates.firstOrNull()?.text?.trim().orEmpty()
            }
            if (best.isBlank()) {
                HandwritingResult.NoMatch
            } else {
                HandwritingResult.Success(MathTextFormatter.format(best))
            }
        } catch (t: Throwable) {
            // Reset client in case native recognizer state went stale
            runCatching { recognizer?.close() }
            recognizer = null
            HandwritingResult.Error("Text recognition failed: ${t.message ?: t::class.java.simpleName}")
        }
    }

    fun release() {
        runCatching { recognizer?.close() }
        recognizer = null
        model = null
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
}
