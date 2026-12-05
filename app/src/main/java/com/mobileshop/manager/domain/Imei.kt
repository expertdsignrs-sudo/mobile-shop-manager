package com.mobileshop.manager.domain

/** IMEI helpers. An IMEI is 15 digits; the last digit is a Luhn check digit. */
object Imei {
    const val LENGTH = 15

    /** Strips spaces and dashes that people type or paste between digit groups. */
    fun normalize(raw: String): String = raw.filter { it != ' ' && it != '-' }

    fun isWellFormed(imei: String): Boolean = imei.length == LENGTH && imei.all { it in '0'..'9' }

    fun passesChecksum(imei: String): Boolean {
        if (!isWellFormed(imei)) return false
        var sum = 0
        for (i in imei.indices) {
            var digit = imei[imei.length - 1 - i] - '0'
            if (i % 2 == 1) {
                digit *= 2
                if (digit > 9) digit -= 9
            }
            sum += digit
        }
        return sum % 10 == 0
    }

    /**
     * A soft warning (not an error) for a complete 15-digit number whose check digit is wrong,
     * which usually means a mistyped digit. Returns null when nothing looks wrong.
     */
    fun checksumWarning(raw: String): String? {
        val n = normalize(raw.trim())
        return if (isWellFormed(n) && !passesChecksum(n)) {
            "Check digit does not match - please re-check (you can still save)"
        } else {
            null
        }
    }
}
