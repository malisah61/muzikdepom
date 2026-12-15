package com.mehmetalisahin.muzikdepom.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class Settings(context: Context) {

    private val store = context.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)

    private val key = MutableStateFlow(store.getString(YOUTUBE_KEY, "").orEmpty())

    /** Kullanıcının kendi YouTube Data API anahtarı. Yalnızca telefonda durur, isteğe bağlıdır. */
    val youtubeKey: StateFlow<String> = key.asStateFlow()

    fun setYoutubeKey(value: String) {
        key.value = value.trim()
        store.edit { putString(YOUTUBE_KEY, key.value) }
    }

    /** "YouTube ekran açıkken çalar" açıklaması bir kez gösterilir. */
    var youtubeNoticeSeen: Boolean
        get() = store.getBoolean(YOUTUBE_NOTICE, false)
        set(value) = store.edit { putBoolean(YOUTUBE_NOTICE, value) }

    private companion object {
        const val YOUTUBE_KEY = "youtube_anahtari"
        const val YOUTUBE_NOTICE = "youtube_notu_goruldu"
    }
}
