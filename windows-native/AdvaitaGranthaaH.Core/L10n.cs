using System.Globalization;

namespace AdvaitaGranthaaH.Core;

public enum UiLanguage
{
    Sa,
    En
}

/// <summary>
/// Process-wide chrome language. Scripture text (titles, authors, moola, bhashya,
/// teeka) is always Devanagari; only interface strings and chrome numbers switch.
/// </summary>
public static class L
{
    public static UiLanguage Current { get; private set; } = UiLanguage.Sa;

    public static bool IsEnglish => Current == UiLanguage.En;

    /// <summary>Raised after a user-initiated language switch so every open window can rebuild.</summary>
    public static event Action? Changed;

    public static UiLanguage FromPref(string? value) => value == "en" ? UiLanguage.En : UiLanguage.Sa;

    public static string PrefValue(UiLanguage language) => language == UiLanguage.En ? "en" : "sa";

    public static void Set(UiLanguage language) => Current = language;

    public static string T(string sa, string en) => IsEnglish ? en : sa;

    public static string Num(int value) =>
        IsEnglish ? value.ToString(CultureInfo.InvariantCulture) : SanskritFormat.ToDevaNum(value);

    public static string Num(string value) => IsEnglish ? value : SanskritFormat.ToDevaNum(value);

    public static void NotifyChanged() => Changed?.Invoke();
}
