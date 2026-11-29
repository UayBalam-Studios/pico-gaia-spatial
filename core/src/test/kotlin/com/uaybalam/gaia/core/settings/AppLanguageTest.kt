package com.uaybalam.gaia.core.settings

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {
    @Test
    fun `the platform's tags give the choice`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.ofTags(""))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.ofTags("en"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.ofTags("es-MX,en-US"))
        assertEquals(AppLanguage.CHINESE, AppLanguage.ofTags("zh-Hans"))
        assertEquals(AppLanguage.CHINESE, AppLanguage.ofTags("zh-CN"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.ofTags("fr-FR"))
    }

    @Test
    fun `every choice's tag and key read back as it`() {
        for (language in AppLanguage.entries) {
            assertEquals(language, AppLanguage.ofTags(language.tag))
            assertEquals(language, AppLanguage.ofKey(language.key))
        }
        assertNull(AppLanguage.ofKey("fr"))
        assertNull(AppLanguage.ofKey(null))
    }

    @Test
    fun `dates follow the words, with the device's region when it speaks them`() {
        assertEquals(Locale.forLanguageTag("es-MX"), AppLanguage.locale("es", Locale.forLanguageTag("es-MX")))
        assertEquals(Locale.forLanguageTag("zh-Hans"), AppLanguage.locale("zh-Hans", Locale.forLanguageTag("es-MX")))
        assertEquals(Locale.ENGLISH, AppLanguage.locale("en", Locale.FRANCE))
        assertEquals(Locale.UK, AppLanguage.locale("en", Locale.UK))
    }
}
