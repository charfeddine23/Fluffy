package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FluffyAiAssistant"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Success(val text: String) : AiStreamState
    data class Error(val message: String, val diagnosticDetail: String? = null) : AiStreamState
}

enum class AiPresetAction {
    SUMMARIZE,
    ACTION_ITEMS,
    IMPROVE_WRITING,
    TRANSLATE,
    EXPLAIN_SIMPLY
}

/**
 * Free Gemini inference powered by Firebase AI Logic + Firebase App Check.
 * No API keys or Cloud Billing required (primary: gemini-4-hydrogen, fallback: gemini-3.5-flash-lite).
 */
object FluffyAiEngine {

    private val assistantSystemInstruction = content {
        text(
            "You are a concise, helpful writing and study assistant inside a mobile notes app. " +
                "Reply clearly in the user's language (Arabic, French, English, or Tamazight if requested) " +
                "without meta commentary, disclaimers, or mentioning underlying model names."
        )
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = assistantSystemInstruction
        )

    private val primaryTextModel: GenerativeModel by lazy {
        createTextModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        createTextModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private val checklistSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "items" to Schema.array(Schema.string())
            )
        )
    }

    private fun createChecklistModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = checklistSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChecklistModel: GenerativeModel by lazy {
        createChecklistModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackChecklistModel: GenerativeModel by lazy {
        createChecklistModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private val flashcardSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "cards" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "front" to Schema.string(),
                            "back" to Schema.string()
                        )
                    )
                )
            )
        )
    }

    private fun createFlashcardModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = flashcardSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryFlashcardModel: GenerativeModel by lazy {
        createFlashcardModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackFlashcardModel: GenerativeModel by lazy {
        createFlashcardModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    internal fun isAppCheckException(e: Exception): Boolean =
        e.message.orEmpty().contains("app check", ignoreCase = true)

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isAppCheckException(e)) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model hit App Check error; forcing single token refresh and retry", e)
                val refreshed = refreshAppCheckTokenOnce()
                if (refreshed) {
                    return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
                }
                throw e
            }
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamText(
        prompt: String,
        onStartAttempt: () -> Unit,
        onDelta: (accumulatedText: String) -> Unit
    ): String {
        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            onStartAttempt()
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun extractChecklistItems(
        sourceText: String,
        isArabic: Boolean
    ): List<String> {
        val cleanSource = sourceText.trim().take(12_000)
        if (cleanSource.isEmpty()) return emptyList()
        val prompt = if (isArabic) {
            "استخرج قائمة مهام عملية وقابلة للتنفيذ من النص التالي على شكل نقاط واضحة ومختصرة:\n\n$cleanSource"
        } else {
            "Extract concise, actionable checklist tasks from the following text:\n\n$cleanSource"
        }
        val rawJson = runWithFallback(primaryChecklistModel, fallbackChecklistModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) sb.append(delta)
            }
            sb.toString()
        }
        return withContext(Dispatchers.Default) {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("items") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "").trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }
    }

    suspend fun generateFlashcards(
        sourceText: String,
        isArabic: Boolean,
        maxCards: Int = 10
    ): List<Pair<String, String>> {
        val cleanSource = sourceText.trim().take(14_000)
        if (cleanSource.isEmpty()) return emptyList()
        val prompt = if (isArabic) {
            "أنشئ ما بين 4 إلى $maxCards بطاقات استذكار (سؤال/مصطلح في front وإجابة دقيقة ومختصرة في back) من المحتوى التالي:\n\n$cleanSource"
        } else {
            "Create 4 to $maxCards study flashcards (clear question or term in 'front' and concise answer in 'back') from this content:\n\n$cleanSource"
        }
        val rawJson = runWithFallback(primaryFlashcardModel, fallbackFlashcardModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) sb.append(delta)
            }
            sb.toString()
        }
        return withContext(Dispatchers.Default) {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("cards") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val front = obj.optString("front", "").trim()
                    val back = obj.optString("back", "").trim()
                    if (front.isNotEmpty() && back.isNotEmpty()) {
                        add(front to back)
                    }
                }
            }
        }
    }

    fun buildPresetPrompt(
        action: AiPresetAction,
        contextText: String,
        isArabic: Boolean
    ): String {
        val trimmedContext = contextText.trim().take(14_000)
        return when (action) {
            AiPresetAction.SUMMARIZE -> if (isArabic) {
                "لخّص النص التالي في نقاط واضحة ومباشرة تحافظ على أهم الأفكار:\n\n$trimmedContext"
            } else {
                "Summarize the following text into clear, concise bullet points capturing the key ideas:\n\n$trimmedContext"
            }
            AiPresetAction.ACTION_ITEMS -> if (isArabic) {
                "استخرج المهام والخطوات العملية المطلوبة من النص التالي في قائمة نقاط واضحة:\n\n$trimmedContext"
            } else {
                "Extract clear, actionable next steps and tasks from the following text as bullet points:\n\n$trimmedContext"
            }
            AiPresetAction.IMPROVE_WRITING -> if (isArabic) {
                "أعد صياغة النص التالي بأسلوب احترافي ومنسّق مع الحفاظ على المعنى الأصلي ولغة النص:\n\n$trimmedContext"
            } else {
                "Polish and improve the clarity, flow, and structure of the following text while keeping the original language and meaning:\n\n$trimmedContext"
            }
            AiPresetAction.TRANSLATE -> if (isArabic) {
                "إذا كان النص بالعربية ترجمه إلى الإنجليزية بدقة، وإذا كان بلغة أخرى فترجمه إلى العربية الفصحى الواضحة:\n\n$trimmedContext"
            } else {
                "Translate the following text cleanly (if non-English translate to English; if English translate to clear Arabic):\n\n$trimmedContext"
            }
            AiPresetAction.EXPLAIN_SIMPLY -> if (isArabic) {
                "اشرح المحتوى التالي بأسلوب مبسّط وسهل الفهم مع مثال توضيحي إذا أمكن:\n\n$trimmedContext"
            } else {
                "Explain the following content in simple, easy-to-understand terms with a brief example if helpful:\n\n$trimmedContext"
            }
        }
    }
}

class AiAssistantSessionController(
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val state: StateFlow<AiStreamState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var lastPrompt: String? = null

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        val current = _state.value
        if (current is AiStreamState.Streaming && current.text.isNotBlank()) {
            _state.value = AiStreamState.Success(current.text)
        } else if (current is AiStreamState.Loading) {
            _state.value = AiStreamState.Idle
        }
    }

    fun reset() {
        activeJob?.cancel()
        activeJob = null
        lastPrompt = null
        _state.value = AiStreamState.Idle
    }

    fun retry(isArabic: Boolean) {
        val prompt = lastPrompt ?: return
        submitPrompt(prompt, isArabic)
    }

    fun submitPrompt(prompt: String, isArabic: Boolean) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        lastPrompt = trimmed
        activeJob?.cancel()
        activeJob = scope.launch {
            _state.value = AiStreamState.Loading
            try {
                val fullText = FluffyAiEngine.streamText(
                    prompt = trimmed,
                    onStartAttempt = { _state.value = AiStreamState.Loading },
                    onDelta = { partial -> _state.value = AiStreamState.Streaming(partial) }
                )
                if (fullText.isNotBlank()) {
                    _state.value = AiStreamState.Success(fullText)
                } else {
                    _state.value = AiStreamState.Error(
                        if (isArabic) "أعاد النموذج استجابة فارغة. حاول مرة أخرى."
                        else "The model returned an empty response. Please try again."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out after fallback", e)
                com.example.utils.CrashReporter.reportNonFatal(throwable = e, screenTag = "ai_assistant")
                _state.value = AiStreamState.Error(
                    if (isArabic) "انتهت مهلة الاتصال بالمساعد. تحقق من الإنترنت وحاول مجدداً."
                    else "AI request timed out. Check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                val isAppCheck = FluffyAiEngine.isAppCheckException(e)
                val customMsg = if (isAppCheck) {
                    buildAppCheckFailureDiagnostics(
                        com.example.utils.CrashReporter.appContextOrNull(),
                        e.localizedMessage ?: e.message
                    )
                } else {
                    null
                }
                com.example.utils.CrashReporter.reportNonFatal(
                    throwable = e,
                    screenTag = "ai_assistant",
                    customMessage = customMsg
                )
                val userMsg = if (isAppCheck) {
                    if (isArabic) {
                        "تعذّر التحقق من صلاحية التطبيق (Firebase App Check). تحقّق من التفاصيل بالأسفل وأعد المحاولة."
                    } else {
                        "App verification failed (Firebase App Check). Check the details below and retry."
                    }
                } else {
                    e.localizedMessage ?: if (isArabic) "تعذر تشغيل المساعد الذكي." else "AI request failed."
                }
                _state.value = AiStreamState.Error(
                    message = userMsg,
                    diagnosticDetail = customMsg
                )
            }
        }
    }

    fun runStructuredChecklist(
        sourceText: String,
        isArabic: Boolean,
        onExtracted: (List<String>) -> Unit
    ) {
        if (sourceText.isBlank()) return
        activeJob?.cancel()
        activeJob = scope.launch {
            _state.value = AiStreamState.Loading
            try {
                val items = FluffyAiEngine.extractChecklistItems(sourceText, isArabic)
                if (items.isEmpty()) {
                    _state.value = AiStreamState.Error(
                        if (isArabic) "لم يتم العثور على مهام واضحة في النص."
                        else "No actionable checklist tasks were detected in this text."
                    )
                } else {
                    _state.value = AiStreamState.Success(items.joinToString("\n") { "• $it" })
                    onExtracted(items)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Checklist extraction timed out", e)
                com.example.utils.CrashReporter.reportNonFatal(throwable = e, screenTag = "ai_checklist")
                _state.value = AiStreamState.Error(
                    if (isArabic) "انتهت مهلة استخراج المهام. حاول مرة أخرى."
                    else "Checklist extraction timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Checklist extraction failed", e)
                val isAppCheck = FluffyAiEngine.isAppCheckException(e)
                val customMsg = if (isAppCheck) {
                    buildAppCheckFailureDiagnostics(
                        com.example.utils.CrashReporter.appContextOrNull(),
                        e.localizedMessage ?: e.message
                    )
                } else {
                    null
                }
                com.example.utils.CrashReporter.reportNonFatal(
                    throwable = e,
                    screenTag = "ai_checklist",
                    customMessage = customMsg
                )
                val userMsg = if (isAppCheck) {
                    if (isArabic) {
                        "تعذّر التحقق من صلاحية التطبيق (Firebase App Check). تحقّق من التفاصيل بالأسفل."
                    } else {
                        "App verification failed (Firebase App Check). Check the details below."
                    }
                } else {
                    e.localizedMessage ?: if (isArabic) "تعذر استخراج قائمة المهام." else "Failed to extract tasks."
                }
                _state.value = AiStreamState.Error(
                    message = userMsg,
                    diagnosticDetail = customMsg
                )
            }
        }
    }
}
