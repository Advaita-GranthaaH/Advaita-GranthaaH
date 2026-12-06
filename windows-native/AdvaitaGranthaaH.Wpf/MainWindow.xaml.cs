using System.Windows;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Effects;
using System.Windows.Threading;
using AdvaitaGranthaaH.Core;

namespace AdvaitaGranthaaH.Wpf;

public partial class MainWindow : Window
{
    private static readonly (string Id, string Label)[] Collections =
    [
        ("prasthana", "प्रस्थानत्रयी"),
        ("prakarana", "प्रकरणग्रन्थाः"),
        ("stotra", "स्तोत्राणि"),
        ("shishya", "शिष्यग्रन्थाः"),
    ];

    private static readonly (string Title, string Desc)[] TourSteps =
    [
        ("चत्वारः ग्रन्थवर्गाः", "वामपार्श्वे प्रस्थानत्रयी, प्रकरणग्रन्थाः, स्तोत्राणि, शिष्यग्रन्थाः च इति चत्वारः वर्गाः सन्ति ।"),
        ("समग्रग्रन्थान्वेषणम्", "उपरि 'अन्वेषणम्' द्वारा ३९ ग्रन्थेषु भाष्य-टीकासहितं द्रुतम् अन्वेषणं कर्तुं शक्यते ।"),
        ("वर्णः अक्षरविन्यासश्च", "‘अआ’ नुत्वा स्वतः, पत्रम्, शुक्लम्, रात्रिः इति वर्णं तथा अक्षरप्रमाणं परिवर्तयतु ।"),
        ("ग्रन्थचयनम्", "कस्यचित् ग्रन्थस्य उपरि स्पृष्ट्वा पठनं प्रारभताम् । प्रत्येकस्य ग्रन्थस्य स्वकीयः विभागः दृश्यते ।"),
        ("पार्श्वे अध्ययनम्", "पठन् ‘पार्श्वे’ इति विकल्पात् श्रीशाङ्करभाष्यं टीकां च पार्श्वयोः युगपत् पठितुं शक्यते ।"),
        ("चिह्नितानि अनुवर्तनं च", "पठिताः श्लोकाः चिह्नयितुं शक्यन्ते, ‘अनुवर्तताम्’ द्वारा पूर्वपठितस्थलं प्रति गन्तुं शक्यते ।"),
    ];

    private readonly AppState _state;
    private readonly App _app;
    private readonly DispatcherTimer _toastTimer;
    private readonly Dictionary<int, Border> _entryCards = new();
    private readonly Dictionary<int, Border> _tocCards = new();
    private bool _showAaPanel;
    private ScrollViewer? _readerScrollViewer;
    private UniformGrid? _bookGrid;
    private int _lastHighlightedEntryIndex = -1;

    public MainWindow(AppState state, App app)
    {
        InitializeComponent();
        _state = state;
        _app = app;

        _toastTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(2.0) };
        _toastTimer.Tick += (_, _) =>
        {
            _toastTimer.Stop();
            ToastBorder.Visibility = Visibility.Collapsed;
        };

        _state.ScrollToEntryRequested += OnScrollToEntryRequested;
        PreviewKeyDown += MainWindow_PreviewKeyDown;

        RenderAll();
    }

    private WpfPalette CurrentPalette => WpfPalette.Resolve(_state.Prefs.ThemeMode, _state.Prefs.SepiaWarmth);

    private void MainWindow_PreviewKeyDown(object sender, KeyEventArgs e)
    {
        if (_state.TourStep is not null)
        {
            if (e.Key == Key.Left)
            {
                _state.PrevTourStep();
                RenderTour();
                e.Handled = true;
                return;
            }
            if (e.Key == Key.Right)
            {
                _state.NextTourStep();
                RenderAll();
                e.Handled = true;
                return;
            }
            if (e.Key == Key.Escape)
            {
                _state.SkipTour();
                RenderAll();
                e.Handled = true;
                return;
            }
        }

        if ((Keyboard.Modifiers & ModifierKeys.Control) == ModifierKeys.Control)
        {
            switch (e.Key)
            {
                case Key.F:
                    OpenSearchDialog();
                    e.Handled = true;
                    break;
                case Key.N:
                    _app.OpenNewMainWindow();
                    e.Handled = true;
                    break;
                case Key.D1:
                case Key.NumPad1:
                    _state.Prefs.ThemeMode = "sepia";
                    _state.SavePrefs();
                    RenderAll();
                    e.Handled = true;
                    break;
                case Key.D2:
                case Key.NumPad2:
                    _state.Prefs.ThemeMode = "light";
                    _state.SavePrefs();
                    RenderAll();
                    e.Handled = true;
                    break;
                case Key.D3:
                case Key.NumPad3:
                    _state.Prefs.ThemeMode = "dark";
                    _state.SavePrefs();
                    RenderAll();
                    e.Handled = true;
                    break;
                case Key.OemPlus:
                case Key.Add:
                    _state.Prefs.FontSize = Math.Min(30, _state.Prefs.FontSize + 1);
                    _state.SavePrefs();
                    RenderAll();
                    e.Handled = true;
                    break;
                case Key.OemMinus:
                case Key.Subtract:
                    _state.Prefs.FontSize = Math.Max(14, _state.Prefs.FontSize - 1);
                    _state.SavePrefs();
                    RenderAll();
                    e.Handled = true;
                    break;
            }
        }
    }

    private void OpenSearchDialog()
    {
        _showAaPanel = false;
        AaPopoverHost.Visibility = Visibility.Collapsed;
        var dlg = new SearchWindow(_state, CurrentPalette) { Owner = this };
        if (dlg.ShowDialog() == true && dlg.SelectedHit is { } hit)
        {
            _state.OpenBook(hit.BookId, hit.ChapterNumber, hit.EntryIndex);
            RenderAll();
        }
    }

    private void ShowToast(string message)
    {
        ToastText.Text = message;
        ToastBorder.Background = CurrentPalette.Accent;
        ToastBorder.Visibility = Visibility.Visible;
        _toastTimer.Stop();
        _toastTimer.Start();
    }

    private void OnScrollToEntryRequested(int entryIndex)
    {
        Dispatcher.BeginInvoke(DispatcherPriority.Loaded, () =>
        {
            if (_entryCards.TryGetValue(entryIndex, out var card))
            {
                if (_readerScrollViewer is not null)
                {
                    var pos = card.TransformToAncestor(_readerScrollViewer).Transform(new Point(0, 0));
                    _readerScrollViewer.ScrollToVerticalOffset(Math.Max(0, _readerScrollViewer.VerticalOffset + pos.Y - 12));
                }
                else
                {
                    card.BringIntoView();
                }
            }
        });
    }

    private void RenderAll()
    {
        var pal = CurrentPalette;
        RootGrid.Background = pal.Bg;
        ContentHost.IsHitTestVisible = _state.TourStep is null;

        ContentHost.Children.Clear();
        _lastHighlightedEntryIndex = _state.ActiveEntryIndex;
        if (_state.ActiveBook is not null)
        {
            ContentHost.Children.Add(BuildReaderView(pal, _state.ActiveBook));
        }
        else
        {
            ContentHost.Children.Add(BuildLibraryView(pal));
        }

        RenderAaPopover(pal);
        RenderTour();
    }

    private UIElement BuildLibraryView(WpfPalette pal)
    {
        var root = new DockPanel();

        // Topbar
        var topbarContent = new DockPanel { LastChildFill = false };

        var leftTitle = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        leftTitle.Children.Add(new TextBlock
        {
            Text = "अद्वैतग्रन्थाः",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 20,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Accent,
            VerticalAlignment = VerticalAlignment.Center
        });
        leftTitle.Children.Add(new TextBlock
        {
            Text = "पूर्णतया अन्तर्जालरहितम्",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            Foreground = pal.Muted,
            Margin = new Thickness(10, 0, 0, 0),
            VerticalAlignment = VerticalAlignment.Center
        });
        DockPanel.SetDock(leftTitle, Dock.Left);
        topbarContent.Children.Add(leftTitle);

        var rightBtns = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        if (_state.ReadingState is { } rs)
        {
            var contBtn = UiHelpers.CreatePillButton("▶ अनुवर्तताम्", pal, active: _state.TourStep == 5);
            contBtn.Margin = new Thickness(0, 0, 8, 0);
            contBtn.Click += (_, _) =>
            {
                _state.OpenBook(rs.BookId, rs.ChapterNumber, rs.EntryIndex);
                RenderAll();
            };
            rightBtns.Children.Add(contBtn);
        }

        var searchBtn = UiHelpers.CreatePillButton("🔍 अन्वेषणम् (Ctrl+F)", pal, active: _state.TourStep == 1);
        searchBtn.Margin = new Thickness(0, 0, 8, 0);
        searchBtn.Click += (_, _) => OpenSearchDialog();
        rightBtns.Children.Add(searchBtn);

        var winBtn = UiHelpers.CreatePillButton("⧉ सन्दर्भः (Ctrl+N)", pal, active: false);
        winBtn.Margin = new Thickness(0, 0, 8, 0);
        winBtn.Click += (_, _) => _app.OpenNewMainWindow();
        rightBtns.Children.Add(winBtn);

        var aaBtn = UiHelpers.CreatePillButton("अआ", pal, active: _state.TourStep == 2, weight: FontWeights.Bold);
        aaBtn.Click += (_, _) =>
        {
            _showAaPanel = !_showAaPanel;
            RenderAaPopover(CurrentPalette);
        };
        rightBtns.Children.Add(aaBtn);

        DockPanel.SetDock(rightBtns, Dock.Right);
        topbarContent.Children.Add(rightBtns);

        var topbar = new Border
        {
            Background = pal.Card,
            BorderBrush = pal.Border,
            BorderThickness = new Thickness(0, 0, 0, 1),
            Padding = new Thickness(16, 10, 16, 10),
            Child = topbarContent
        };
        DockPanel.SetDock(topbar, Dock.Top);
        root.Children.Add(topbar);

        // Left Sidebar (244px)
        var sidebarContent = new DockPanel();

        var colStack = new StackPanel { Orientation = Orientation.Vertical };
        foreach (var col in Collections)
        {
            int count = _state.Catalog.Count(b => b.Collection == col.Id);
            bool isActive = !_state.ShowBookmarks && _state.ActiveCollection == col.Id;

            var row = new DockPanel();
            var lbl = new TextBlock
            {
                Text = col.Label,
                FontFamily = UiHelpers.DevaFont,
                FontSize = 15,
                FontWeight = FontWeights.Bold,
                Foreground = isActive ? pal.Accent : pal.Text
            };
            DockPanel.SetDock(lbl, Dock.Left);

            var cnt = new TextBlock
            {
                Text = SanskritFormat.ToDevaNum(count),
                FontFamily = UiHelpers.DevaFont,
                FontSize = 13,
                FontWeight = FontWeights.SemiBold,
                Foreground = isActive ? pal.Accent : pal.Text,
                HorizontalAlignment = HorizontalAlignment.Right
            };
            DockPanel.SetDock(cnt, Dock.Right);
            row.Children.Add(lbl);
            row.Children.Add(cnt);

            var card = new Border
            {
                Background = isActive ? pal.AccentSoft : pal.Bg,
                BorderBrush = isActive ? pal.Accent : pal.Border,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(9),
                Padding = new Thickness(12, 10, 12, 10),
                Margin = new Thickness(0, 0, 0, 6),
                Child = row
            };

            var colBtn = UiHelpers.CreatePlainButton(card);
            var capturedId = col.Id;
            colBtn.Click += (_, _) =>
            {
                _state.ShowBookmarks = false;
                _state.ActiveCollection = capturedId;
                RenderAll();
            };
            colStack.Children.Add(colBtn);
        }

        var colWrapper = new Border
        {
            BorderBrush = _state.TourStep == 0 ? pal.Accent : Brushes.Transparent,
            BorderThickness = new Thickness(_state.TourStep == 0 ? 2 : 0),
            CornerRadius = new CornerRadius(11),
            Padding = new Thickness(_state.TourStep == 0 ? 4 : 0),
            Child = colStack
        };
        DockPanel.SetDock(colWrapper, Dock.Top);
        sidebarContent.Children.Add(colWrapper);

        var bottomStack = new StackPanel { Orientation = Orientation.Vertical, VerticalAlignment = VerticalAlignment.Bottom };

        // Bookmarks button
        bool bmActive = _state.ShowBookmarks || _state.TourStep == 5;
        var bmRow = new DockPanel();
        var bmLabel = new TextBlock
        {
            Text = "★ चिह्नितानि",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            FontWeight = FontWeights.SemiBold,
            Foreground = bmActive ? pal.Accent : pal.Text
        };
        DockPanel.SetDock(bmLabel, Dock.Left);
        var bmCount = new TextBlock
        {
            Text = SanskritFormat.ToDevaNum(_state.Bookmarks.Count),
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            FontWeight = FontWeights.SemiBold,
            Foreground = bmActive ? pal.Accent : pal.Text,
            HorizontalAlignment = HorizontalAlignment.Right
        };
        DockPanel.SetDock(bmCount, Dock.Right);
        bmRow.Children.Add(bmLabel);
        bmRow.Children.Add(bmCount);

        var bmCard = new Border
        {
            Background = bmActive ? pal.AccentSoft : pal.Bg,
            BorderBrush = bmActive ? pal.Accent : pal.Border,
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(8),
            Padding = new Thickness(12, 8, 12, 8),
            Margin = new Thickness(0, 0, 0, 6),
            Child = bmRow
        };
        var bmBtn = UiHelpers.CreatePlainButton(bmCard);
        bmBtn.Click += (_, _) =>
        {
            _state.ShowBookmarks = !_state.ShowBookmarks;
            RenderAll();
        };
        bottomStack.Children.Add(bmBtn);

        // Welcome Tour button
        var tourRow = new StackPanel { Orientation = Orientation.Horizontal };
        var namaste = UiHelpers.CreateNamasteIcon(pal.Text, 16);
        namaste.Margin = new Thickness(0, 0, 8, 0);
        tourRow.Children.Add(namaste);
        tourRow.Children.Add(new TextBlock
        {
            Text = "स्वागत-परिचयः",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            FontWeight = FontWeights.SemiBold,
            Foreground = pal.Text,
            VerticalAlignment = VerticalAlignment.Center
        });
        var tourCard = new Border
        {
            Background = pal.Bg,
            BorderBrush = pal.Border,
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(8),
            Padding = new Thickness(12, 8, 12, 8),
            Child = tourRow
        };
        var tourBtn = UiHelpers.CreatePlainButton(tourCard);
        tourBtn.Click += (_, _) =>
        {
            _state.TourStep = 0;
            RenderAll();
        };
        bottomStack.Children.Add(tourBtn);

        DockPanel.SetDock(bottomStack, Dock.Bottom);
        sidebarContent.Children.Add(bottomStack);

        var sidebar = new Border
        {
            Width = 244,
            Background = pal.Card,
            BorderBrush = pal.Border,
            BorderThickness = new Thickness(0, 0, 1, 0),
            Padding = new Thickness(12),
            Child = sidebarContent
        };
        DockPanel.SetDock(sidebar, Dock.Left);
        root.Children.Add(sidebar);

        // Right Main Area
        var mainDock = new DockPanel();

        var headerDock = new DockPanel { LastChildFill = false };
        var titleStack = new StackPanel { Orientation = Orientation.Vertical };
        var activeColLabel = Collections.FirstOrDefault(c => c.Id == _state.ActiveCollection).Label ?? "प्रस्थानत्रयी";
        titleStack.Children.Add(new TextBlock
        {
            Text = _state.ShowBookmarks ? "चिह्नितानि" : activeColLabel,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 18,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Text
        });
        titleStack.Children.Add(new TextBlock
        {
            Text = _state.ShowBookmarks ? "चिह्निताः मन्त्राः श्लोकाश्च" : "पठनाय ग्रन्थं चिनुत",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            Foreground = pal.Muted,
            Margin = new Thickness(0, 2, 0, 0)
        });
        DockPanel.SetDock(titleStack, Dock.Left);
        headerDock.Children.Add(titleStack);

        if (!_state.ShowBookmarks)
        {
            var filterGrid = new Grid { Width = 260 };
            var filterBox = new TextBox
            {
                Text = _state.LibraryFilter,
                FontFamily = UiHelpers.DevaFont,
                FontSize = 14,
                Foreground = pal.Text,
                CaretBrush = pal.Accent,
                Background = Brushes.Transparent,
                BorderThickness = new Thickness(0),
                VerticalContentAlignment = VerticalAlignment.Center,
                IsEnabled = _state.TourStep is null
            };
            var filterPlaceholder = new TextBlock
            {
                Text = "ग्रन्थान्वेषणम्",
                FontFamily = UiHelpers.DevaFont,
                FontSize = 14,
                Foreground = pal.Muted,
                IsHitTestVisible = false,
                VerticalAlignment = VerticalAlignment.Center,
                Visibility = string.IsNullOrEmpty(_state.LibraryFilter) ? Visibility.Visible : Visibility.Collapsed
            };
            filterBox.TextChanged += (_, _) =>
            {
                _state.LibraryFilter = filterBox.Text;
                filterPlaceholder.Visibility = string.IsNullOrEmpty(filterBox.Text) ? Visibility.Visible : Visibility.Collapsed;
                RefreshBookGrid(pal);
            };
            filterGrid.Children.Add(filterBox);
            filterGrid.Children.Add(filterPlaceholder);

            var filterBorder = new Border
            {
                Background = pal.Bg,
                BorderBrush = pal.Border,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(10),
                Padding = new Thickness(12, 7, 12, 7),
                VerticalAlignment = VerticalAlignment.Center,
                Child = filterGrid
            };
            DockPanel.SetDock(filterBorder, Dock.Right);
            headerDock.Children.Add(filterBorder);
        }

        var subHeader = new Border
        {
            Background = pal.Card,
            BorderBrush = pal.Border,
            BorderThickness = new Thickness(0, 0, 0, 1),
            Padding = new Thickness(20, 12, 20, 12),
            Child = headerDock
        };
        DockPanel.SetDock(subHeader, Dock.Top);
        mainDock.Children.Add(subHeader);

        var scroll = new ScrollViewer { VerticalScrollBarVisibility = ScrollBarVisibility.Auto };
        if (_state.ShowBookmarks)
        {
            _bookGrid = null;
            scroll.Content = BuildBookmarksList(pal);
        }
        else
        {
            _bookGrid = new UniformGrid { Columns = 3, Margin = new Thickness(20) };
            scroll.SizeChanged += (_, e) =>
            {
                if (_bookGrid is not null)
                {
                    int cols = Math.Max(1, (int)((e.NewSize.Width - 40) / 284.0));
                    if (_bookGrid.Columns != cols) _bookGrid.Columns = cols;
                }
            };
            RefreshBookGrid(pal);
            scroll.Content = _bookGrid;
        }
        mainDock.Children.Add(scroll);
        root.Children.Add(mainDock);

        return root;
    }

    private void RefreshBookGrid(WpfPalette pal)
    {
        if (_bookGrid is null) return;
        _bookGrid.Children.Clear();
        var books = _state.GetFilteredBooks();
        for (int i = 0; i < books.Count; i++)
        {
            var book = books[i];
            bool highlighted = _state.TourStep == 3 && i == 0;
            _bookGrid.Children.Add(BuildBookCard(book, pal, highlighted));
        }
    }

    private UIElement BuildBookCard(BookSummary book, WpfPalette pal, bool highlighted)
    {
        var stack = new StackPanel { Orientation = Orientation.Vertical };

        var topRow = new DockPanel { Margin = new Thickness(0, 0, 0, 6) };
        var titleTb = new TextBlock
        {
            Text = book.TitleSa,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 18,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Text,
            TextWrapping = TextWrapping.Wrap
        };
        DockPanel.SetDock(titleTb, Dock.Left);

        if (book.TeekaOptions.Count > 0)
        {
            var badge = new Border
            {
                Background = pal.AccentSoft,
                CornerRadius = new CornerRadius(999),
                Padding = new Thickness(8, 3, 8, 3),
                Margin = new Thickness(8, 0, 0, 0),
                VerticalAlignment = VerticalAlignment.Top,
                Child = new TextBlock
                {
                    Text = $"+{SanskritFormat.ToDevaNum(book.TeekaOptions.Count)} व्याख्या",
                    FontFamily = UiHelpers.DevaFont,
                    FontSize = 11,
                    FontWeight = FontWeights.Bold,
                    Foreground = pal.Accent
                }
            };
            DockPanel.SetDock(badge, Dock.Right);
            topRow.Children.Add(badge);
        }
        topRow.Children.Add(titleTb);
        stack.Children.Add(topRow);

        stack.Children.Add(new TextBlock
        {
            Text = SanskritFormat.FormatDivisionCount(book.Id, book.Collection, book.ChapterCount),
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13.5,
            Foreground = pal.Muted,
            Margin = new Thickness(0, 0, 0, 4)
        });

        stack.Children.Add(new TextBlock
        {
            Text = book.AuthorSa,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            Foreground = pal.Muted,
            Margin = new Thickness(0, 0, 0, 4)
        });

        if (book.TeekaOptions.Count > 0)
        {
            stack.Children.Add(new TextBlock
            {
                Text = string.Join(" • ", book.TeekaOptions.Select(t => t.NameSa)),
                FontFamily = UiHelpers.DevaFont,
                FontSize = 12,
                Foreground = pal.Accent,
                TextWrapping = TextWrapping.Wrap,
                MaxHeight = 36,
                TextTrimming = TextTrimming.CharacterEllipsis
            });
        }

        var card = new Border
        {
            MinHeight = 132,
            Background = pal.Card,
            BorderBrush = highlighted ? pal.Accent : pal.Border,
            BorderThickness = new Thickness(highlighted ? 2 : 1),
            CornerRadius = new CornerRadius(14),
            Padding = new Thickness(16),
            Margin = new Thickness(7),
            Child = stack
        };

        var btn = UiHelpers.CreatePlainButton(card);
        btn.Click += (_, _) =>
        {
            _state.OpenBook(book.Id);
            RenderAll();
        };
        return btn;
    }

    private UIElement BuildBookmarksList(WpfPalette pal)
    {
        var stack = new StackPanel { Orientation = Orientation.Vertical, Margin = new Thickness(20) };
        if (_state.Bookmarks.Count == 0)
        {
            stack.Children.Add(new TextBlock
            {
                Text = "चिह्नितानि न सन्ति । पठन् ☆ नुदतु ।",
                FontFamily = UiHelpers.DevaFont,
                FontSize = 15,
                Foreground = pal.Muted,
                HorizontalAlignment = HorizontalAlignment.Center,
                Margin = new Thickness(0, 60, 0, 0)
            });
            return stack;
        }

        foreach (var bm in _state.Bookmarks)
        {
            var inner = new StackPanel { Orientation = Orientation.Vertical };
            var hdr = new DockPanel { Margin = new Thickness(0, 0, 0, 4) };
            var left = new TextBlock
            {
                Text = $"{bm.BookTitleSa} • {bm.Heading}",
                FontFamily = UiHelpers.DevaFont,
                FontSize = 14,
                FontWeight = FontWeights.Bold,
                Foreground = pal.Accent
            };
            DockPanel.SetDock(left, Dock.Left);
            var right = new TextBlock
            {
                Text = SanskritFormat.FormatDivisionItem(bm.BookId, bm.Collection, bm.ChapterNumber),
                FontFamily = UiHelpers.DevaFont,
                FontSize = 12,
                Foreground = pal.Muted
            };
            DockPanel.SetDock(right, Dock.Right);
            hdr.Children.Add(right);
            hdr.Children.Add(left);
            inner.Children.Add(hdr);

            inner.Children.Add(new TextBlock
            {
                Text = bm.MoolaPreview,
                FontFamily = UiHelpers.DevaFont,
                FontSize = 14,
                Foreground = pal.Text,
                TextWrapping = TextWrapping.Wrap,
                MaxHeight = 44,
                TextTrimming = TextTrimming.CharacterEllipsis
            });

            var card = new Border
            {
                Background = pal.Card,
                BorderBrush = pal.Border,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(12),
                Padding = new Thickness(14),
                Margin = new Thickness(0, 0, 0, 10),
                Child = inner
            };
            var btn = UiHelpers.CreatePlainButton(card);
            var captured = bm;
            btn.Click += (_, _) =>
            {
                _state.OpenBook(captured.BookId, captured.ChapterNumber, captured.EntryIndex);
                RenderAll();
            };
            stack.Children.Add(btn);
        }
        return stack;
    }

    private UIElement BuildReaderView(WpfPalette pal, BookSummary book)
    {
        var root = new DockPanel();
        var chapTitle = _state.Chapters.FirstOrDefault(c => c.Number == _state.ActiveChapterNum)?.TitleSa ?? "";

        // Reader Topbar
        var topDock = new DockPanel { LastChildFill = false };
        var leftGroup = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };

        var backBtn = UiHelpers.CreatePillButton("← ग्रन्थालयः", pal, active: false);
        backBtn.Margin = new Thickness(0, 0, 8, 0);
        backBtn.Click += (_, _) =>
        {
            _state.CloseBookToLibrary();
            RenderAll();
        };
        leftGroup.Children.Add(backBtn);

        var tocBtn = UiHelpers.CreatePillButton(_state.ShowToc ? "☰ सूचीं गोपयतु" : "☰ सूचीं दर्शयतु", pal, active: true);
        tocBtn.Margin = new Thickness(0, 0, 10, 0);
        tocBtn.Click += (_, _) =>
        {
            _state.ShowToc = !_state.ShowToc;
            RenderAll();
        };
        leftGroup.Children.Add(tocBtn);

        var titleStack = new StackPanel { Orientation = Orientation.Vertical, VerticalAlignment = VerticalAlignment.Center };
        titleStack.Children.Add(new TextBlock
        {
            Text = book.TitleSa,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 15,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Text,
            TextTrimming = TextTrimming.CharacterEllipsis,
            MaxWidth = 260
        });
        titleStack.Children.Add(new TextBlock
        {
            Text = chapTitle,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 12,
            Foreground = pal.Accent,
            TextTrimming = TextTrimming.CharacterEllipsis,
            MaxWidth = 260
        });
        leftGroup.Children.Add(titleStack);
        DockPanel.SetDock(leftGroup, Dock.Left);
        topDock.Children.Add(leftGroup);

        var rightGroup = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };

        var moolaBtn = UiHelpers.CreatePillButton("मूलम्", pal, active: _state.ShowMoola);
        moolaBtn.Margin = new Thickness(0, 0, 6, 0);
        moolaBtn.Click += (_, _) => { _state.ShowMoola = !_state.ShowMoola; RenderAll(); };
        rightGroup.Children.Add(moolaBtn);

        var bhBtn = UiHelpers.CreatePillButton("भाष्यम्", pal, active: _state.ShowBhashya);
        bhBtn.Margin = new Thickness(0, 0, 6, 0);
        bhBtn.Click += (_, _) => { _state.ShowBhashya = !_state.ShowBhashya; RenderAll(); };
        rightGroup.Children.Add(bhBtn);

        if (book.TeekaOptions.Count > 0)
        {
            var tkBtn = UiHelpers.CreatePillButton("टीका", pal, active: _state.ShowTeeka);
            tkBtn.Margin = new Thickness(0, 0, 6, 0);
            tkBtn.Click += (_, _) => { _state.ShowTeeka = !_state.ShowTeeka; RenderAll(); };
            rightGroup.Children.Add(tkBtn);

            var sideBtn = UiHelpers.CreatePillButton("पार्श्वे", pal, active: _state.SideBySide, solid: _state.SideBySide);
            sideBtn.Margin = new Thickness(0, 0, 6, 0);
            sideBtn.Click += (_, _) => { _state.SideBySide = !_state.SideBySide; RenderAll(); };
            rightGroup.Children.Add(sideBtn);
        }

        var srchBtn = UiHelpers.CreatePillButton("🔍 अन्वेषणम्", pal, active: false);
        srchBtn.Margin = new Thickness(0, 0, 6, 0);
        srchBtn.Click += (_, _) => OpenSearchDialog();
        rightGroup.Children.Add(srchBtn);

        var refBtn = UiHelpers.CreatePillButton("⧉ सन्दर्भः", pal, active: false);
        refBtn.Margin = new Thickness(0, 0, 6, 0);
        refBtn.Click += (_, _) => _app.OpenNewMainWindow();
        rightGroup.Children.Add(refBtn);

        var aaBtn = UiHelpers.CreatePillButton("अआ", pal, active: true, weight: FontWeights.Bold);
        aaBtn.Click += (_, _) =>
        {
            _showAaPanel = !_showAaPanel;
            RenderAaPopover(CurrentPalette);
        };
        rightGroup.Children.Add(aaBtn);

        DockPanel.SetDock(rightGroup, Dock.Right);
        topDock.Children.Add(rightGroup);

        var topbar = new Border
        {
            Background = pal.Card,
            BorderBrush = pal.Border,
            BorderThickness = new Thickness(0, 0, 0, 1),
            Padding = new Thickness(14, 9, 14, 9),
            Child = topDock
        };
        DockPanel.SetDock(topbar, Dock.Top);
        root.Children.Add(topbar);

        // Left TOC Pane (280px)
        if (_state.ShowToc)
        {
            var tocDock = new DockPanel();
            var tocTop = new StackPanel { Orientation = Orientation.Vertical };

            tocTop.Children.Add(new TextBlock
            {
                Text = "विषयसूची",
                FontFamily = UiHelpers.DevaFont,
                FontSize = 13,
                FontWeight = FontWeights.Bold,
                Foreground = pal.Accent,
                Margin = new Thickness(0, 0, 0, 8)
            });

            // Chapter Pills
            var chapScroll = new ScrollViewer
            {
                HorizontalScrollBarVisibility = ScrollBarVisibility.Auto,
                VerticalScrollBarVisibility = ScrollBarVisibility.Disabled,
                Margin = new Thickness(0, 0, 0, 6)
            };
            var chapStack = new StackPanel { Orientation = Orientation.Horizontal };
            foreach (var ch in _state.Chapters)
            {
                bool active = ch.Number == _state.ActiveChapterNum;
                var chBtn = UiHelpers.CreatePillButton(
                    SanskritFormat.ToDevaNum(ch.Number),
                    pal,
                    active: active,
                    fontSize: 13,
                    weight: FontWeights.Bold,
                    padding: new Thickness(10, 4, 10, 4),
                    cornerRadius: new CornerRadius(6));
                chBtn.Margin = new Thickness(0, 0, 6, 0);
                var num = ch.Number;
                chBtn.Click += (_, _) =>
                {
                    _state.LoadChapter(num);
                    RenderAll();
                };
                chapStack.Children.Add(chBtn);
            }
            chapScroll.Content = chapStack;
            tocTop.Children.Add(chapScroll);

            // Pada Pills
            if (_state.Padas.Count > 1)
            {
                var padaScroll = new ScrollViewer
                {
                    HorizontalScrollBarVisibility = ScrollBarVisibility.Auto,
                    VerticalScrollBarVisibility = ScrollBarVisibility.Disabled,
                    Margin = new Thickness(0, 0, 0, 6)
                };
                var padaStack = new StackPanel { Orientation = Orientation.Horizontal };
                foreach (var pada in _state.Padas)
                {
                    bool active = pada == _state.ActivePada;
                    var pBtn = UiHelpers.CreatePillButton(
                        pada,
                        pal,
                        active: active,
                        solid: active,
                        fontSize: 11.5,
                        weight: FontWeights.SemiBold,
                        padding: new Thickness(9, 4, 9, 4),
                        cornerRadius: new CornerRadius(999));
                    pBtn.Margin = new Thickness(0, 0, 6, 0);
                    var capturedPada = pada;
                    pBtn.Click += (_, _) =>
                    {
                        _state.SelectPada(capturedPada);
                        RenderAll();
                    };
                    padaStack.Children.Add(pBtn);
                }
                padaScroll.Content = padaStack;
                tocTop.Children.Add(padaScroll);
            }

            tocTop.Children.Add(new Border
            {
                Height = 1,
                Background = pal.Border,
                Margin = new Thickness(0, 4, 0, 8)
            });

            DockPanel.SetDock(tocTop, Dock.Top);
            tocDock.Children.Add(tocTop);

            var tocScroll = new ScrollViewer { VerticalScrollBarVisibility = ScrollBarVisibility.Auto };
            var tocList = new StackPanel { Orientation = Orientation.Vertical };
            _tocCards.Clear();
            foreach (var item in _state.GetVisibleToc())
            {
                bool active = item.EntryIndex == _state.ActiveEntryIndex;
                var itemStack = new StackPanel { Orientation = Orientation.Vertical };
                if (!string.IsNullOrEmpty(item.Adhikarana))
                {
                    itemStack.Children.Add(new TextBlock
                    {
                        Text = item.Adhikarana,
                        FontFamily = UiHelpers.DevaFont,
                        FontSize = 11.5,
                        FontWeight = FontWeights.Bold,
                        Foreground = pal.Accent,
                        TextWrapping = TextWrapping.Wrap
                    });
                }
                itemStack.Children.Add(new TextBlock
                {
                    Text = string.IsNullOrEmpty(item.Heading) ? item.EntryId : item.Heading,
                    FontFamily = UiHelpers.DevaFont,
                    FontSize = 13.5,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = pal.Text,
                    TextWrapping = TextWrapping.Wrap
                });
                if (!string.IsNullOrEmpty(item.MoolaPreview))
                {
                    itemStack.Children.Add(new TextBlock
                    {
                        Text = item.MoolaPreview,
                        FontFamily = UiHelpers.DevaFont,
                        FontSize = 12,
                        Foreground = pal.Muted,
                        TextTrimming = TextTrimming.CharacterEllipsis
                    });
                }

                var itemCard = new Border
                {
                    Background = active ? pal.AccentSoft : pal.Bg,
                    BorderBrush = active ? pal.Accent : pal.Border,
                    BorderThickness = new Thickness(1),
                    CornerRadius = new CornerRadius(8),
                    Padding = new Thickness(9),
                    Margin = new Thickness(0, 0, 0, 6),
                    Child = itemStack
                };
                var itemBtn = UiHelpers.CreatePlainButton(itemCard);
                var idx = item.EntryIndex;
                _tocCards[idx] = itemCard;
                itemBtn.Click += (_, _) =>
                {
                    _state.SelectEntry(idx);
                    UpdateActiveEntryHighlight(idx);
                };
                tocList.Children.Add(itemBtn);
            }
            tocScroll.Content = tocList;
            tocDock.Children.Add(tocScroll);

            var tocPane = new Border
            {
                Width = 280,
                Background = pal.Card,
                BorderBrush = pal.Border,
                BorderThickness = new Thickness(0, 0, 1, 0),
                Padding = new Thickness(10),
                Child = tocDock
            };
            DockPanel.SetDock(tocPane, Dock.Left);
            root.Children.Add(tocPane);
        }

        // Right Reader Workspace
        var workspace = new DockPanel();

        // Teeka Selector Bar
        if (book.TeekaOptions.Count > 0 && _state.ShowTeeka)
        {
            var tkStack = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
            tkStack.Children.Add(new TextBlock
            {
                Text = "व्याख्याः :",
                FontFamily = UiHelpers.DevaFont,
                FontSize = 12,
                FontWeight = FontWeights.SemiBold,
                Foreground = pal.Muted,
                VerticalAlignment = VerticalAlignment.Center,
                Margin = new Thickness(0, 0, 8, 0)
            });

            foreach (var opt in book.TeekaOptions)
            {
                bool active = opt.Id == _state.ActiveTeekaId;
                var optBtn = UiHelpers.CreatePillButton(
                    (active ? "✓ " : "") + opt.NameSa,
                    pal,
                    active: active,
                    solid: active,
                    fontSize: 12.5,
                    weight: FontWeights.SemiBold,
                    padding: new Thickness(12, 5, 12, 5),
                    cornerRadius: new CornerRadius(999));
                optBtn.Margin = new Thickness(0, 0, 8, 0);
                var optId = opt.Id;
                optBtn.Click += (_, _) =>
                {
                    _state.ActiveTeekaId = optId;
                    RenderAll();
                };
                tkStack.Children.Add(optBtn);
            }

            var tkScroll = new ScrollViewer
            {
                HorizontalScrollBarVisibility = ScrollBarVisibility.Auto,
                VerticalScrollBarVisibility = ScrollBarVisibility.Disabled,
                Content = tkStack
            };
            var tkBar = new Border
            {
                Background = pal.Card,
                BorderBrush = pal.Border,
                BorderThickness = new Thickness(0, 0, 0, 1),
                Padding = new Thickness(18, 8, 18, 8),
                Child = tkScroll
            };
            DockPanel.SetDock(tkBar, Dock.Top);
            workspace.Children.Add(tkBar);
        }

        // Pada / Section Bar
        if (_state.Padas.Count > 1 || (!string.IsNullOrEmpty(_state.ActivePada) && (_state.HasPrevSection() || _state.HasNextSection())))
        {
            var secDock = new DockPanel { LastChildFill = false };
            if (!string.IsNullOrEmpty(_state.ActivePada))
            {
                var padaLbl = new TextBlock
                {
                    Text = _state.ActivePada,
                    FontFamily = UiHelpers.DevaFont,
                    FontSize = 12.5,
                    FontWeight = FontWeights.Bold,
                    Foreground = pal.Accent,
                    VerticalAlignment = VerticalAlignment.Center
                };
                DockPanel.SetDock(padaLbl, Dock.Left);
                secDock.Children.Add(padaLbl);
            }

            var secBtns = new StackPanel { Orientation = Orientation.Horizontal };
            if (_state.HasPrevSection())
            {
                var prevSecBtn = UiHelpers.CreatePillButton(
                    book.Id == "brahmasutra" ? "↑ पूर्वः पादः" : "↑ पूर्वः विभागः",
                    pal,
                    active: false,
                    fontSize: 12,
                    weight: FontWeights.Bold);
                prevSecBtn.Margin = new Thickness(0, 0, 8, 0);
                prevSecBtn.Click += (_, _) => { _state.JumpToPrevSection(); RenderAll(); };
                secBtns.Children.Add(prevSecBtn);
            }
            if (_state.HasNextSection())
            {
                var nextSecBtn = UiHelpers.CreatePillButton(
                    book.Id == "brahmasutra" ? "अग्रिमः पादः ↓" : "अग्रिमः विभागः ↓",
                    pal,
                    active: true,
                    fontSize: 12,
                    weight: FontWeights.Bold);
                nextSecBtn.Click += (_, _) => { _state.JumpToNextSection(); RenderAll(); };
                secBtns.Children.Add(nextSecBtn);
            }
            DockPanel.SetDock(secBtns, Dock.Right);
            secDock.Children.Add(secBtns);

            var secBar = new Border
            {
                Background = pal.Card,
                BorderBrush = pal.Border,
                BorderThickness = new Thickness(0, 0, 0, 1),
                Padding = new Thickness(18, 6, 18, 6),
                Child = secDock
            };
            DockPanel.SetDock(secBar, Dock.Top);
            workspace.Children.Add(secBar);
        }

        // Entries ScrollView
        _entryCards.Clear();
        var entriesStack = new StackPanel { Orientation = Orientation.Vertical, Margin = new Thickness(20) };
        for (int i = 0; i < _state.Entries.Count; i++)
        {
            var entry = _state.Entries[i];
            var card = BuildEntryCard(entry, i, book, pal);
            _entryCards[entry.EntryIndex] = card;
            entriesStack.Children.Add(card);
        }

        // Bottom Prev / Next Bar
        var bottomNav = new DockPanel { LastChildFill = false, Margin = new Thickness(0, 8, 0, 0) };
        if (_state.HasPrevSection())
        {
            var label = _state.Padas.Count > 1
                ? (book.Id == "brahmasutra" ? "← पूर्वः पादः" : "← पूर्वः विभागः")
                : "← पूर्वः";
            var prevBtn = UiHelpers.CreatePillButton(label, pal, active: false, fontSize: 13, weight: FontWeights.Bold);
            prevBtn.Click += (_, _) => { _state.JumpToPrevSection(); RenderAll(); };
            DockPanel.SetDock(prevBtn, Dock.Left);
            bottomNav.Children.Add(prevBtn);
        }
        if (_state.HasNextSection())
        {
            var label = _state.Padas.Count > 1
                ? (book.Id == "brahmasutra" ? "अग्रिमः पादः →" : "अग्रिमः विभागः →")
                : "अग्रिमः →";
            var nextBtn = UiHelpers.CreatePillButton(label, pal, active: true, solid: true, fontSize: 13, weight: FontWeights.Bold);
            nextBtn.Click += (_, _) => { _state.JumpToNextSection(); RenderAll(); };
            DockPanel.SetDock(nextBtn, Dock.Right);
            bottomNav.Children.Add(nextBtn);
        }
        entriesStack.Children.Add(bottomNav);

        _readerScrollViewer = new ScrollViewer
        {
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            Content = entriesStack
        };
        workspace.Children.Add(_readerScrollViewer);
        root.Children.Add(workspace);

        return root;
    }

    private void UpdateActiveEntryHighlight(int newIdx)
    {
        var pal = CurrentPalette;
        if (_lastHighlightedEntryIndex >= 0 && _lastHighlightedEntryIndex != newIdx)
        {
            if (_entryCards.TryGetValue(_lastHighlightedEntryIndex, out var prevCard))
            {
                prevCard.BorderBrush = pal.Border;
                prevCard.BorderThickness = new Thickness(1);
            }
            if (_tocCards.TryGetValue(_lastHighlightedEntryIndex, out var prevToc))
            {
                prevToc.Background = pal.Bg;
                prevToc.BorderBrush = pal.Border;
            }
        }

        if (_entryCards.TryGetValue(newIdx, out var nextCard))
        {
            nextCard.BorderBrush = pal.Accent;
            nextCard.BorderThickness = new Thickness(2);
        }
        if (_tocCards.TryGetValue(newIdx, out var nextToc))
        {
            nextToc.Background = pal.AccentSoft;
            nextToc.BorderBrush = pal.Accent;
        }
        _lastHighlightedEntryIndex = newIdx;
    }

    private Border BuildEntryCard(EntryRecord entry, int entryPos, BookSummary book, WpfPalette pal)
    {
        bool isActive = entry.EntryIndex == _state.ActiveEntryIndex;
        bool isBookmarked = _state.IsBookmarked(entry);
        string teekaText = entry.Teekas.TryGetValue(_state.ActiveTeekaId, out var tv) ? tv : entry.Teeka;
        string teekaName = book.TeekaOptions.FirstOrDefault(o => o.Id == _state.ActiveTeekaId)?.NameSa ?? "टीका";

        bool showBh = _state.ShowBhashya && !string.IsNullOrEmpty(entry.Bhashya);
        bool showTk = _state.ShowTeeka && !string.IsNullOrEmpty(teekaText);

        var cardStack = new StackPanel { Orientation = Orientation.Vertical };

        // Card Header
        var hdrDock = new DockPanel { LastChildFill = false, Margin = new Thickness(0, 0, 0, 12) };
        var leftMeta = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };

        if (!string.IsNullOrEmpty(entry.Adhikarana))
        {
            var adhPanel = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
            adhPanel.Children.Add(new TextBlock
            {
                Text = entry.Adhikarana,
                FontFamily = UiHelpers.DevaFont,
                FontSize = 12,
                FontWeight = FontWeights.Bold,
                Foreground = pal.Accent,
                VerticalAlignment = VerticalAlignment.Center
            });
            if (_state.HasPrevAdhikarana(entryPos))
            {
                var up = UiHelpers.CreatePlainButton(new TextBlock
                {
                    Text = "↑",
                    FontFamily = UiHelpers.DevaFont,
                    FontSize = 12,
                    FontWeight = FontWeights.Bold,
                    Foreground = pal.Accent,
                    Margin = new Thickness(4, 0, 0, 0)
                });
                up.Click += (_, _) =>
                {
                    int prevChap = _state.ActiveChapterNum;
                    _state.JumpToPrevAdhikarana(entryPos);
                    if (_state.ActiveChapterNum == prevChap) UpdateActiveEntryHighlight(_state.ActiveEntryIndex);
                    else RenderAll();
                };
                adhPanel.Children.Add(up);
            }
            if (_state.HasNextAdhikarana(entryPos))
            {
                var dn = UiHelpers.CreatePlainButton(new TextBlock
                {
                    Text = "↓",
                    FontFamily = UiHelpers.DevaFont,
                    FontSize = 12,
                    FontWeight = FontWeights.Bold,
                    Foreground = pal.Accent,
                    Margin = new Thickness(4, 0, 0, 0)
                });
                dn.Click += (_, _) =>
                {
                    int prevChap = _state.ActiveChapterNum;
                    _state.JumpToNextAdhikarana(entryPos);
                    if (_state.ActiveChapterNum == prevChap) UpdateActiveEntryHighlight(_state.ActiveEntryIndex);
                    else RenderAll();
                };
                adhPanel.Children.Add(dn);
            }

            leftMeta.Children.Add(new Border
            {
                Background = pal.AccentSoft,
                CornerRadius = new CornerRadius(6),
                Padding = new Thickness(8, 3, 8, 3),
                Margin = new Thickness(0, 0, 8, 0),
                Child = adhPanel
            });
        }

        leftMeta.Children.Add(new TextBlock
        {
            Text = string.IsNullOrEmpty(entry.Heading) ? entry.EntryId : entry.Heading,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Accent,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 0, 4, 0)
        });

        if (_state.HasPrevEntry(entryPos))
        {
            var prevArrow = UiHelpers.CreatePillButton("↑", pal, active: true, fontSize: 12, weight: FontWeights.Bold, padding: new Thickness(5, 1, 5, 1), cornerRadius: new CornerRadius(4));
            prevArrow.Margin = new Thickness(2, 0, 2, 0);
            prevArrow.Click += (_, _) =>
            {
                int prevChap = _state.ActiveChapterNum;
                _state.JumpToPrevEntry(entryPos);
                if (_state.ActiveChapterNum == prevChap) UpdateActiveEntryHighlight(_state.ActiveEntryIndex);
                else RenderAll();
            };
            leftMeta.Children.Add(prevArrow);
        }
        if (_state.HasNextEntry(entryPos))
        {
            var nextArrow = UiHelpers.CreatePillButton("↓", pal, active: true, fontSize: 12, weight: FontWeights.Bold, padding: new Thickness(5, 1, 5, 1), cornerRadius: new CornerRadius(4));
            nextArrow.Margin = new Thickness(2, 0, 2, 0);
            nextArrow.Click += (_, _) =>
            {
                int prevChap = _state.ActiveChapterNum;
                _state.JumpToNextEntry(entryPos);
                if (_state.ActiveChapterNum == prevChap) UpdateActiveEntryHighlight(_state.ActiveEntryIndex);
                else RenderAll();
            };
            leftMeta.Children.Add(nextArrow);
        }

        DockPanel.SetDock(leftMeta, Dock.Left);
        hdrDock.Children.Add(leftMeta);

        var rightActions = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        var copyBtn = UiHelpers.CreatePillButton("⧉ प्रतिलिपिः", pal, active: false, fontSize: 12, weight: FontWeights.SemiBold);
        copyBtn.Margin = new Thickness(0, 0, 6, 0);
        copyBtn.Click += (_, _) =>
        {
            Clipboard.SetText(_state.FormatCitationText(entry));
            ShowToast($"प्रतिलिखितम् — {book.TitleSa}");
        };
        rightActions.Children.Add(copyBtn);

        var bmBtn = UiHelpers.CreatePillButton(isBookmarked ? "★" : "☆", pal, active: isBookmarked, fontSize: 14, weight: FontWeights.Bold);
        bmBtn.Click += (_, _) =>
        {
            bool added = _state.ToggleBookmark(entry);
            ShowToast(added ? "चिह्नितम्" : "चिह्नं निष्कासितम्");
            RenderAll();
        };
        rightActions.Children.Add(bmBtn);

        DockPanel.SetDock(rightActions, Dock.Right);
        hdrDock.Children.Add(rightActions);
        cardStack.Children.Add(hdrDock);

        // Moola
        if (_state.ShowMoola && !string.IsNullOrEmpty(entry.Moola))
        {
            var moolaEl = UiHelpers.CreateSelectableDevaText(
                entry.Moola,
                _state.Prefs.FontSize * 1.15,
                _state.Prefs.LineSpacing,
                FontWeights.SemiBold,
                pal.Text);
            moolaEl.Margin = new Thickness(0, 0, 0, 10);
            cardStack.Children.Add(moolaEl);

            cardStack.Children.Add(new Border
            {
                Height = 1,
                Background = pal.Border,
                Margin = new Thickness(0, 0, 0, 12)
            });
        }

        // Bhashya + Teeka
        if (_state.SideBySide && showBh && showTk)
        {
            var splitGrid = new Grid();
            splitGrid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
            splitGrid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(14) });
            splitGrid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });

            var bhBox = BuildBhashyaBox(entry, book, pal);
            Grid.SetColumn(bhBox, 0);
            var tkBox = BuildTeekaBox(teekaName, teekaText, pal);
            Grid.SetColumn(tkBox, 2);

            splitGrid.Children.Add(bhBox);
            splitGrid.Children.Add(tkBox);
            cardStack.Children.Add(splitGrid);
        }
        else
        {
            if (showBh)
            {
                var bhBox = BuildBhashyaBox(entry, book, pal);
                if (showTk) bhBox.Margin = new Thickness(0, 0, 0, 12);
                cardStack.Children.Add(bhBox);
            }
            if (showTk)
            {
                cardStack.Children.Add(BuildTeekaBox(teekaName, teekaText, pal));
            }
        }

        return new Border
        {
            Background = pal.Card,
            BorderBrush = isActive ? pal.Accent : pal.Border,
            BorderThickness = new Thickness(isActive ? 2 : 1),
            CornerRadius = new CornerRadius(16),
            Padding = new Thickness(20),
            Margin = new Thickness(0, 0, 0, 16),
            Child = cardStack
        };
    }

    private FrameworkElement BuildBhashyaBox(EntryRecord entry, BookSummary book, WpfPalette pal)
    {
        var stack = new StackPanel { Orientation = Orientation.Vertical };
        stack.Children.Add(new TextBlock
        {
            Text = $"॥ {book.ProseLabelSa} ॥",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Accent,
            Margin = new Thickness(0, 0, 0, 6)
        });
        stack.Children.Add(UiHelpers.CreateChunkedDevaText(
            entry.Bhashya,
            _state.Prefs.FontSize,
            _state.Prefs.LineSpacing,
            pal.Text));

        return new Border
        {
            Background = pal.BhashyaBg,
            BorderBrush = pal.AccentBorderSoft,
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(12),
            Padding = new Thickness(14),
            VerticalAlignment = VerticalAlignment.Top,
            Child = stack
        };
    }

    private FrameworkElement BuildTeekaBox(string teekaName, string teekaText, WpfPalette pal)
    {
        var stack = new StackPanel { Orientation = Orientation.Vertical };
        stack.Children.Add(new TextBlock
        {
            Text = $"॥ {teekaName} ॥",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Accent,
            Margin = new Thickness(0, 0, 0, 6)
        });
        stack.Children.Add(UiHelpers.CreateChunkedDevaText(
            teekaText,
            _state.Prefs.FontSize,
            _state.Prefs.LineSpacing,
            pal.Text));

        return new Border
        {
            Background = pal.Bg,
            BorderBrush = pal.Border,
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(12),
            Padding = new Thickness(14),
            VerticalAlignment = VerticalAlignment.Top,
            Child = stack
        };
    }

    private void RenderAaPopover(WpfPalette pal)
    {
        AaPopoverHost.Children.Clear();
        if (!_showAaPanel)
        {
            AaPopoverHost.Visibility = Visibility.Collapsed;
            return;
        }

        var stack = new StackPanel { Orientation = Orientation.Vertical };

        var hdr = new DockPanel { Margin = new Thickness(0, 0, 0, 12) };
        var title = new TextBlock
        {
            Text = "वर्णः अक्षरविन्यासश्च",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 14,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Text,
            VerticalAlignment = VerticalAlignment.Center
        };
        DockPanel.SetDock(title, Dock.Left);
        var closeBtn = UiHelpers.CreatePillButton("✕", pal, active: false);
        closeBtn.Click += (_, _) =>
        {
            _showAaPanel = false;
            RenderAaPopover(CurrentPalette);
        };
        DockPanel.SetDock(closeBtn, Dock.Right);
        hdr.Children.Add(closeBtn);
        hdr.Children.Add(title);
        stack.Children.Add(hdr);

        // Theme buttons
        var themeGrid = new UniformGrid { Columns = 4, Margin = new Thickness(0, 0, 0, 12) };
        foreach (var (lbl, mode) in new[] { ("स्वतः", "system"), ("पत्रम्", "sepia"), ("शुक्लम्", "light"), ("रात्रिः", "dark") })
        {
            bool active = _state.Prefs.ThemeMode == mode;
            var btn = UiHelpers.CreatePillButton(lbl, pal, active: active, solid: active, fontSize: 12.5, weight: FontWeights.SemiBold);
            btn.Margin = new Thickness(0, 0, 4, 0);
            var m = mode;
            btn.Click += (_, _) =>
            {
                _state.Prefs.ThemeMode = m;
                _state.SavePrefs();
                RenderAll();
            };
            themeGrid.Children.Add(btn);
        }
        stack.Children.Add(themeGrid);

        // Sepia Warmth
        if (_state.Prefs.ThemeMode == "sepia")
        {
            var warmthLabel = new TextBlock
            {
                Text = $"पत्रोष्णता : {SanskritFormat.ToDevaNum((int)Math.Round(_state.Prefs.SepiaWarmth * 100))}%",
                FontFamily = UiHelpers.DevaFont,
                FontSize = 12,
                Foreground = pal.Muted,
                Margin = new Thickness(0, 0, 0, 4)
            };
            var warmthSlider = new Slider
            {
                Minimum = 0,
                Maximum = 1,
                SmallChange = 0.05,
                LargeChange = 0.1,
                TickFrequency = 0.05,
                IsSnapToTickEnabled = true,
                Value = _state.Prefs.SepiaWarmth,
                Margin = new Thickness(0, 0, 0, 12)
            };
            warmthSlider.ValueChanged += (_, e) =>
            {
                _state.Prefs.SepiaWarmth = e.NewValue;
                _state.SavePrefs();
                RenderAll();
            };
            stack.Children.Add(warmthLabel);
            stack.Children.Add(warmthSlider);
        }

        // Font Size
        var fontLabel = new TextBlock
        {
            Text = $"अक्षरप्रमाणम् : {SanskritFormat.ToDevaNum((int)Math.Round(_state.Prefs.FontSize))}",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 12,
            Foreground = pal.Muted,
            Margin = new Thickness(0, 0, 0, 4)
        };
        var fontSlider = new Slider
        {
            Minimum = 14,
            Maximum = 30,
            SmallChange = 1,
            LargeChange = 2,
            TickFrequency = 1,
            IsSnapToTickEnabled = true,
            Value = _state.Prefs.FontSize,
            Margin = new Thickness(0, 0, 0, 12)
        };
        fontSlider.ValueChanged += (_, e) =>
        {
            _state.Prefs.FontSize = e.NewValue;
            _state.SavePrefs();
            RenderAll();
        };
        stack.Children.Add(fontLabel);
        stack.Children.Add(fontSlider);

        // Line Spacing
        var lineLabel = new TextBlock
        {
            Text = $"पङ्क्त्यन्तरम् : {SanskritFormat.ToDevaNum((int)Math.Round(_state.Prefs.LineSpacing))}",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 12,
            Foreground = pal.Muted,
            Margin = new Thickness(0, 0, 0, 4)
        };
        var lineSlider = new Slider
        {
            Minimum = 2,
            Maximum = 14,
            SmallChange = 1,
            LargeChange = 2,
            TickFrequency = 1,
            IsSnapToTickEnabled = true,
            Value = _state.Prefs.LineSpacing
        };
        lineSlider.ValueChanged += (_, e) =>
        {
            _state.Prefs.LineSpacing = e.NewValue;
            _state.SavePrefs();
            RenderAll();
        };
        stack.Children.Add(lineLabel);
        stack.Children.Add(lineSlider);

        var card = new Border
        {
            Width = 310,
            Background = pal.Card,
            BorderBrush = pal.Border,
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(14),
            Padding = new Thickness(16),
            Effect = new DropShadowEffect { Color = Colors.Black, Opacity = 0.25, BlurRadius = 16, ShadowDepth = 6, Direction = 270 },
            Child = stack
        };

        AaPopoverHost.Children.Add(card);
        AaPopoverHost.Visibility = Visibility.Visible;
    }

    private void RenderTour()
    {
        TourOverlayHost.Children.Clear();
        if (_state.TourStep is not int step || step < 0 || step >= TourSteps.Length)
        {
            TourOverlayHost.Visibility = Visibility.Collapsed;
            return;
        }

        var pal = CurrentPalette;
        var info = TourSteps[step];
        bool isLast = step + 1 >= TourSteps.Length;
        string pointer = (step == 0 || step == 5) ? "← " : "↑ ";

        var overlayGrid = new Grid();
        var backdrop = new Border
        {
            Background = new SolidColorBrush(Color.FromArgb(107, 0, 0, 0)),
            Cursor = Cursors.Arrow
        };
        backdrop.MouseLeftButtonUp += (_, _) =>
        {
            _state.NextTourStep();
            RenderAll();
        };
        overlayGrid.Children.Add(backdrop);

        var cardStack = new StackPanel { Orientation = Orientation.Vertical };

        var topHdr = new DockPanel { Margin = new Thickness(0, 0, 0, 10) };
        var stepText = new TextBlock
        {
            Text = $"{pointer}{SanskritFormat.ToDevaNum(step + 1)} / {SanskritFormat.ToDevaNum(TourSteps.Length)}",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Accent,
            VerticalAlignment = VerticalAlignment.Center
        };
        DockPanel.SetDock(stepText, Dock.Left);
        var skipBtn = UiHelpers.CreatePillButton("त्यजतु", pal, active: false, fontSize: 12.5, weight: FontWeights.SemiBold);
        skipBtn.Click += (_, _) =>
        {
            _state.SkipTour();
            RenderAll();
        };
        DockPanel.SetDock(skipBtn, Dock.Right);
        topHdr.Children.Add(skipBtn);
        topHdr.Children.Add(stepText);
        cardStack.Children.Add(topHdr);

        cardStack.Children.Add(new TextBlock
        {
            Text = info.Title,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 19,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Accent,
            Margin = new Thickness(0, 0, 0, 10)
        });

        cardStack.Children.Add(new TextBlock
        {
            Text = info.Desc,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 15,
            Foreground = pal.Text,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 0, 12)
        });

        var navRow = new DockPanel { LastChildFill = false };
        if (step > 0)
        {
            var prevBtn = UiHelpers.CreatePillButton("← पूर्वम्", pal, active: true, solid: true, fontSize: 13.5, weight: FontWeights.Bold);
            prevBtn.Click += (_, _) =>
            {
                _state.PrevTourStep();
                RenderTour();
            };
            DockPanel.SetDock(prevBtn, Dock.Left);
            navRow.Children.Add(prevBtn);
        }
        var nextBtn = UiHelpers.CreatePillButton(isLast ? "समाप्तम् ✓" : "अग्रिमम् →", pal, active: true, solid: true, fontSize: 13.5, weight: FontWeights.Bold);
        nextBtn.Click += (_, _) =>
        {
            _state.NextTourStep();
            RenderAll();
        };
        DockPanel.SetDock(nextBtn, Dock.Right);
        navRow.Children.Add(nextBtn);
        cardStack.Children.Add(navRow);

        var (hAlign, vAlign, margin) = step switch
        {
            0 => (HorizontalAlignment.Left, VerticalAlignment.Top, new Thickness(260, 72, 0, 0)),
            1 => (HorizontalAlignment.Right, VerticalAlignment.Top, new Thickness(0, 56, 185, 0)),
            2 => (HorizontalAlignment.Right, VerticalAlignment.Top, new Thickness(0, 56, 16, 0)),
            3 => (HorizontalAlignment.Left, VerticalAlignment.Top, new Thickness(268, 280, 0, 0)),
            4 => (HorizontalAlignment.Right, VerticalAlignment.Top, new Thickness(0, 56, 260, 0)),
            _ => (HorizontalAlignment.Left, VerticalAlignment.Bottom, new Thickness(260, 0, 0, 48))
        };

        var card = new Border
        {
            Width = 420,
            HorizontalAlignment = hAlign,
            VerticalAlignment = vAlign,
            Margin = margin,
            Background = pal.Card,
            BorderBrush = pal.Accent,
            BorderThickness = new Thickness(2),
            CornerRadius = new CornerRadius(16),
            Padding = new Thickness(20),
            Cursor = Cursors.Arrow,
            Effect = new DropShadowEffect { Color = Colors.Black, Opacity = 0.35, BlurRadius = 20, ShadowDepth = 8, Direction = 270 },
            Child = cardStack
        };

        overlayGrid.Children.Add(card);
        TourOverlayHost.Children.Add(overlayGrid);
        TourOverlayHost.Visibility = Visibility.Visible;
    }
}
