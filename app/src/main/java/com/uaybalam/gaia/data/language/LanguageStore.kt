package com.uaybalam.gaia.data.language

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import com.uaybalam.gaia.core.settings.AppLanguage
import java.util.Locale

/** The app's language, which the platform keeps. Its calls cross to the system, so they run off Main. */
interface LanguageStore {
    /** The user's choice, or null when this device can't hold one: Settings then has no Language. */
    fun load(): AppLanguage?

    fun save(language: AppLanguage)

    /** The country of the device's own locale, whatever language the app is in (D-20, D-21). */
    fun systemCountry(): String
}

/**
 * Android's per-app language ([LocaleManager], API 33): the system keeps it, the system's own per-app language setting shows the
 * same choice (`res/xml/locales_config.xml`), and no permission is needed. A change relaunches the app's activities.
 */
class SystemLanguageStore(private val context: Context) : LanguageStore {
    private val manager: LocaleManager? by lazy { context.getSystemService(LocaleManager::class.java) }

    override fun load(): AppLanguage? = manager?.let { AppLanguage.ofTags(it.applicationLocales.toLanguageTags()) }

    override fun save(language: AppLanguage) {
        manager?.applicationLocales = LocaleList.forLanguageTags(language.tag)
    }

    override fun systemCountry(): String {
        val locales = manager?.systemLocales
        return if (locales == null || locales.isEmpty) Locale.getDefault().country else locales[0].country
    }
}
