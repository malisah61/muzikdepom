package com.mehmetalisahin.muzikdepom.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal val DepoJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/** Dış kaynakların yanıtları eksik veya beklenmedik gelebilir; bu yardımcılar hata fırlatmadan null döner. */
internal fun JsonElement?.at(key: String): JsonElement? = (this as? JsonObject)?.get(key)

internal fun JsonElement?.list(key: String): List<JsonElement> = (at(key) as? JsonArray) ?: emptyList()

internal fun JsonElement?.text(key: String): String? {
    val raw = when (val value = at(key)) {
        is JsonPrimitive -> value.contentOrNull
        is JsonArray -> (value.firstOrNull() as? JsonPrimitive)?.contentOrNull
        else -> null
    }
    return raw?.trim()?.takeIf { it.isNotEmpty() }
}

internal fun JsonElement?.number(key: String): Double? = text(key)?.toDoubleOrNull()

internal fun JsonElement?.flag(key: String): Boolean? = when (text(key)?.lowercase()) {
    "true", "1" -> true
    "false", "0" -> false
    else -> null
}

private val entities = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
)

/** "Kuzu Kuzu &amp; Şımarık &#39;97" gibi başlıkları düz metne çevirir. */
internal fun String.plain(): String =
    Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);").replace(this) { match ->
        val code = match.groupValues[1]
        when {
            code.startsWith("#x") || code.startsWith("#X") ->
                code.drop(2).toIntOrNull(16)?.let { String(Character.toChars(it)) }
            code.startsWith("#") -> code.drop(1).toIntOrNull()?.let { String(Character.toChars(it)) }
            else -> entities[code.lowercase()]
        } ?: match.value
    }.trim()
