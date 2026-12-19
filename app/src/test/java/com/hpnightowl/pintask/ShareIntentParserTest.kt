package com.hpnightowl.pintask

import android.content.Intent
import com.hpnightowl.pintask.share.ShareIntentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareIntentParserTest {
    private fun send(text: String?, subject: String? = null) =
        ShareIntentParser.parse(Intent.ACTION_SEND, text, subject, null)

    @Test
    fun plainText() {
        assertEquals("Buy milk", send("  Buy milk  "))
    }

    @Test
    fun subjectIsPrependedToUrl() {
        assertEquals(
            "Kotlin docs — https://kotlinlang.org",
            send("https://kotlinlang.org", subject = "Kotlin docs")
        )
    }

    @Test
    fun subjectAlreadyInTextIsNotRepeated() {
        assertEquals(
            "Kotlin docs https://kotlinlang.org",
            send("Kotlin docs\nhttps://kotlinlang.org", subject = "kotlin DOCS")
        )
    }

    @Test
    fun subjectAloneIsUsed() {
        assertEquals("Read later", send(null, subject = "Read later"))
    }

    @Test
    fun whitespaceAndControlCharactersCollapse() {
        assertEquals("a b c", send("a\n\n b\t\u0000c"))
    }

    @Test
    fun processText() {
        assertEquals(
            "call the dentist",
            ShareIntentParser.parse(Intent.ACTION_PROCESS_TEXT, null, null, "call the dentist\n")
        )
    }

    @Test
    fun processTextIgnoresSendExtras() {
        assertNull(ShareIntentParser.parse(Intent.ACTION_PROCESS_TEXT, "text", "subject", null))
    }

    @Test
    fun emptyOrBlankIsNull() {
        assertNull(send(null))
        assertNull(send(""))
        assertNull(send(" \n\t "))
        assertNull(send("   ", subject = "  "))
    }

    @Test
    fun unknownActionIsNull() {
        assertNull(ShareIntentParser.parse(Intent.ACTION_VIEW, "text", null, null))
        assertNull(ShareIntentParser.parse(null, "text", null, null))
    }

    @Test
    fun longTextIsCapped() {
        val result = send("x".repeat(ShareIntentParser.MAX_LENGTH + 100))!!
        assertEquals(ShareIntentParser.MAX_LENGTH, result.length)
    }

    @Test
    fun capDoesNotSplitSurrogatePair() {
        val emoji = "😀"
        val text = "x".repeat(ShareIntentParser.MAX_LENGTH - 1) + emoji
        val result = send(text)!!
        assertEquals(ShareIntentParser.MAX_LENGTH - 1, result.length)
        assertEquals('x', result.last())
    }
}
