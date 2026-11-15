package com.urosvesic.montra.receiptprocessor.receipt.model

/** Currencies with an NBS middle rate, plus RSD. Must match montra-api's list. */
object Currency {
    const val DEFAULT = "RSD"

    val SUPPORTED: Set<String> = setOf(
        "RSD", "EUR", "USD", "CHF", "GBP", "HUF", "BAM", "MKD", "RON", "CZK", "PLN", "DKK",
        "NOK", "SEK", "TRY", "RUB", "BYN", "AED", "AUD", "CAD", "CNY", "INR", "JPY", "KWD",
    )

    /** Uppercased code if supported, otherwise RSD. */
    fun normalize(code: String?): String =
        code?.trim()?.uppercase()?.takeIf { it in SUPPORTED } ?: DEFAULT
}
