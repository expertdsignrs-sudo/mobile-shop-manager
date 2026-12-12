package com.mobileshop.manager.domain

import com.mobileshop.manager.util.Fmt
import java.net.URLEncoder

/**
 * Udhaar reminders sent over WhatsApp. Pure logic: it builds the phone number and the text, and the
 * screen opens the link. Nothing is sent by the app itself; the shopkeeper always presses Send in WhatsApp.
 */
object Reminder {
    enum class Language(val label: String) { ROMAN_URDU("Roman Urdu"), ENGLISH("English") }

    /**
     * The number in the form wa.me needs (country code, digits only), or null when it cannot be one.
     * Pakistani numbers written as 03xx..., 3xx..., 0092... or +92... are all understood.
     */
    fun whatsappNumber(raw: String, countryCode: String = "92"): String? {
        var d = raw.filter { it.isDigit() }
        if (d.startsWith("00")) d = d.drop(2)
        return when {
            d.startsWith("0") && d.length in 10..11 -> countryCode + d.drop(1)
            d.length == 10 && d.startsWith("3") -> countryCode + d
            d.length in 11..15 && !d.startsWith("0") -> d
            else -> null
        }
    }

    /** The reminder text. [owed] is whole rupees and must be above zero for a reminder to make sense. */
    fun message(shop: String, customer: String, owed: Long, language: Language = Language.ROMAN_URDU): String {
        val who = customer.trim().ifEmpty { if (language == Language.ENGLISH) "there" else "janab" }
        val from = shop.trim()
        val amount = Fmt.money(owed)
        return when (language) {
            Language.ROMAN_URDU ->
                "Assalam o Alaikum $who, " + (if (from.isEmpty()) "hamari dukaan" else from) +
                    " ki taraf se yaad-dahani: aap ka $amount baqi hai. Meharbani farma kar jald ada kar dein. Shukriya."
            Language.ENGLISH ->
                "Hello $who, a friendly reminder from " + (if (from.isEmpty()) "our shop" else from) +
                    ": $amount is pending on your account. Please pay when you can. Thank you."
        }
    }

    /** The link that opens WhatsApp with the text already typed in. */
    fun link(number: String, text: String): String =
        "https://wa.me/$number?text=" + URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}
