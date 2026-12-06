using System.Windows;
using System.Windows.Controls;
using System.Windows.Documents;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Shapes;
using AdvaitaGranthaaH.Core;

namespace AdvaitaGranthaaH.Wpf;

internal static class UiHelpers
{
    public static FontFamily DevaFont =>
        (FontFamily)Application.Current.Resources["DevaFont"];

    public static Button CreatePillButton(
        string text,
        WpfPalette pal,
        bool active,
        bool solid = false,
        double fontSize = 13,
        FontWeight? weight = null,
        Thickness? padding = null,
        CornerRadius? cornerRadius = null)
    {
        var bg = solid ? pal.AccentFill : (active ? pal.AccentSoft : pal.Bg);
        var fg = solid ? Brushes.White : (active ? pal.Accent : pal.Text);
        var borderBrush = (solid || active) ? pal.Accent : pal.Border;

        var tb = new TextBlock
        {
            Text = text,
            FontFamily = DevaFont,
            FontSize = fontSize,
            FontWeight = weight ?? FontWeights.SemiBold,
            Foreground = fg,
            VerticalAlignment = VerticalAlignment.Center,
            HorizontalAlignment = HorizontalAlignment.Center
        };

        var border = new Border
        {
            Background = bg,
            BorderBrush = borderBrush,
            BorderThickness = new Thickness(1),
            CornerRadius = cornerRadius ?? new CornerRadius(8),
            Padding = padding ?? new Thickness(11, 6, 11, 6),
            Child = tb
        };

        var btn = new Button
        {
            Content = border,
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Padding = new Thickness(0),
            Cursor = Cursors.Hand,
            Focusable = false
        };

        // Clean flat template so WPF doesn't paint default hover chrome
        var template = new ControlTemplate(typeof(Button));
        var presenter = new FrameworkElementFactory(typeof(ContentPresenter));
        template.VisualTree = presenter;
        btn.Template = template;

        return btn;
    }

    public static Button CreatePlainButton(UIElement content, Cursor? cursor = null)
    {
        var btn = new Button
        {
            Content = content,
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Padding = new Thickness(0),
            HorizontalContentAlignment = HorizontalAlignment.Stretch,
            VerticalContentAlignment = VerticalAlignment.Stretch,
            Cursor = cursor ?? Cursors.Hand,
            Focusable = false
        };
        var template = new ControlTemplate(typeof(Button));
        var presenter = new FrameworkElementFactory(typeof(ContentPresenter));
        template.VisualTree = presenter;
        btn.Template = template;
        return btn;
    }

    public static FrameworkElement CreateSelectableDevaText(
        string text,
        double fontSize,
        double lineSpacing,
        FontWeight weight,
        Brush foreground)
    {
        var tb = new TextBox
        {
            Text = text,
            FontFamily = DevaFont,
            FontSize = fontSize,
            FontWeight = weight,
            Foreground = foreground,
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            IsReadOnly = true,
            IsReadOnlyCaretVisible = false,
            IsUndoEnabled = false,
            TextWrapping = TextWrapping.Wrap,
            AcceptsReturn = true,
            Padding = new Thickness(0),
            Margin = new Thickness(0),
            VerticalScrollBarVisibility = ScrollBarVisibility.Disabled,
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled
        };
        TextBlock.SetLineHeight(tb, fontSize + lineSpacing + 4);
        TextBlock.SetLineStackingStrategy(tb, LineStackingStrategy.BlockLineHeight);
        return tb;
    }

    public static StackPanel CreateChunkedDevaText(
        string text,
        double fontSize,
        double lineSpacing,
        Brush foreground)
    {
        var panel = new StackPanel { Orientation = Orientation.Vertical };
        var chunks = DevaChunker.ChunkText(text, 2000);
        for (int i = 0; i < chunks.Count; i++)
        {
            var el = CreateSelectableDevaText(chunks[i], fontSize, lineSpacing, FontWeights.Normal, foreground);
            if (i + 1 < chunks.Count && el is FrameworkElement fe)
            {
                fe.Margin = new Thickness(0, 0, 0, lineSpacing + 6);
            }
            panel.Children.Add(el);
        }
        return panel;
    }

    public static TextBlock CreateHighlightedSnippet(string raw, WpfPalette pal, double fontSize = 14)
    {
        var tb = new TextBlock
        {
            FontFamily = DevaFont,
            FontSize = fontSize,
            Foreground = pal.Text,
            TextWrapping = TextWrapping.Wrap
        };

        int idx = 0;
        while (idx < raw.Length)
        {
            int openIdx = raw.IndexOf('«', idx);
            if (openIdx < 0)
            {
                tb.Inlines.Add(new Run(raw[idx..]));
                break;
            }
            if (openIdx > idx)
            {
                tb.Inlines.Add(new Run(raw[idx..openIdx]));
            }
            int closeIdx = raw.IndexOf('»', openIdx + 1);
            if (closeIdx < 0)
            {
                tb.Inlines.Add(new Run(raw[(openIdx + 1)..]));
                break;
            }
            string match = raw.Substring(openIdx + 1, closeIdx - openIdx - 1);
            tb.Inlines.Add(new Run(match) { FontWeight = FontWeights.Bold, Foreground = pal.Accent });
            idx = closeIdx + 1;
        }

        return tb;
    }

    public static Viewbox CreateNamasteIcon(Brush stroke, double size = 16)
    {
        var vb = new Viewbox { Width = size, Height = size };
        var canvas = new Canvas { Width = 24, Height = 24 };
        var geom = Geometry.Parse(
            "M 10.8,3.2 L 10.8,15.8 L 6.2,17.8 L 4.4,14.6 L 7.1,12.8 L 9.1,4.4 C 9.3,3.6 10.0,3.2 10.8,3.2 Z " +
            "M 4.4,14.6 L 2.9,15.6 L 4.9,19.4 L 6.7,18.4 " +
            "M 13.2,3.2 L 13.2,15.8 L 17.8,17.8 L 19.6,14.6 L 16.9,12.8 L 14.9,4.4 C 14.7,3.6 14.0,3.2 13.2,3.2 Z " +
            "M 19.6,14.6 L 21.1,15.6 L 19.1,19.4 L 17.3,18.4");
        var path = new Path
        {
            Data = geom,
            Stroke = stroke,
            StrokeThickness = 1.65,
            StrokeStartLineCap = PenLineCap.Round,
            StrokeEndLineCap = PenLineCap.Round,
            StrokeLineJoin = PenLineJoin.Round
        };
        canvas.Children.Add(path);
        vb.Child = canvas;
        return vb;
    }
}
