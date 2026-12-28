package com.hamgar.soundvibe.data.remote.ai

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeminiInsightServiceTest {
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
            GeminiInsightService(client).generateDailyInsight("test-key", "Write a daily insight.")
        } finally {
            client.close()
        }
    }
}
