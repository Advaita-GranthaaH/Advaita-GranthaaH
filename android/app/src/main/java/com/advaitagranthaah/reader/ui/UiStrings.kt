package com.advaitagranthaah.reader.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.advaitagranthaah.reader.data.OrientationLock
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

/** "Off / 3s / 5s" label for the auto-hide chrome setting. */
fun autoHideLabel(lang: UiLanguage, seconds: Int): String = when (seconds) {
    3 -> t(lang, "३ सेकण्ड्", "3 s")
    5 -> t(lang, "५ सेकण्ड्", "5 s")
    else -> t(lang, "न", "Off")
}

fun orientationLabel(lang: UiLanguage, mode: OrientationLock): String = when (mode) {
    OrientationLock.AUTO -> t(lang, "स्वतः", "Auto")
    OrientationLock.PORTRAIT -> t(lang, "उर्ध्वम्", "Portrait")
    OrientationLock.LANDSCAPE -> t(lang, "तिर्यक्", "Landscape")
}

/** Devanagari numerals in the Sanskrit interface, Arabic numerals in English. */
fun localizedDigits(lang: UiLanguage, number: Int): String =
    if (lang == UiLanguage.EN) number.toString() else toDevanagariDigits(number)
