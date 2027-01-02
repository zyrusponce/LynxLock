package com.lynxlock.app.data.remote.ai

import com.lynxlock.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface AiDeckResult {
    data class Success(val deck: ExtractedDeckDto) : AiDeckResult
    data class Error(val code: AiDeckErrorCode, val message: String) : AiDeckResult
}

enum class AiDeckErrorCode {
    EMPTY_TEXT,
    TEXT_TOO_SHORT,
    TEXT_TOO_LONG,
    NOT_CONFIGURED,
    NO_INTERNET,
    TIMEOUT,
    RATE_LIMITED,
    BAD_REQUEST,
    SERVER_ERROR,
    INVALID_RESPONSE,
    NETWORK_ERROR,
}

/**
 * Posts clean note text to the Cloudflare Worker that proxies Groq. The API key never lives in
 * the app; the Worker holds it as a secret. All network errors map to short user-facing messages.
 */
class AiDeckApiClient(
    private val proxyUrl: String = BuildConfig.AI_PROXY_URL,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun extractDeck(rawText: String): AiDeckResult {
        val notes = rawText.trim()
        if (notes.isEmpty()) {
            return AiDeckResult.Error(AiDeckErrorCode.EMPTY_TEXT, "Paste or import notes first.")
        }
        if (notes.length < AI_MIN_RAW_TEXT_CHARS) {
            return AiDeckResult.Error(
                AiDeckErrorCode.TEXT_TOO_SHORT,
                "Add more study notes before generating a quiz.",
            )
        }
        if (notes.length > AI_MAX_RAW_TEXT_CHARS) {
            return AiDeckResult.Error(
                AiDeckErrorCode.TEXT_TOO_LONG,
                "Notes are too long for the AI (max 14,000 characters). Shorten them and try again.",
            )
        }

        val url = proxyUrl.trim().trimEnd('/')
        if (url.isEmpty() || url.contains("YOUR-SUBDOMAIN", ignoreCase = true)) {
            return AiDeckResult.Error(
                AiDeckErrorCode.NOT_CONFIGURED,
                "Quiz generation is not set up yet. Add your Worker URL in gradle.properties and rebuild.",
            )
        }

        val request = try {
            Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .post(json.encodeToString(AiImportRequest(notes)).toRequestBody(JSON_MEDIA_TYPE))
                .build()
        } catch (error: IllegalArgumentException) {
            return AiDeckResult.Error(
                AiDeckErrorCode.NOT_CONFIGURED,
                "Quiz generation is not set up yet. Check the Worker URL and rebuild.",
            )
        }

        return withContext(ioDispatcher) {
            try {
                httpClient.newCall(request).await().use { response ->
                    parseResponse(response.code, response.body?.string().orEmpty())
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: SocketTimeoutException) {
                AiDeckResult.Error(
                    AiDeckErrorCode.TIMEOUT,
                    "Quiz generation took too long. Check your connection and try again.",
                )
            } catch (error: UnknownHostException) {
                AiDeckResult.Error(AiDeckErrorCode.NO_INTERNET, "No internet connection. Connect and try again.")
            } catch (error: ConnectException) {
                AiDeckResult.Error(AiDeckErrorCode.NO_INTERNET, "No internet connection. Connect and try again.")
            } catch (error: IOException) {
                AiDeckResult.Error(
                    AiDeckErrorCode.NETWORK_ERROR,
                    "Could not reach the AI service. Check your connection and try again.",
                )
            }
        }
    }

    private fun parseResponse(status: Int, bodyText: String): AiDeckResult {
        if (status in 200..299) {
            val deck = try {
                json.decodeFromString<ExtractedDeckDto>(bodyText)
            } catch (error: SerializationException) {
                null
            } catch (error: IllegalArgumentException) {
                null
            }
            return if (deck != null && deck.isValid()) {
                AiDeckResult.Success(deck)
            } else {
                AiDeckResult.Error(
                    AiDeckErrorCode.INVALID_RESPONSE,
                    "AI returned an unexpected response. Try again.",
                )
            }
        }
        val serverMessage = runCatching { json.decodeFromString<AiErrorDto>(bodyText) }
            .getOrNull()
            ?.error
            ?.takeIf { it.isNotBlank() }
        return when (status) {
            400, 413 -> AiDeckResult.Error(
                AiDeckErrorCode.BAD_REQUEST,
                serverMessage ?: "AI could not read these notes. Try again with shorter or cleaner text.",
            )
            429 -> AiDeckResult.Error(
                AiDeckErrorCode.RATE_LIMITED,
                serverMessage ?: "AI rate limit reached. Wait about a minute and try again.",
            )
            in 500..599 -> AiDeckResult.Error(
                AiDeckErrorCode.SERVER_ERROR,
                serverMessage ?: "The AI service had a problem. Try again in a moment.",
            )
            else -> AiDeckResult.Error(
                AiDeckErrorCode.SERVER_ERROR,
                serverMessage ?: "Quiz generation failed. Try again in a moment.",
            )
        }
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { runCatching { cancel() } }
        enqueue(object : Callback {
            override fun onFailure(call: Call, error: IOException) {
                if (continuation.isActive) continuation.resumeWithException(error)
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) {
                    continuation.resume(response)
                } else {
                    response.close()
                }
            }
        })
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .build()
    }
}
