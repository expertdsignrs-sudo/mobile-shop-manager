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

    /**
     * Reminder for an instalment plan. [due] is what must be paid now, [dueDate] the day the oldest unpaid instalment
     * fell (or falls) due, already formatted, [late] true when that day has passed, [left] the whole balance still to pay.
     */
    fun installmentMessage(
        shop: String, customer: String, item: String, due: Long, dueDate: String, late: Boolean, left: Long,
        language: Language = Language.ROMAN_URDU
    ): String {
        val who = customer.trim().ifEmpty { if (language == Language.ENGLISH) "there" else "janab" }
        val from = shop.trim()
        val thing = item.trim()
        return when (language) {
            Language.ROMAN_URDU ->
                "Assalam o Alaikum $who, " + (if (from.isEmpty()) "hamari dukaan" else from) + " ki taraf se yaad-dahani: " +
                    (if (thing.isEmpty()) "" else "$thing ki ") +
                    "qist ${Fmt.money(due)} " + (if (late) "$dueDate ko ada honi thi." else "$dueDate ko ada karni hai.") +
                    " Baqi raqam ${Fmt.money(left)} hai. Meharbani farma kar qist ada kar dein. Shukriya."
            Language.ENGLISH ->
                "Hello $who, a friendly reminder from " + (if (from.isEmpty()) "our shop" else from) + ": " +
                    "your instalment of ${Fmt.money(due)}" + (if (thing.isEmpty()) "" else " for $thing") +
                    (if (late) " was due on $dueDate." else " is due on $dueDate.") +
                    " The balance left is ${Fmt.money(left)}. Please pay when you can. Thank you."
        }
    }

    /** Thank-you note sent after an instalment is received. */
    fun installmentReceipt(
        shop: String, customer: String, item: String, received: Long, receivedDate: String, left: Long,
        language: Language = Language.ROMAN_URDU
    ): String {
        val who = customer.trim().ifEmpty { if (language == Language.ENGLISH) "there" else "janab" }
        val from = shop.trim()
        val thing = item.trim()
        return when (language) {
            Language.ROMAN_URDU ->
                "Assalam o Alaikum $who, " + (if (from.isEmpty()) "hamari dukaan" else from) + " ko " +
                    (if (thing.isEmpty()) "" else "$thing ki ") + "qist ${Fmt.money(received)} $receivedDate ko mil gayi hai. " +
                    (if (left > 0L) "Baqi raqam ${Fmt.money(left)} hai. " else "Aap ki tamam qistein ada ho chuki hain. ") + "Shukriya."
            Language.ENGLISH ->
                "Hello $who, " + (if (from.isEmpty()) "we" else from) + " received your instalment of ${Fmt.money(received)}" +
                    (if (thing.isEmpty()) "" else " for $thing") + " on $receivedDate. " +
                    (if (left > 0L) "The balance left is ${Fmt.money(left)}. " else "All your instalments are now paid. ") + "Thank you."
        }
    }

    /** The link that opens WhatsApp with the text already typed in. */
    fun link(number: String, text: String): String =
        "https://wa.me/$number?text=" + URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}
