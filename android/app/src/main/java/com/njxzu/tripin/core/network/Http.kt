package com.njxzu.tripin.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class HttpResult(val code: Int, val body: String) {
    val isSuccess: Boolean get() = code in 200..299
}

/** Shared HTTP client. Every call throws [IOException] on connectivity failures. */
object Http {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        // DeepSeek completions for multi-day trips can take a while.
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json".toMediaType()

    suspend fun get(url: HttpUrl): HttpResult = execute(Request.Builder().url(url).get().build())

    suspend fun postJson(url: String, body: String, headers: Map<String, String> = emptyMap()): HttpResult {
        val builder = Request.Builder().url(url).post(body.toRequestBody(jsonMedia))
        headers.forEach { (k, v) -> builder.header(k, v) }
        return execute(builder.build())
    }

    private suspend fun execute(request: Request): HttpResult = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = response.use { HttpResult(it.code, it.body?.string().orEmpty()) }
                    if (cont.isActive) cont.resume(result)
                }
            })
        }
    }
}

/** Lenient JSON config used for all model / API decoding. */
val AppJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = true
}
