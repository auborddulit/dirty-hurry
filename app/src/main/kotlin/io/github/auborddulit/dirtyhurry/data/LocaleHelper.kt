// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Applique la langue choisie dans les réglages ; sinon l'app suit la langue du téléphone. */
object LocaleHelper {
    fun wrap(base: Context): Context {
        val locale = when (Store.languageOf(base)) {
            LanguageChoice.FRENCH -> Locale.FRENCH
            LanguageChoice.ENGLISH -> Locale.ENGLISH
            LanguageChoice.SYSTEM -> return base
        }
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }

    /** « fr » ou « en », pour demander au serveur des noms dans la bonne langue. */
    fun languageTag(context: Context): String {
        val language = wrap(context).resources.configuration.locales[0].language
        return if (language == "fr") "fr" else "en"
    }
}
