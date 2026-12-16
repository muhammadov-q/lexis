package org.example.project.feature.history.data.repository

import org.example.project.core.network.ApiConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.example.project.core.network.ApiException
import org.example.project.feature.history.data.network.HistoryApi
import org.example.project.feature.history.domain.model.HistoryMatch
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class HistoryRepositoryImplTest {
    @Test
    fun getHistoryMapsPreviewTextFromPredictions() = runTest {
        val api = historyApi(
            listBody =
                """
                [
                  {
                    "id": 1,
                    "created_at": "2026-11-03T10:30:00Z",
                    "filename": "page.png",
                    "model_version": "eparchos",
                    "predictions": [
                      {"text":"λόγος","probabilities":{"λόγος":0.9},"box":{"x":1,"y":2,"w":3,"h":4},"line":0,"gloss":{"lemma":"λόγος","translation":"word","definition":"def"}},
                      {"text":"ἐστίν","probabilities":{"ἐστίν":0.8},"box":{"x":5,"y":6,"w":7,"h":8},"line":0,"gloss":{"lemma":"εἰμί","translation":"is","definition":"def"}}
                    ]
                  }
                ]
                """.trimIndent(),
        )
        val repository = HistoryRepositoryImpl(api)

        val items = repository.getHistory()

        assertEquals(1, items.size)
        assertEquals("page.png", items.first().filename)
        assertEquals("λόγος ἐστίν", items.first().previewText)
    }

    @Test
    fun searchSendsTheQueryAndPointsAtTheMatchedWord() = runTest {
        val requests = mutableListOf<HttpRequestData>()
        val words = (0 until 12).joinToString(",") { word("w$it") }
        val repository = HistoryRepositoryImpl(
            jsonApi(requests, """[${recognition(id = 3, words = words, matchedWord = 5)}]"""),
        )

        val items = repository.searchHistory("εστι")

        val request = requests.single()
        assertEquals("/recognitions", request.url.encodedPath)
        assertEquals("εστι", request.url.parameters["q"])
        assertEquals(
            HistoryMatch(wordIndex = 5, before = "… w3 w4", word = "w5", after = "w6 w7 w8 w9 w10 w11"),
            items.single().match,
        )
    }

    @Test
    fun aMatchNearTheStartHasNoEllipsis() = runTest {
        val words = listOf("λόγος", "ἐστίν", "θεοῦ").joinToString(",") { word(it) }
        val repository = HistoryRepositoryImpl(jsonApi(body = "[${recognition(id = 1, words = words, matchedWord = 1)}]"))

        val match = repository.searchHistory("εστιν").single().match

        assertEquals(HistoryMatch(wordIndex = 1, before = "λόγος", word = "ἐστίν", after = "θεοῦ"), match)
    }

    @Test
    fun aResultThatMatchedByFileNameHasNoMatchedWord() = runTest {
        val repository = HistoryRepositoryImpl(
            jsonApi(body = "[${recognition(id = 1, words = word("λόγος"), matchedWord = null)}]"),
        )

        assertNull(repository.searchHistory("page").single().match)
    }

    @Test
    fun getRecognitionDetailMapsPredictionAndImage() = runTest {
        val image = byteArrayOf(1, 2, 3, 4)
        val api = historyApi(
            detailBody =
                """
                {
                  "id": 7,
                  "created_at": "2026-11-03T10:30:00Z",
                  "filename": "saved.png",
                  "model_version": "eparchos",
                  "predictions": [
                    {"text":"λόγος","probabilities":{},"box":{"x":10,"y":20,"w":30,"h":40},"line":0,"gloss":{"lemma":"λόγος","translation":"word","definition":"def"},"line_translation":"A word."},
                    {"text":"?","probabilities":{"?":0.5},"box":{"x":1,"y":2,"w":3,"h":4}}
                  ]
                }
                """.trimIndent(),
            imageBody = image,
        )
        val repository = HistoryRepositoryImpl(api)

        val detail = repository.getRecognitionDetail(7)

        assertEquals(7, detail.id)
        assertEquals("saved.png", detail.filename)
        assertEquals("eparchos", detail.modelVersion)
        assertEquals(listOf("λόγος", "?"), detail.prediction.predictions.map { it.text })
        assertEquals(emptyMap(), detail.prediction.predictions[0].probabilities)
        assertEquals("A word.", detail.prediction.predictions[0].lineTranslation)
        assertEquals("", detail.prediction.predictions[1].gloss.translation)
        assertEquals(null, detail.prediction.predictions[1].lineTranslation)
        assertContentEquals(image, detail.imageBytes)
    }

    @Test
    fun getRecognitionDetailKeepsDetailWhenImageRequestFails() = runTest {
        val api = historyApi(imageStatus = HttpStatusCode.InternalServerError)
        val repository = HistoryRepositoryImpl(api)

        val detail = repository.getRecognitionDetail(7)

        assertEquals(1, detail.id)
        assertEquals("f.png", detail.filename)
        assertEquals(null, detail.imageBytes)
    }

    @Test
    fun getRecognitionDetailPropagatesNotFound() = runTest {
        val api = historyApi(detailStatus = HttpStatusCode.NotFound)
        val repository = HistoryRepositoryImpl(api)

        val error = assertFailsWith<ApiException> { repository.getRecognitionDetail(55) }

        assertEquals(404, error.status)
    }

    private fun jsonApi(requests: MutableList<HttpRequestData> = mutableListOf(), body: String): HistoryApi {
        val engine = MockEngine { request ->
            requests += request
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        return HistoryApi(HttpClient(engine), ApiConfig("http://localhost:8000"))
    }

    private fun word(text: String) =
        """{"text":"$text","probabilities":{},"box":{"x":1,"y":2,"w":3,"h":4},"line":0,"gloss":null}"""

    private fun recognition(id: Long, words: String, matchedWord: Int?) =
        """{"id":$id,"created_at":"2026-11-03T10:30:00Z","filename":"page.png","model_version":"m",""" +
            """"predictions":[$words],"matched_word":${matchedWord ?: "null"}}"""

    private fun historyApi(
        listBody: String = "[]",
        detailBody: String =
            """
            {"id":1,"created_at":"2026-11-03T10:30:00Z","filename":"f.png","model_version":"m","predictions":[]}
            """.trimIndent(),
        detailStatus: HttpStatusCode = HttpStatusCode.OK,
        imageBody: ByteArray = byteArrayOf(),
        imageStatus: HttpStatusCode = HttpStatusCode.OK,
    ): HistoryApi {
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/recognitions" -> respond(
                    content = listBody,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                "/recognitions/7", "/recognitions/55", "/recognitions/1" -> respond(
                    content = detailBody,
                    status = detailStatus,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                "/recognitions/7/image", "/recognitions/55/image", "/recognitions/1/image" -> respond(
                    content = imageBody,
                    status = imageStatus,
                    headers = headersOf(HttpHeaders.ContentType, "image/png"),
                )
                else -> error("Unexpected path: ${request.url.encodedPath}")
            }
        }
        return HistoryApi(HttpClient(engine), ApiConfig("http://localhost:8000"))
    }
}
