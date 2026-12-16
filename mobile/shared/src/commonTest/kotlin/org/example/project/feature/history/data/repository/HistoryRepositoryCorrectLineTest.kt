package org.example.project.feature.history.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.example.project.core.network.ApiConfig
import org.example.project.core.network.ApiException
import org.example.project.feature.history.data.network.HistoryApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistoryRepositoryCorrectLineTest {
    @Test
    fun correctLineSendsTheTextAndMapsTheCorrectedWords() = runTest {
        var sent: HttpRequestData? = null
        val repository = repository { request ->
            sent = request
            json(
                """
                {
                  "id": 7,
                  "created_at": "2026-11-03T10:30:00Z",
                  "filename": "saved.png",
                  "model_version": "eparchos",
                  "predictions": [
                    {"text":"λόγος","probabilities":{"λόγος":0.9},"box":{"x":1,"y":2,"w":3,"h":4},"line":0},
                    {"text":"ἐστί","probabilities":{},"box":{"x":5,"y":6,"w":7,"h":8},"line":0,"corrected":true}
                  ]
                }
                """.trimIndent(),
            )
        }

        val prediction = repository.correctLine(7, 0, "λόγος ἐστί")

        val request = sent!!
        assertEquals(HttpMethod.Put, request.method)
        assertEquals("/recognitions/7/lines/0", request.url.encodedPath)
        assertEquals("""{"text":"λόγος ἐστί"}""", (request.body as TextContent).text)
        assertEquals(7, prediction.savedId)
        assertEquals(listOf("λόγος", "ἐστί"), prediction.predictions.map { it.text })
        assertFalse(prediction.predictions[0].corrected)
        assertTrue(prediction.predictions[1].corrected)
    }

    @Test
    fun correctLineKeepsTheBackendMessage() = runTest {
        val repository = repository {
            json("""{"detail":"This result has no line 3."}""", HttpStatusCode.NotFound)
        }

        val error = assertFailsWith<ApiException> { repository.correctLine(7, 3, "x") }

        assertEquals(404, error.status)
        assertEquals("This result has no line 3.", error.detail)
    }

    @Test
    fun correctLineReportsNoResponseWhenTheServerCannotBeReached() = runTest {
        val repository = repository { error("Connection refused") }

        val error = assertFailsWith<ApiException> { repository.correctLine(7, 0, "x") }

        assertEquals(ApiException.NO_RESPONSE, error.status)
        assertNull(error.detail)
    }

    private fun repository(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ) = HistoryRepositoryImpl(HistoryApi(HttpClient(MockEngine(handler)), ApiConfig("http://localhost:8000")))

    private fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) = respond(
        content = body,
        status = status,
        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
    )
}
