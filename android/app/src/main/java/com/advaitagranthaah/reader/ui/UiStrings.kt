package com.advaitagranthaah.reader.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.advaitagranthaah.reader.model.ReadingTheme

/** The two interface languages. Scripture text is always Devanagari. */
enum class UiLanguage {
    SA,
    EN;

    val label: String
        get() = if (this == SA) t(this, "संस्कृतम्", "Sanskrit") else "English"

    val code: String
        get() = if (this == EN) "en" else "sa"
}

val LocalUiLanguage = staticCompositionLocalOf { UiLanguage.SA }

fun t(lang: UiLanguage, sa: String, en: String): String =
    if (lang == UiLanguage.EN) en else sa

fun themeLabel(lang: UiLanguage, theme: ReadingTheme): String = when (theme) {
    ReadingTheme.SYSTEM -> t(lang, "स्वतः", "System")
    ReadingTheme.SEPIA -> t(lang, "पत्रम्", "Sepia")
    ReadingTheme.LIGHT -> t(lang, "शुक्लम्", "Light")
    ReadingTheme.DARK -> t(lang, "रात्रिः", "Dark")
}
