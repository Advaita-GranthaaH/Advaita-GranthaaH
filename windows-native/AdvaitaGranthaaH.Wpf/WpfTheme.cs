using System.Windows.Media;
using AdvaitaGranthaaH.Core;
using Microsoft.Win32;

namespace AdvaitaGranthaaH.Wpf;

public sealed class WpfPalette
{
    public required SolidColorBrush Bg { get; init; }
    public required SolidColorBrush Card { get; init; }
    public required SolidColorBrush Text { get; init; }
    public required SolidColorBrush Muted { get; init; }
    public required SolidColorBrush Accent { get; init; }
    public required SolidColorBrush AccentFill { get; init; }
    public required SolidColorBrush AccentSoft { get; init; }
    public required SolidColorBrush Border { get; init; }
    public required SolidColorBrush BhashyaBg { get; init; }
    public required SolidColorBrush AccentBorderSoft { get; init; }
    public bool IsDark { get; init; }

    public static bool IsWindowsDarkTheme()
    {
        try
        {
            using var key = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize");
            if (key?.GetValue("AppsUseLightTheme") is int val)
            {
                return val == 0;
            }
        }
        catch
        {
            // Fallback to light if registry unavailable
        }
        return false;
    }

    public static WpfPalette Resolve(string mode, double warmth)
    {
        var spec = AppPaletteSpec.Resolve(mode, warmth, IsWindowsDarkTheme());
        static SolidColorBrush ToBrush(RgbColor c)
        {
            var b = new SolidColorBrush(Color.FromArgb(c.A, c.R, c.G, c.B));
            b.Freeze();
            return b;
        }

        var accentBorder = new SolidColorBrush(Color.FromArgb(153, spec.Accent.R, spec.Accent.G, spec.Accent.B));
        accentBorder.Freeze();

        return new WpfPalette
        {
            Bg = ToBrush(spec.Bg),
            Card = ToBrush(spec.Card),
            Text = ToBrush(spec.Text),
            Muted = ToBrush(spec.Muted),
            Accent = ToBrush(spec.Accent),
            AccentFill = ToBrush(spec.AccentFill),
            AccentSoft = ToBrush(spec.AccentSoft),
            Border = ToBrush(spec.Border),
            BhashyaBg = ToBrush(spec.BhashyaBg),
            AccentBorderSoft = accentBorder,
            IsDark = spec.IsDark
        };
    }

    public static void ApplyScrollBrushes(WpfPalette pal)
    {
        var app = System.Windows.Application.Current;
        if (app is null) return;

        var muted = pal.Muted.Color;
        var accent = pal.Accent.Color;

        var thumb = new SolidColorBrush(Color.FromArgb(115, muted.R, muted.G, muted.B));
        thumb.Freeze();
        var thumbHover = new SolidColorBrush(Color.FromArgb(190, accent.R, accent.G, accent.B));
        thumbHover.Freeze();

        app.Resources["ScrollThumbBrush"] = thumb;
        app.Resources["ScrollThumbHoverBrush"] = thumbHover;
    }
}
