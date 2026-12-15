package com.mehmetalisahin.muzikdepom.data

import java.util.Locale

/**
 * Türk radyolarının müzik türleri.
 *
 * Rehberdeki etiketler eksik ve dağınık olduğu için istasyonun adına ve etiketlerine birlikte bakılır.
 * Bir istasyon birden çok türe girebilir.
 */
enum class RadioGenre(val label: String, pattern: String) {
    POP(
        "Türkçe pop",
        "turkce pop|turkish pop|power ?turk|kral ?(fm|pop|turk)|genc kral|super ?fm|joy ?turk|slow ?turk|fenomen turk|kiss turk|" +
            "mydonose turk|number ?(one|1) turk|no ?1 turk|radyo turkuvaz|show radyo|best fm|alem fm|radyo viva|radyo d\\b|trt fm|" +
            "radyo 7\\b(?! (turku|slow))|pop 90|istanbul fm|mega ?fm|hey radyo|aska? fm|radyo 35",
    ),
    ARABESK("Arabesk", "arabesk|arabesque|damar|efkar|fantezi|\\baci fm|baba radyo|istanbul'?un sesi|gulum"),
    TURKU("Türkü", "turku(?!v?az)|turkish folk|turk halk|halk muzi|\\bthm\\b|baglama|\\bozan|asik(lar)?\\b|deyis|turkiyem fm|radyo siran|turkuaz anadolu|cem radyo|pir yolu|yon radyo|halkin sesi|tempo fm|tempo radyo"),
    SANAT("Sanat müziği", "nagme|sanat muzi|\\bmusiki|alaturka|\\bfasil|\\btsm\\b|meyhane|turk sanat"),
    SLOW("Slow", "slow|kalp fm|romantik|duygusal|love songs|ballads|akustik|acustic|\\bask fm"),
    NOSTALGIA("90’lar ve nostalji", "90'? ?lar|pop 90|nostalj|nostalgic|45 ?'?lik|altin sarki|70'? ?ler|80'? ?ler|efsane 4"),
    RAP("Rap ve rock", "\\brap\\b|hip ?-?hop|\\brock\\b|radyo eksen|metal|trap"),
    BLACK_SEA("Karadeniz", "karadeniz|horon|kemence|\\blaz|trabzon|\\brize|giresun|\\bordu\\b|artvin|samsun"),
    DANCE("Oyun havası", "oyun hav|ankara hava|ankarali|seymen|ege hava|roman hava|halay|dugun|9/8|kolbasti|zeybek|angara"),
    HYMN("İlahi", "ilahi|islam|kur'? ?-?an\\b|quran|\\bdini\\b|religio|diyanet|semerkand|lalegul|akra ?fm|gozyasi|ribat|moral fm|erkam|nur fm|huzur"),
    KURDISH("Kürtçe", "kurd|kurtce|havin|rojava|mezopotam|govend|azadi|zazaki|dersim"),
    NEWS("Haber ve spor", "haber|\\bnews\\b|\\bspor\\b|\\bsport|sputnik|ntv|\\bnt?r ?1"),
    ;

    private val regex = Regex(pattern)

    companion object {
        /** Ana sayfada müzik türleri görünür; haber ve spor yalnızca radyolar sayfasında. */
        val music: List<RadioGenre> = entries - NEWS

        fun of(name: String, tags: String): List<RadioGenre> {
            val text = fold("$name | $tags")
            val found = entries.filter { it.regex.containsMatchIn(text) }
            // Haber radyoları etiketlerine "pop, rock" da yazabiliyor; müzik türlerini kirletmesinler.
            return if (NEWS in found) listOf(NEWS) else found
        }

        /** "Türkü Radyo ŞİRAN" → "turku radyo siran" */
        fun fold(text: String): String = text.lowercase(Locale.forLanguageTag("tr"))
            .map { FOLD[it] ?: it }
            .joinToString("")
            .replace("̇", "")
            .replace('’', '\'')

        private val FOLD = mapOf(
            'ı' to 'i', 'ş' to 's', 'ğ' to 'g', 'ü' to 'u', 'ö' to 'o', 'ç' to 'c', 'â' to 'a', 'î' to 'i', 'û' to 'u', 'ê' to 'e',
        )
    }
}
