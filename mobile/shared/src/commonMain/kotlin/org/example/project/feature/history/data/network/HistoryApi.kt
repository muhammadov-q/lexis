package org.example.project.feature.history.data.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import org.example.project.core.network.ApiConfig
import org.example.project.core.network.ApiException
import org.example.project.core.network.apiException
import org.example.project.core.network.apiJson
import org.example.project.feature.history.data.network.models.LineCorrectionRequestDto
import org.example.project.feature.history.data.network.models.RecognitionDto

class HistoryApi(
    private val client: HttpClient,
    private val config: ApiConfig,
) {

    suspend fun getRecognitions(): List<RecognitionDto> {
        val endpoint = config.url("recognitions")
        return responseBodyOrThrow(clientGet(endpoint))
    }

    /** The backend matches the file name, the words and their translations, ignoring accents. */
    suspend fun searchRecognitions(query: String): List<RecognitionDto> {
        val endpoint = config.url("recognitions")
        return responseBodyOrThrow(clientGet(endpoint) { parameter("q", query) })
    }

    suspend fun getRecognition(id: Long): RecognitionDto {
        val endpoint = config.url("recognitions/$id")
        return responseBodyOrThrow(clientGet(endpoint))
    }

    suspend fun getRecognitionImage(id: Long): ByteArray {
        val endpoint = config.url("recognitions/$id/image")
        val response = clientGet(endpoint)
        if (response.status.value != HttpStatusCode.OK.value) {
            throw apiException(response.status.value, response.bodyAsText())
        }
        return response.body()
    }

    /**
     * Replaces the words of one line of a saved result with [text]. [line] counts from 0.
     * The backend places the new words on the page and returns the whole updated result.
     */
    suspend fun correctLine(id: Long, line: Int, text: String): RecognitionDto {
        val endpoint = config.url("recognitions/$id/lines/$line")
        val body = apiJson.encodeToString(LineCorrectionRequestDto(text))
        return responseBodyOrThrow(
            send {
                client.put(endpoint) {
                    header(HttpHeaders.ContentType, "application/json")
                    setBody(body)
                }
            }
        )
    }

    private suspend fun clientGet(
        endpoint: String,
        block: HttpRequestBuilder.() -> Unit = {},
    ): HttpResponse = send { client.get(endpoint, block) }

    private suspend fun send(call: suspend () -> HttpResponse): HttpResponse {
        return try {
            call()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            throw ApiException(ApiException.NO_RESPONSE)
        }
    }

    private suspend inline fun <reified T> responseBodyOrThrow(response: HttpResponse): T {
        val status = response.status.value
        val body = response.bodyAsText()
        if (status != HttpStatusCode.OK.value) {
            throw apiException(status, body)
        }
        return apiJson.decodeFromString(body)
    }
}

