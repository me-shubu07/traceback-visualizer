package com.tracebackvisualizer.data.remote

import com.tracebackvisualizer.data.analyzer.AnalysisJson
import com.tracebackvisualizer.data.session.AnalysisBundle
import com.tracebackvisualizer.data.preferences.SettingsRepository
import com.tracebackvisualizer.domain.analyzer.AnalysisException
import com.tracebackvisualizer.domain.analyzer.AnalysisValidator
import com.tracebackvisualizer.domain.model.AnalysisResult
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Retrofit

/**
 * Optional, explicitly enabled AI layer. The local rule result is always
 * produced first; this class only replaces the story after validation passes.
 */
@Singleton
class LlmEnhancer @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val okHttpClient: OkHttpClient,
) {
    suspend fun enhance(bundle: AnalysisBundle): AnalysisResult = withContext(Dispatchers.IO) {
        val settings = settingsRepository.settings.first()
        if (!settings.llmEnabled) {
            throw AnalysisException("Enable the AI assistant in Settings first.")
        }
        if (settings.llmApiKey.isBlank()) {
            throw AnalysisException("Add an API key in Settings before using the AI assistant.")
        }
        val baseUrl = settings.llmBaseUrl.trim().let { if (it.endsWith('/')) it else "$it/" }
        if (!baseUrl.startsWith("https://") && !baseUrl.startsWith("http://")) {
            throw AnalysisException("The API base URL must start with https:// or http://.")
        }

        val api = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .build()
            .create(LlmApi::class.java)

        val payload = buildJsonObject {
            put("model", settings.llmModel)
            put("temperature", 0.2)
            put(
                "response_format",
                buildJsonObject { put("type", "json_object") },
            )
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "system")
                            put("content", LlmPromptBuilder.systemPrompt())
                        },
                    )
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put("content", LlmPromptBuilder.userPrompt(
                                bundle.code,
                                bundle.traceback,
                                bundle.result,
                            ))
                        },
                    )
                },
            )
        }
        val requestBody = payload.toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val startedAt = System.nanoTime()
        val responseText = try {
            api.complete("Bearer ${settings.llmApiKey}", requestBody).use { it.string() }
        } catch (exception: HttpException) {
            throw AnalysisException(
                "The AI provider rejected the request (HTTP ${exception.code()}). " +
                    "Check the key, model and endpoint in Settings.",
                exception,
            )
        } catch (exception: IOException) {
            throw AnalysisException(
                "The AI request could not reach the provider. Your local analysis is unchanged.",
                exception,
            )
        } catch (exception: Exception) {
            throw AnalysisException(
                "The AI request failed. Your local analysis is unchanged.",
                exception,
            )
        }

        val content = extractContent(responseText)
        val parsed = try {
            AnalysisJson.instance.decodeFromString(AnalysisResult.serializer(), cleanJson(content))
        } catch (exception: SerializationException) {
            throw AnalysisException(
                "The AI returned a result that did not match the analysis format. " +
                    "Your local rule result is unchanged.",
                exception,
            )
        } catch (exception: IllegalArgumentException) {
            throw AnalysisException(
                "The AI returned malformed JSON. Your local rule result is unchanged.",
                exception,
            )
        }

        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
        val sanitized = LlmResultSanitizer.sanitize(parsed, elapsedMs, settings.llmModel)
        AnalysisValidator.validate(sanitized, bundle.code)
    }

    private fun extractContent(responseText: String): String {
        return try {
            val root = Json.parseToJsonElement(responseText).jsonObject
            root["choices"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("message")
                ?.jsonObject?.get("content")
                ?.jsonPrimitive?.contentOrNull
                ?: throw AnalysisException("The AI response did not contain a message.")
        } catch (exception: AnalysisException) {
            throw exception
        } catch (exception: Exception) {
            throw AnalysisException(
                "The AI response could not be read. Your local analysis is unchanged.",
                exception,
            )
        }
    }

    private fun cleanJson(content: String): String {
        var text = content.trim()
        if (text.startsWith("```")) {
            text = text.substringAfter('\n', "").trim()
            if (text.endsWith("```")) text = text.dropLast(3).trim()
        }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start >= 0 && end > start) text = text.substring(start, end + 1)
        return text
    }
}
