package com.mehmetalisahin.muzikdepom.data

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer

/** Ana sayfa raflarının son hâli. Uygulama açılır açılmaz bununla dolar; internet yoksa da boş kalmaz. */
class Kept(private val folder: File) {

    class Shelf<T>(val items: List<T>, val ageMs: Long)

    suspend fun <T> read(name: String, item: KSerializer<T>): Shelf<T>? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(folder, "$name.json")
            if (!file.exists()) return@runCatching null
            val items = DepoJson.decodeFromString(ListSerializer(item), file.readText())
            if (items.isEmpty()) null else Shelf(items, System.currentTimeMillis() - file.lastModified())
        }.getOrNull()
    }

    suspend fun <T> write(name: String, item: KSerializer<T>, items: List<T>) {
        if (items.isEmpty()) return
        withContext(Dispatchers.IO) {
            runCatching {
                folder.mkdirs()
                File(folder, "$name.json").writeText(DepoJson.encodeToString(ListSerializer(item), items))
            }
        }
    }
}
