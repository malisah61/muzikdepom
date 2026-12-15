package com.mehmetalisahin.muzikdepom.data

import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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

    /** Adresteki içeriğin türü, ör. "audio/mpeg". Gövdeyi indirmez. */
    suspend fun contentType(address: String): String =
        send(Request.Builder().url(address).header("Range", "bytes=0-1").build()) { response ->
            if (!response.isSuccessful) throw HttpException(response.code, response.request.url.host)
            response.header("Content-Type").orEmpty().substringBefore(';').trim().lowercase()
        }

    /** Yönlendirmeler izlendikten sonra varılan adres. Sayfanın kendisi indirilmez. */
    suspend fun destination(base: String, vararg params: Pair<String, String?>): String =
        send(Request.Builder().url(address(base, *params)).build()) { it.request.url.toString() }

    private suspend fun text(url: HttpUrl): String =
        send(Request.Builder().url(url).header("Accept", "application/json").build()) { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw HttpException(response.code, url.host, body.take(600))
            body
        }

    private suspend fun <T> send(request: Request, read: (Response) -> T): T = suspendCancellableCoroutine { waiter ->
        val call = client.newCall(request)
        waiter.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (waiter.isActive) waiter.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching { response.use(read) }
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

/**
 * Aynı veriyi veren sunuculardan ilk yanıtı alır. İlki [patience] içinde yanıt vermezse ya da hata verirse beklemeden
 * sıradaki de denenir; hepsi başarısızsa son hata fırlatılır.
 */
internal suspend fun <T> firstWorking(hosts: List<String>, patience: Long = 2_500, request: suspend (String) -> T): T = coroutineScope {
    val answers = Channel<Result<T>>(hosts.size)
    val running = ArrayList<Job>()
    fun ask(host: String) {
        running += launch { answers.send(runCatching { request(host) }) }
    }

    var next = 0
    var pending = 0
    var last: Throwable = IOException("Sunucu bulunamadı")
    while (next < hosts.size || pending > 0) {
        if (next < hosts.size) {
            ask(hosts[next++])
            pending++
        }
        val answer = if (next < hosts.size) withTimeoutOrNull(patience) { answers.receive() } else answers.receive()
        if (answer == null) continue
        pending--
        answer.onSuccess { value ->
            running.forEach { it.cancel() }
            return@coroutineScope value
        }.onFailure { last = it }
    }
    throw last
}
