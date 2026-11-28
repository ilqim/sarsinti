package com.ilkimeren.sarsinti.util

import java.util.Locale

/**
 * Filtre panelindeki il araması. Saf Kotlin, birim testli.
 *
 * Büyük/küçük harf ve Türkçe karakterler fark etmez: "mugla", "MUĞLA" ve "muğ" hepsi Muğla'yı bulur.
 */
object ProvinceSearch {

    private val TURKISH: Locale = Locale.forLanguageTag("tr")

    /** [query] boşsa liste olduğu gibi döner; değilse sırası korunarak süzülür. Başı eşleşenler önce gelir. */
    fun filter(provinces: List<String>, query: String): List<String> {
        val needle = normalize(query)
        if (needle.isEmpty()) return provinces
        val (prefix, other) = provinces
            .filter { normalize(it).contains(needle) }
            .partition { normalize(it).startsWith(needle) }
        return prefix + other
    }

    /** Türkçe küçük harfe çevirip şapkasız/noktasız Latin karşılığına indirger: "Şanlıurfa" → "sanliurfa". */
    fun normalize(text: String): String =
        text.trim().lowercase(TURKISH)
            .replace('ç', 'c')
            .replace('ğ', 'g')
            .replace('ı', 'i')
            .replace('ö', 'o')
            .replace('ş', 's')
            .replace('ü', 'u')
            .replace('â', 'a')
            .replace('î', 'i')
            .replace('û', 'u')
}
