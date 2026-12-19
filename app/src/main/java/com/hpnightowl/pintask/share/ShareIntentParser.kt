package com.hpnightowl.pintask.share

import android.content.Intent

/**
 * Turns the extras of an incoming share or text-selection intent into draft task text.
 *
 * Takes plain values rather than an [Intent] so it runs in JVM unit tests. Everything here comes
 * from another app and is treated as untrusted: only text is read, nothing is forwarded or
 * launched, and streams, nested intents and URI grants are never looked at.
 */
object ShareIntentParser {
    const val MAX_LENGTH = 500

    private const val SEPARATOR = " — "
    private val whitespace = Regex("\\s+")
    private val controlChars = Regex("\\p{Cntrl}")

    fun parse(action: String?, text: CharSequence?, subject: CharSequence?, processText: CharSequence?): String? {
        val raw = when (action) {
            Intent.ACTION_PROCESS_TEXT -> clean(processText)
            Intent.ACTION_SEND -> joinSubject(clean(subject), clean(text))
            else -> null
        }
        return raw?.let(::cap)?.takeIf { it.isNotEmpty() }
    }

    /**
     * Browsers send the page title as the subject and the URL as the text. Many other apps
     * repeat the subject inside the text, so it is only prepended when it adds something.
     */
    private fun joinSubject(subject: String?, text: String?): String? = when {
        text == null -> subject
        subject == null -> text
        text.contains(subject, ignoreCase = true) -> text
        else -> subject + SEPARATOR + text
    }

    // Task text is shown on one line in the notification, so newlines and tabs collapse too.
    private fun clean(value: CharSequence?): String? = value?.toString()
        ?.replace(controlChars, " ")
        ?.replace(whitespace, " ")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    private fun cap(value: String): String {
        if (value.length <= MAX_LENGTH) return value
        var end = MAX_LENGTH
        // Never cut an emoji or other surrogate pair in half.
        if (Character.isHighSurrogate(value[end - 1])) end--
        return value.substring(0, end).trimEnd()
    }
}
