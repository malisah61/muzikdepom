package com.mehmetalisahin.muzikdepom.data

import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

const val USER_AGENT = "MuzikDepom/1.0 (Android; +https://github.com/malisah61/muzikdepom)"
internal const val APP_NAME = "MuzikDepom"

class HttpException(val code: Int, host: String, val body: String = "") : IOException("$host $code yanıtı verdi")

class Http(private val client: OkHttpClient) {

    suspend fun json(base: String, vararg params: Pair<String, String?>): JsonElement {
        val url = address(base, *params)
        val body = try {
            text(url)
        } catch (e: HttpException) {
            // Kaynak anlık tökezlediyse bir kez daha sor.
            if (e.code !in 500..599) throw e
            delay(700)
            text(url)
        }
        return withContext(Dispatchers.Default) { DepoJson.parseToJsonElement(body) }
    }

    private suspend fun text(url: HttpUrl): String = suspendCancellableCoroutine { waiter ->
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val call = client.newCall(request)
        waiter.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (waiter.isActive) waiter.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use {
                        val body = it.body?.string().orEmpty()
                        if (!it.isSuccessful) throw HttpException(it.code, url.host, body.take(600))
                        body
                    }
                }
                if (!waiter.isActive) return
                result.fold({ waiter.resume(it) }, { waiter.resumeWithException(it) })
            }
        })
    }
}

internal fun address(base: String, vararg params: Pair<String, String?>): HttpUrl =
    base.toHttpUrl().newBuilder().apply {
        for ((name, value) in params) if (value != null) addQueryParameter(name, value)
    }.build()

/** Sıradaki sunucuyu dener; hepsi başarısızsa son hatayı fırlatır. */
internal suspend fun <T> firstWorking(hosts: List<String>, request: suspend (String) -> T): T {
    var last: Exception? = null
    for (host in hosts) {
        try {
            return request(host)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            last = e
        }
    }
    throw last ?: IOException("Sunucu bulunamadı")
}
