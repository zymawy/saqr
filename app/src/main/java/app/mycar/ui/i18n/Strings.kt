package app.mycar.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

enum class Lang { EN, AR }

val LocalLang = staticCompositionLocalOf { Lang.EN }

/**
 * English text is the key, as in the mockup. Arabic comes from [ARABIC].
 * ponytail: a Kotlin map, so the in-app language switch needs no activity restart and the strings
 * are checked by a unit test. Move to string resources if translators need Android tooling.
 */
fun tr(text: String, lang: Lang): String = if (lang == Lang.AR) ARABIC[text] ?: text else text

@Composable
@ReadOnlyComposable
fun t(text: String): String = tr(text, LocalLang.current)

/** Marks a translatable key held in data, so the string test can find it. */
fun k(text: String): String = text

/** Text that comes with its own translation: app names, places, user input. */
data class L10n(val en: String, val ar: String = en) {
    fun get(lang: Lang): String = if (lang == Lang.AR) ar else en
}

val ARABIC: Map<String, String> = ARABIC_SHELL + ARABIC_DASH + ARABIC_SETTINGS + ARABIC_PLAYER
