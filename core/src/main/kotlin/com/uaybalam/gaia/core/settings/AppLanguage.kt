package com.uaybalam.gaia.core.settings

import java.util.Locale

/**
 * Settings' Language: the system's, or one the app has words in. [tag] is the BCP 47 tag the platform's per-app language takes;
 * none is the system's. Chinese is Simplified. Pure.
 */
enum class AppLanguage(val tag: String, val key: String) {
    SYSTEM("", "system"),
    ENGLISH("en", "en"),
    SPANISH("es", "es"),
    CHINESE("zh-Hans", "zh"),
    ;

    companion object {
        /** The choice behind the platform's list of tags ("es", "zh-Hans-CN,en-US"): its first language, or the system's. */
        fun ofTags(tags: String): AppLanguage {
            val first = Locale.forLanguageTag(tags.substringBefore(',').trim()).language
            return entries.firstOrNull { it != SYSTEM && Locale.forLanguageTag(it.tag).language == first } ?: SYSTEM
        }

        fun ofKey(key: String?): AppLanguage? = entries.firstOrNull { it.key == key }

        /**
         * The locale for dates beside words in [wordsTag]: the device's own when it speaks that language, so its region's habits
         * hold ("es-MX"), otherwise the words'. A device in a language the app has no words in shows English dates too.
         */
        fun locale(wordsTag: String, device: Locale): Locale {
            val words = Locale.forLanguageTag(wordsTag)
            return if (device.language == words.language) device else words
        }
    }
}
