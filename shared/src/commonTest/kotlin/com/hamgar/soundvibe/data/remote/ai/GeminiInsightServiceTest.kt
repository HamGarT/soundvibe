package com.hamgar.soundvibe.data.remote.ai

import com.hamgar.soundvibe.domain.model.InsightLanguage
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeminiInsightServiceTest {
    @Test
    fun sendsKeyInHeaderAndGivesGeminiLongerToRespond() = runTest {
        val client = HttpClient(MockEngine { request ->
            assertEquals("test-key", request.headers["x-goog-api-key"])
            assertNull(request.url.parameters["key"])
            val timeout = assertNotNull(request.getCapabilityOrNull(HttpTimeoutCapability))
            assertEquals(45_000L, timeout.requestTimeoutMillis)
            assertEquals(30_000L, timeout.socketTimeoutMillis)
            respond("""{"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":"An insight."}]}}]}""")
        }) {
            install(ContentNegotiation) { json() }
            install(HttpTimeout) { requestTimeoutMillis = 15_000 }
        }
        try {
            GeminiInsightService(client).generateDailyInsight("test-key", "Write an insight.", InsightLanguage.ENGLISH)
                .getOrThrow()
        } finally {
            client.close()
        }
    }

    @Test
    fun languageSwitchUpdatesTheSystemInstructionOnTheSameClient() = runTest {
        val instructions = mutableListOf<String>()
        val client = HttpClient(MockEngine { request ->
            val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
            val instruction = body.getValue("system_instruction").jsonObject.getValue("parts").jsonArray.single()
            instructions += instruction.jsonObject.getValue("text").jsonPrimitive.content
            respond("""{"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":"An insight."}]}}]}""")
        }) {
            install(ContentNegotiation) { json() }
        }
        try {
            val service = GeminiInsightService(client)
            service.generateDailyInsight("test-key", "An English listening fact.", InsightLanguage.ENGLISH).getOrThrow()
            service.generateDailyInsight("test-key", "An English listening fact.", InsightLanguage.SPANISH).getOrThrow()

            assertEquals(2, instructions.size)
            assertContains(instructions[0], "entirely in casual English")
            assertContains(instructions[1], "entirely in casual Spanish")
        } finally {
            client.close()
        }
    }

    @Test
    fun joinsAllAnswerPartsAndSkipsThoughts() = runTest {
        val result = generate(
            "STOP",
            """{"thought":true,"text":"Draft"},{"text":"Try \"Right Here\" by"},{"text":" Example Artist next!"}""",
        )

        assertEquals("Try \"Right Here\" by Example Artist next!", result.getOrThrow())
    }

    @Test
    fun rejectsResponsesThatDidNotFinishEvenIfTheyEndWithPunctuation() = runTest {
        val result = generate("MAX_TOKENS", """{"text":"That track was on repeat."}""")

        assertTrue(result.isFailure)
    }

    @Test
    fun rejectsDanglingEndingsEvenAfterANaturalStop() = runTest {
        for (parts in listOf(
            """{"text":"What's after \"Right Here\" by"}""",
            """{"text":"That track was on an endless loop. Spin"}""",
        )) {
            assertTrue(generate("STOP", parts).isFailure)
        }
    }

    private suspend fun generate(finishReason: String, parts: String): Result<String> {
        val client = HttpClient(MockEngine {
            respond("""{"candidates":[{"finishReason":"$finishReason","content":{"parts":[$parts]}}]}""")
        }) {
            install(ContentNegotiation) { json() }
        }
        return try {
            GeminiInsightService(client).generateDailyInsight("test-key", "Write a daily insight.", InsightLanguage.ENGLISH)
        } finally {
            client.close()
        }
    }
}
