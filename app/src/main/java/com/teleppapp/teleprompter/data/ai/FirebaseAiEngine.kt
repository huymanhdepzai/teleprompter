package com.teleppapp.teleprompter.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.teleppapp.teleprompter.BuildConfig
import com.teleppapp.teleprompter.data.model.ScriptMode
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MVP trên gói Spark: gọi thẳng Gemini qua Firebase AI Logic (bậc miễn phí của Gemini Developer API).
 * Không có API key trong APK; App Check (Play Integrity) bảo vệ endpoint.
 */
@Singleton
class FirebaseAiEngine @Inject constructor() : AiEngine {

    @Serializable
    private data class Out(
        val title: String = "",
        val format: String = "TEXT",
        val body: String = "",
        val cards: List<String> = emptyList(),
        val estimatedSeconds: Int = 0,
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val schema = Schema.obj(
        mapOf(
            "title" to Schema.string(),
            "format" to Schema.enumeration(listOf("TEXT", "CARDS")),
            "body" to Schema.string(),
            "cards" to Schema.array(Schema.string()),
            "estimatedSeconds" to Schema.integer(),
        )
    )

    private fun model(temperature: Float) = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = BuildConfig.AI_MODEL,
        generationConfig = generationConfig {
            this.temperature = temperature
            responseMimeType = "application/json"
            responseSchema = schema
        },
        systemInstruction = content { text(AiPrompts.SYSTEM) },
    )

    override suspend fun generate(request: AiRequest): AiResult {
        val temperature = if (request.action == AiAction.CREATE) 0.7f else 0.3f
        val prompt = content {
            // Ảnh và PDF gửi nguyên dữ liệu; tệp chữ đã nằm trong prompt.
            request.attachments.forEach { a -> a.bytes?.let { inlineData(it, a.mimeType) } }
            text(AiPrompts.userPrompt(request))
        }
        val response = model(temperature).generateContent(prompt)
        val text = response.text ?: run {
            Log.w("FirebaseAiEngine", "Empty response: finishReason=${response.candidates.firstOrNull()?.finishReason} promptFeedback=${response.promptFeedback}")
            throw AiException.BadResponse()
        }
        val out = runCatching { json.decodeFromString(Out.serializer(), text.trim()) }
            .getOrElse {
                Log.w("FirebaseAiEngine", "Cannot parse AI JSON: ${text.take(500)}", it)
                throw AiException.BadResponse()
            }
        return AiResult(
            title = out.title,
            format = request.format,
            body = out.body,
            cards = out.cards,
            estimatedSeconds = out.estimatedSeconds,
        )
    }
}
