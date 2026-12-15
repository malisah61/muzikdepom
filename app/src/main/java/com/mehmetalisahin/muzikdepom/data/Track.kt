package com.mehmetalisahin.muzikdepom.data

import kotlinx.serialization.Serializable

/**
 * Parçanın geldiği yer.
 *
 * [background] false ise parça yalnızca ekrandayken, kaynağın kendi oynatıcısıyla çalar.
 * YouTube'un kuralları sesi ayırmayı ve arka planda çalmayı yasakladığı için öyle işaretli.
 */
@Serializable
enum class Source(val label: String, val background: Boolean) {
    AUDIUS("Audius", true),
    JAMENDO("Jamendo", true),
    ARCHIVE("Internet Archive", true),
    RADIO("Canlı radyo", true),
    YOUTUBE("YouTube", false),
    LINK("Bağlantı", true),
}

@Serializable
data class Track(
    /** Kaynak önekiyle birlikte tekil kimlik, ör. "audius:D7KyD". */
    val id: String,
    val source: Source,
    val title: String,
    val artist: String = "",
    val artwork: String? = null,
    /** Akış adresi. YouTube parçalarında 11 karakterlik video kimliği. */
    val stream: String = "",
    val durationMs: Long = 0L,
    /** Parçanın kaynak sitedeki sayfası. */
    val page: String? = null,
    val album: String? = null,
    /** Yayın HLS listesi (m3u8) mi? Adresten anlaşılmadığında oynatıcıya söylemek gerekir. */
    val hls: Boolean = false,
    /** [artwork] açılmazsa sırayla denenecek adresler. */
    val spareArtwork: List<String> = emptyList(),
    /** Yalnızca radyolarda: istasyonun girdiği türler ([RadioGenre] adları). */
    val genres: List<String> = emptyList(),
) {
    val isLive: Boolean get() = source == Source.RADIO
    val isYouTube: Boolean get() = source == Source.YOUTUBE
}

/** Açılınca içinden parçalar çıkan kayıt: albüm, hazır liste, arşiv kaydı. */
@Serializable
data class Album(
    val id: String,
    val source: Source,
    val title: String,
    val artist: String = "",
    val artwork: String? = null,
    val trackCount: Int = 0,
    val spareArtwork: List<String> = emptyList(),
)

/** Listede adı geçen ama çalınacak yeri henüz bulunmamış şarkı. */
@Serializable
data class ChartSong(
    val rank: Int,
    val title: String,
    val artist: String,
    val artwork: String? = null,
) {
    val query: String get() = "$artist $title"
}
