package com.mobileshop.manager.domain

/** Turns the text read from a box barcode into an IMEI. Pure logic so it is unit tested. It never guesses between candidates. */
object ImeiScan {
    private val DIGITS = Regex("\\d+")

    /**
     * 1. A separate 15-digit number in the text: the first that passes the check digit, else the first one (the form then
     *    shows its normal check-digit warning).
     * 2. Otherwise a number split by spaces or dashes ("490154 203237 518"), joined, if it is exactly 15 digits.
     * Anything else (too short, too long, a web address) is not an IMEI and returns null.
     */
    fun extract(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val exact = DIGITS.findAll(raw).map { it.value }.filter { it.length == Imei.LENGTH }.toList()
        if (exact.isNotEmpty()) return exact.firstOrNull { Imei.passesChecksum(it) } ?: exact.first()

        // groups of digits separated only by spaces/dashes, e.g. "IMEI: 490154 203237 518"
        val grouped = Regex("\\d+(?:[ -]\\d+)+").findAll(raw).map { it.value.filter { c -> c.isDigit() } }
            .filter { it.length == Imei.LENGTH }.toList()
        if (grouped.isNotEmpty()) return grouped.firstOrNull { Imei.passesChecksum(it) } ?: grouped.first()
        return null
    }
}
