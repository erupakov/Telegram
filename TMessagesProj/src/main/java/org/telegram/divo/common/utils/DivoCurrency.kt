package org.telegram.divo.common.utils

/** Валюта ставки за работу: код ISO 4217 уходит на бэк, символ показываем рядом с суммой. */
object DivoCurrencies {
    const val DEFAULT_CODE = "USD"

    /** Запасной список до загрузки справочника /dictionary/currencies или при ошибке. */
    val fallbackCodes = listOf("USD", "EUR", "JPY", "GBP", "MXN", "BRL")

    private val symbols = mapOf(
        "USD" to "$",
        "EUR" to "€",
        "JPY" to "¥",
        "GBP" to "£",
        "MXN" to "MX$",
        "BRL" to "R$",
        "RUB" to "₽",
        "CNY" to "¥",
        "INR" to "₹",
        "KRW" to "₩",
        "TRY" to "₺",
        "PLN" to "zł",
        "CAD" to "CA$",
        "AUD" to "A$",
    )

    /** nil/пустой/неизвестный код трактуем как есть; пустой (старые события) — USD. */
    fun normalize(code: String?): String {
        val normalized = code?.trim()?.uppercase().orEmpty()
        return if (normalized.isEmpty()) DEFAULT_CODE else normalized
    }

    /** Для валют без известного символа показываем код ISO 4217. */
    fun symbolOf(code: String?): String {
        val normalized = normalize(code)
        return symbols[normalized] ?: normalized
    }
}
