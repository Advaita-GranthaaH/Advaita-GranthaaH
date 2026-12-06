namespace AdvaitaGranthaaH.Core;

public readonly record struct RgbColor(byte A, byte R, byte G, byte B)
{
    public static RgbColor FromRgb(byte r, byte g, byte b) => new(255, r, g, b);
    public static RgbColor FromRgba(byte r, byte g, byte b, double opacity)
        => new((byte)Math.Clamp(Math.Round(opacity * 255), 0, 255), r, g, b);
}

public sealed record AppPaletteSpec(
    RgbColor Bg,
    RgbColor Card,
    RgbColor Text,
    RgbColor Muted,
    RgbColor Accent,
    RgbColor AccentFill,
    RgbColor AccentSoft,
    RgbColor Border,
    RgbColor BhashyaBg,
    bool IsDark
)
{
    public static AppPaletteSpec Resolve(string mode, double warmth, bool systemIsDark)
    {
        string effective = mode == "system" ? (systemIsDark ? "dark" : "light") : mode;
        double w = Math.Clamp(warmth, 0.0, 1.0);

        switch (effective)
        {
            case "sepia":
                byte Lerp(double a, double b) => (byte)Math.Round(a + (b - a) * w);
                return new AppPaletteSpec(
                    Bg: RgbColor.FromRgb(Lerp(251, 237), Lerp(246, 224), Lerp(236, 200)),
                    Card: RgbColor.FromRgb(Lerp(255, 245), Lerp(253, 235), Lerp(248, 214)),
                    Text: RgbColor.FromRgb(0x26, 0x1c, 0x14),
                    Muted: RgbColor.FromRgb(0x59, 0x46, 0x36),
                    Accent: RgbColor.FromRgb(0x8b, 0x45, 0x13),
                    AccentFill: RgbColor.FromRgb(0x7a, 0x3b, 0x0f),
                    AccentSoft: RgbColor.FromRgba(0x8b, 0x45, 0x13, 0.12),
                    Border: RgbColor.FromRgb(0xdf, 0xd0, 0xb6),
                    BhashyaBg: RgbColor.FromRgba(0x8b, 0x45, 0x13, 0.08),
                    IsDark: false
                );

            case "dark":
                return new AppPaletteSpec(
                    Bg: RgbColor.FromRgb(0x12, 0x12, 0x12),
                    Card: RgbColor.FromRgb(0x1d, 0x1c, 0x1a),
                    Text: RgbColor.FromRgb(0xef, 0xea, 0xe0),
                    Muted: RgbColor.FromRgb(0xc8, 0xbf, 0xb0),
                    Accent: RgbColor.FromRgb(0xea, 0xb6, 0x76),
                    AccentFill: RgbColor.FromRgb(0x8b, 0x4b, 0x16),
                    AccentSoft: RgbColor.FromRgba(0xea, 0xb6, 0x76, 0.15),
                    Border: RgbColor.FromRgb(0x36, 0x32, 0x2d),
                    BhashyaBg: RgbColor.FromRgba(0xea, 0xb6, 0x76, 0.10),
                    IsDark: true
                );

            default: // light
                return new AppPaletteSpec(
                    Bg: RgbColor.FromRgb(0xf7, 0xf6, 0xf2),
                    Card: RgbColor.FromRgb(0xff, 0xff, 0xff),
                    Text: RgbColor.FromRgb(0x1c, 0x19, 0x17),
                    Muted: RgbColor.FromRgb(0x4f, 0x4a, 0x45),
                    Accent: RgbColor.FromRgb(0x7c, 0x3a, 0x12),
                    AccentFill: RgbColor.FromRgb(0x6b, 0x30, 0x0e),
                    AccentSoft: RgbColor.FromRgba(0x7c, 0x3a, 0x12, 0.10),
                    Border: RgbColor.FromRgb(0xe0, 0xdc, 0xd5),
                    BhashyaBg: RgbColor.FromRgba(0x7c, 0x3a, 0x12, 0.07),
                    IsDark: false
                );
        }
    }
}
