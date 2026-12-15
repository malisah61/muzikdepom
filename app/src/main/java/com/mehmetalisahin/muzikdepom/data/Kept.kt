package com.mehmetalisahin.muzikdepom.data

import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer

/** Ana sayfa raflarının son iyi hâli. Kaynak o an yanıt vermezse ya da internet yoksa raf bununla açılır. */
class Kept(private val folder: File) {

    suspend fun <T> list(name: String, item: KSerializer<T>, fetch: suspend () -> List<T>): List<T> {
        val file = File(folder, "$name.json")
        val format = ListSerializer(item)
        try {
            val fresh = fetch()
            if (fresh.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        folder.mkdirs()
                        file.writeText(DepoJson.encodeToString(format, fresh))
                    }
                }
            }
            return fresh
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val last = withContext(Dispatchers.IO) {
                runCatching { DepoJson.decodeFromString(format, file.readText()) }.getOrNull()
            }
            return last?.takeIf { it.isNotEmpty() } ?: throw e
        }
    }
}
