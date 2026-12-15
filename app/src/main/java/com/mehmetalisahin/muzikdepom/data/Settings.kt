package com.mehmetalisahin.muzikdepom.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** YouTube parçalarının çalacağı yer. Arka planda çalma yalnızca YouTube'un kendi uygulamalarında, Premium ile olur. */
enum class YouTubePlace(val label: String, val hint: String, val packageName: String?) {
    MUSIC("YouTube Music’te", "Premium’la arka planda ve ekran kapalıyken de çalar.", "com.google.android.apps.youtube.music"),
    YOUTUBE("YouTube uygulamasında", "Premium’la arka planda ve ekran kapalıyken de çalar.", "com.google.android.youtube"),
    HERE("Müzik Depom’un içinde", "Ekran açıkken ya da küçük pencerede çalar.", null),
}

class Settings(context: Context) {

    private val store = context.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)

    private val key = MutableStateFlow(store.getString(YOUTUBE_KEY, "").orEmpty())

    /** Kullanıcının kendi YouTube Data API anahtarı. Yalnızca telefonda durur, isteğe bağlıdır. */
    val youtubeKey: StateFlow<String> = key.asStateFlow()

    fun setYoutubeKey(value: String) {
        key.value = value.trim()
        store.edit { putString(YOUTUBE_KEY, key.value) }
    }

    private val place = MutableStateFlow(YouTubePlace.entries.find { it.name == store.getString(YOUTUBE_PLACE, null) })

    /** null: henüz sorulmadı; ilk YouTube parçasında sorulur. */
    val youtubePlace: StateFlow<YouTubePlace?> = place.asStateFlow()

    fun setYoutubePlace(value: YouTubePlace) {
        place.value = value
        store.edit { putString(YOUTUBE_PLACE, value.name) }
    }

    private companion object {
        const val YOUTUBE_KEY = "youtube_anahtari"
        const val YOUTUBE_PLACE = "youtube_nerede"
    }
}
