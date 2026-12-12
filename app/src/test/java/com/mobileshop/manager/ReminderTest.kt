package com.mobileshop.manager

import com.mobileshop.manager.domain.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderTest {
    @Test fun pakistaniFormatsAllBecomeTheSameNumber() {
        val want = "923001234567"
        assertEquals(want, Reminder.whatsappNumber("0300 1234567"))
        assertEquals(want, Reminder.whatsappNumber("0300-1234567"))
        assertEquals(want, Reminder.whatsappNumber("300 1234567"))
        assertEquals(want, Reminder.whatsappNumber("+92 300 1234567"))
        assertEquals(want, Reminder.whatsappNumber("0092-300-1234567"))
        assertEquals(want, Reminder.whatsappNumber("923001234567"))
    }

    @Test fun otherCountriesPassThrough() = assertEquals("971501234567", Reminder.whatsappNumber("+971 50 123 4567"))

    @Test fun badNumbersAreRejected() {
        assertNull(Reminder.whatsappNumber(""))
        assertNull(Reminder.whatsappNumber("   "))
        assertNull(Reminder.whatsappNumber("12345"))
        assertNull(Reminder.whatsappNumber("abc"))
        assertNull(Reminder.whatsappNumber("0300123"))
        assertNull(Reminder.whatsappNumber("1234567890123456"))
    }

    @Test fun romanUrduMessageHasNameShopAndAmount() {
        val m = Reminder.message("Mobile Zone", "Ali", 12500)
        assertTrue(m, m.contains("Ali") && m.contains("Mobile Zone") && m.contains("Rs 12,500"))
        assertTrue(m, m.startsWith("Assalam o Alaikum"))
    }

    @Test fun englishMessage() {
        val m = Reminder.message("Mobile Zone", "Ali", 800, Reminder.Language.ENGLISH)
        assertEquals("Hello Ali, a friendly reminder from Mobile Zone: Rs 800 is pending on your account. Please pay when you can. Thank you.", m)
    }

    @Test fun blankNamesGetAPoliteFallback() {
        assertTrue(Reminder.message("", "", 5).contains("janab") && Reminder.message("", "", 5).contains("hamari dukaan"))
        assertTrue(Reminder.message(" ", " ", 5, Reminder.Language.ENGLISH).contains("our shop"))
    }

    @Test fun linkIsEncodedAndHasNoPlusForSpaces() {
        val l = Reminder.link("923001234567", "Hello Ali & co: Rs 5")
        assertTrue(l, l.startsWith("https://wa.me/923001234567?text="))
        assertTrue(l, !l.contains(" ") && !l.contains("+") && l.contains("%26") && l.contains("%20"))
    }
}
