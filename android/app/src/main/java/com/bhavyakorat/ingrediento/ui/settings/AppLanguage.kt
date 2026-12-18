package com.bhavyakorat.ingrediento.ui.settings

/*
 * AppLanguage: the languages the app's text is translated into.
 *
 * How the language switch works (no magic, just Android folders):
 *   res/values/strings.xml      English (the default, always complete)
 *   res/values-hi/strings.xml   Hindi   (same names, Hindi text)
 *   res/values-gu/strings.xml   Gujarati
 * When the app's language is "hi", Android reads every stringResource(...) from values-hi.
 * A word missing there falls back to English automatically.
 *
 * Picking a language calls AppCompatDelegate.setApplicationLocales(...). Android then
 * rebuilds the screen in the new language (you stay on the same screen, your picks stay)
 * and REMEMBERS the choice, even after the app is closed. So we don't save it ourselves.
 *
 * To add a language later (e.g. Marathi "mr"): add a values-mr/strings.xml, a line in
 * res/xml/locales_config.xml, and a line here.
 */

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.bhavyakorat.ingrediento.R

enum class AppLanguage(
    /** The standard language code ("hi" = Hindi). Also the values-XX folder name. */
    val tag: String,
    /** The language's name in its OWN script, so people can find it whatever the app's language. */
    val nativeName: String,
    /** The name in the app's current language ("Hindi" / "हिंदी" / "હિન્દી"). */
    @StringRes val nameRes: Int,
) {
    ENGLISH("en", "English", R.string.language_english),
    HINDI("hi", "हिंदी", R.string.language_hindi),
    GUJARATI("gu", "ગુજરાતી", R.string.language_gujarati);

    companion object {
        /**
         * "hi", "hi-IN" -> HINDI. Anything we don't have ("fr", null) -> ENGLISH, because that's
         * what the app shows for a language it isn't translated into.
         */
        fun fromTag(tag: String?): AppLanguage {
            val code = tag?.substringBefore('-')?.substringBefore('_')?.lowercase() ?: return ENGLISH
            return entries.firstOrNull { it.tag == code } ?: ENGLISH
        }

        /** Switch the whole app to [language]. Must be called from the main thread (a tap is). */
        fun apply(language: AppLanguage) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
        }
    }
}
