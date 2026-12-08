using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using AdvaitaGranthaaH.Core;

namespace AdvaitaGranthaaH.Wpf;

public partial class SearchWindow : Window
{
    private readonly AppState _state;
    private readonly WpfPalette _pal;

    public SearchHit? SelectedHit { get; private set; }

    public SearchWindow(AppState state, WpfPalette pal)
    {
        InitializeComponent();
        _state = state;
        _pal = pal;

        Title = L.T("अन्वेषणम् — अद्वैतग्रन्थाः", "Search — Advaita GranthaaH");
        PlaceholderText.Text = L.T("अन्वेषणम् — पदं वा वाक्यं लिखतु...", "Search — type a word or phrase…");
        CurrentBookCheck.Content = L.T("अस्मिन् ग्रन्थे", "This text only");
        CloseBtnText.Text = L.T("पिदधातु", "Close");
        HintText.Text = L.T("गन्तुं परिणामं स्पृशतु", "Select a result to open it");

        ApplyPalette();

        CurrentBookCheck.Visibility = _state.ActiveBook is not null ? Visibility.Visible : Visibility.Collapsed;
        CurrentBookCheck.IsChecked = _state.SearchCurrentBookOnly;
        QueryBox.Text = _state.SearchQuery;
        PlaceholderText.Visibility = string.IsNullOrEmpty(QueryBox.Text) ? Visibility.Visible : Visibility.Collapsed;

        RenderResults();

        Loaded += (_, _) =>
        {
            QueryBox.Focus();
            QueryBox.CaretIndex = QueryBox.Text.Length;
        };

        PreviewKeyDown += (_, e) =>
        {
            if (e.Key == Key.Escape)
            {
                DialogResult = false;
                Close();
            }
        };
    }

    private void ApplyPalette()
    {
        WpfPalette.ApplyScrollBrushes(_pal);
        Background = _pal.Card;
        Foreground = _pal.Text;

        QueryBorder.Background = _pal.Bg;
        QueryBorder.BorderBrush = _pal.Border;
        QueryBox.Foreground = _pal.Text;
        QueryBox.CaretBrush = _pal.Accent;
        PlaceholderText.Foreground = _pal.Muted;

        CurrentBookCheck.Foreground = _pal.Text;

        CloseBtnBorder.Background = _pal.Bg;
        CloseBtnBorder.BorderBrush = _pal.Border;
        CloseBtnText.Foreground = _pal.Text;

        StatsText.Foreground = _pal.Muted;
        HintText.Foreground = _pal.Muted;
        DividerBorder.Background = _pal.Border;
    }

    private void QueryBox_TextChanged(object sender, TextChangedEventArgs e)
    {
        PlaceholderText.Visibility = string.IsNullOrEmpty(QueryBox.Text) ? Visibility.Visible : Visibility.Collapsed;
        _state.SearchQuery = QueryBox.Text;
        _state.RunSearch();
        RenderResults();
    }

    private void CurrentBookCheck_Changed(object sender, RoutedEventArgs e)
    {
        _state.SearchCurrentBookOnly = CurrentBookCheck.IsChecked == true;
        _state.RunSearch();
        RenderResults();
    }

    private void CloseBtn_Click(object sender, RoutedEventArgs e)
    {
        DialogResult = false;
        Close();
    }

    private void RenderResults()
    {
        var countDeva = L.Num(_state.SearchHits.Count);
        var msDeva = L.Num(_state.SearchElapsedMs.ToString("F2", System.Globalization.CultureInfo.InvariantCulture));
        StatsText.Text = L.T(
            $"{countDeva} परिणामानि ({msDeva} मिलिसेकण्ड्)",
            $"{countDeva} results ({msDeva} ms)");

        ResultsPanel.Children.Clear();
        foreach (var hit in _state.SearchHits)
        {
            var stack = new StackPanel { Orientation = Orientation.Vertical };

            var headerGrid = new Grid { Margin = new Thickness(0, 0, 0, 4) };
            headerGrid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
            headerGrid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

            var title = new TextBlock
            {
                Text = $"{hit.BookTitleSa} • {(string.IsNullOrEmpty(hit.Heading) ? hit.EntryId : hit.Heading)}",
                FontFamily = UiHelpers.DevaFont,
                FontSize = 13,
                FontWeight = FontWeights.Bold,
                Foreground = _pal.Accent,
                TextTrimming = TextTrimming.CharacterEllipsis
            };
            Grid.SetColumn(title, 0);

            var div = new TextBlock
            {
                Text = SanskritFormat.FormatDivisionItem(hit.BookId, hit.Collection, hit.ChapterNumber, L.IsEnglish),
                FontFamily = UiHelpers.DevaFont,
                FontSize = 12,
                Foreground = _pal.Muted,
                Margin = new Thickness(8, 0, 0, 0)
            };
            Grid.SetColumn(div, 1);

            headerGrid.Children.Add(title);
            headerGrid.Children.Add(div);

            stack.Children.Add(headerGrid);
            stack.Children.Add(UiHelpers.CreateHighlightedSnippet(hit.SnippetText, _pal, 14));

            var card = new Border
            {
                Background = _pal.Bg,
                BorderBrush = _pal.Border,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(10),
                Padding = new Thickness(12),
                Margin = new Thickness(0, 0, 0, 8),
                Child = stack
            };

            var btn = UiHelpers.CreatePlainButton(card);
            var captured = hit;
            btn.Click += (_, _) =>
            {
                SelectedHit = captured;
                DialogResult = true;
                Close();
            };

            ResultsPanel.Children.Add(btn);
        }
    }
}
