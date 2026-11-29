package com.uaybalam.gaia.ui.common

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.uaybalam.gaia.R
import com.uaybalam.gaia.core.settings.AppLanguage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Dates the way the app's language writes them, in the device's time zone: "Oct 24, 09:12", "24 oct, 09:12", "10月24日 09:12". Times
 * are 24-hour, as the sun's are. [wordsTag] is `language_tag`, so the dates always match the words around them.
 */
class Dates(wordsTag: String) {
    private val locale = AppLanguage.locale(wordsTag, Locale.getDefault())
    private val day = formatter(DAY)
    private val dayTime = formatter(DAY_TIME)
    private val full = formatter(FULL)

    /** "Oct 24". */
    fun day(atMs: Long): String = day.format(zoned(atMs))

    /** "Oct 24, 09:12". */
    fun dayTime(atMs: Long): String = dayTime.format(zoned(atMs))

    /** "Oct 24, 2026". */
    fun full(atMs: Long): String = full.format(zoned(atMs))

    /** The Sun panel's date, in the locale's medium style. */
    fun medium(date: LocalDate): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

    private fun formatter(skeleton: String) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

    private fun zoned(atMs: Long) = Instant.ofEpochMilli(atMs).atZone(ZoneId.systemDefault())

    private companion object {
        const val DAY = "MMMd"
        const val DAY_TIME = "MMMdHHmm"
        const val FULL = "yMMMd"
    }
}

@Composable
fun rememberDates(): Dates {
    val tag = stringResource(R.string.language_tag)
    return remember(tag) { Dates(tag) }
}
