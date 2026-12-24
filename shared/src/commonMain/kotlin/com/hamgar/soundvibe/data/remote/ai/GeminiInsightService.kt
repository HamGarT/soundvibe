package com.hamgar.soundvibe.data.remote.ai

import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class GeminiInsightService(
    private val client: HttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun generateDailyInsight(apiKey: String, prompt: String): Result<String> = runCatching {
        val response = client.post(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey",
        ) {
            contentType(ContentType.Application.Json)
            setBody(
                GeminiRequest(
                    contents = listOf(Content(parts = listOf(Part(text = prompt)))),
                ),
            )
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val err = runCatching { json.decodeFromString(GeminiErrorResponse.serializer(), body) }.getOrNull()
            error(err?.error?.message ?: "Gemini request failed (${response.status.value})")
        }
        val parsed = json.decodeFromString(GeminiResponse.serializer(), body)
        parsed.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: error("Gemini returned no text")
    }
}

@Serializable
private data class GeminiRequest(val contents: List<Content>)

@Serializable
private data class Content(val parts: List<Part>)

@Serializable
private data class Part(val text: String)

@Serializable
private data class GeminiResponse(val candidates: List<Candidate> = emptyList())

@Serializable
private data class Candidate(val content: CandidateContent? = null)

@Serializable
private data class CandidateContent(val parts: List<Part> = emptyList())

@Serializable
private data class GeminiErrorResponse(val error: GeminiError? = null)

@Serializable
private data class GeminiError(val message: String? = null, @SerialName("status") val status: String? = null)
