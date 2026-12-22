package com.claritymind.app.util

import android.content.Context
import android.content.res.Configuration
import com.claritymind.app.data.AppLanguage
import com.claritymind.app.data.SettingsStore
import java.util.Locale

/** Returns a context whose resources use the language selected inside Clarity. */
fun Context.localizedContext(): Context {
    val language = SettingsStore(this).read().language
    if (language == AppLanguage.SYSTEM) return this
    val locale = Locale.forLanguageTag(language.tag)
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(locale)
    configuration.setLayoutDirection(locale)
    return createConfigurationContext(configuration)
}
