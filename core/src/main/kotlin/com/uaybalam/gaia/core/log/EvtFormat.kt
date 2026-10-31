package com.uaybalam.gaia.core.log

import java.util.Locale

/**
 * Formats acceptance events as `EVT <name> key=value ...` (TECH-02).
 *
 * Numbers use [Locale.US]: floats and doubles get 2 decimals, and a value that rounds to zero has no sign.
 * Enums render as their names. Null renders as `-`. Strings that are empty or contain whitespace or a quote are quoted.
 */
object EvtFormat {
    fun format(name: String, vararg kv: Pair<String, Any?>): String {
        val line = StringBuilder("EVT ").append(name)
        for ((key, value) in kv) {
            line.append(' ').append(key).append('=').append(render(value))
        }
        return line.toString()
    }

    private fun render(value: Any?): String = when (value) {
        null -> "-"
        is Float, is Double -> decimals(value)
        is Enum<*> -> value.name
        else -> quoteIfNeeded(value.toString())
    }

    /** A rounded number; one that rounds to zero prints without a sign ("-0.00" from a tiny negative is "0.00"). */
    private fun decimals(value: Any): String {
        val text = String.format(Locale.US, "%.2f", value)
        return if (text.startsWith('-') && text.all { it == '-' || it == '0' || it == '.' }) text.substring(1) else text
    }

    private fun quoteIfNeeded(text: String): String =
        if (text.isEmpty() || text.any { it.isWhitespace() || it == '"' }) {
            "\"" + text.replace("\"", "\\\"") + "\""
        } else {
            text
        }
}
