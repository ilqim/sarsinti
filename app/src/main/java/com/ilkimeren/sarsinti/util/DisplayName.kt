package com.ilkimeren.sarsinti.util

/**
 * Görünen ad kuralları (10). Aile Çemberi'nde (12) diğer üyelere bu ad gösterilir.
 * Firestore güvenlik kuralındaki uzunluk sınırı ([MAX_LENGTH]) ile aynıdır.
 */
object DisplayName {
    const val MIN_LENGTH = 2
    const val MAX_LENGTH = 30

    enum class Error { TOO_SHORT, TOO_LONG }

    sealed interface Result {
        data class Valid(val name: String) : Result
        data class Invalid(val error: Error) : Result
    }

    /** Baştaki/sondaki boşlukları atar, aradaki boşlukları teke indirir. */
    fun normalize(input: String): String = input.trim().replace(WHITESPACE, " ")

    fun validate(input: String): Result {
        val name = normalize(input)
        return when {
            name.length < MIN_LENGTH -> Result.Invalid(Error.TOO_SHORT)
            name.length > MAX_LENGTH -> Result.Invalid(Error.TOO_LONG)
            else -> Result.Valid(name)
        }
    }

    private val WHITESPACE = Regex("\\s+")
}
