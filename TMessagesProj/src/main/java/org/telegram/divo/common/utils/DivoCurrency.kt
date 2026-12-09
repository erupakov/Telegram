package org.telegram.divo.common.utils

import androidx.annotation.StringRes
import org.telegram.messenger.R

/** Валюта ставки за работу: код ISO 4217 уходит на бэк, символ показываем рядом с суммой. */
data class DivoCurrencyOption(
    val code: String,
    val symbol: String,
    @StringRes val titleRes: Int,
)

object DivoCurrencies {
    const val DEFAULT_CODE = "USD"

    val all = listOf(
        DivoCurrencyOption("USD", "$", R.string.EventCurrencyUsd),
        DivoCurrencyOption("EUR", "€", R.string.EventCurrencyEur),
        DivoCurrencyOption("JPY", "¥", R.string.EventCurrencyJpy),
        DivoCurrencyOption("GBP", "£", R.string.EventCurrencyGbp),
        DivoCurrencyOption("MXN", "MX$", R.string.EventCurrencyMxn),
        DivoCurrencyOption("BRL", "R$", R.string.EventCurrencyBrl),
    )

    /** nil/неизвестный код (старые события) трактуем как USD — исторически так и показывали. */
    fun byCode(code: String?): DivoCurrencyOption =
        all.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: all.first()

    fun symbolOf(code: String?): String = byCode(code).symbol
}