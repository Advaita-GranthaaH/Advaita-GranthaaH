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
    private readonly DispatcherTimer _savePrefsTimer;
    private bool _hasPendingPrefsSave;
    private bool _showAaPanel;
    private UniformGrid? _bookGrid;

    // Reader state & live controls (updated in-place without rebuilding the visual tree)
    private ReaderStyleState? _readerStyle;
    private ReaderCardContext? _readerCardContext;
    private ListBox? _entriesListBox;
    private List<object> _readerItems = [];
    private ListBox? _tocListBox;
    private List<ReaderTocItem> _tocItems = [];
    private Border? _tocPane;
    private Border? _teekaBar;
    private Button? _tocToggleBtn;
    private Button? _moolaToggleBtn;
    private Button? _bhashyaToggleBtn;
    private Button? _teekaToggleBtn;
    private Button? _sideToggleBtn;
    private readonly List<(string Id, string NameSa, Button Btn)> _teekaOptionBtns = [];
    private readonly List<Action<WpfPalette>> _readerPaletteUpdaters = [];

    // Aa Popover live controls (updated in-place so slider drags never lose capture)
    private Border? _aaCard;
    private TextBlock? _aaTitleText;
    private Button? _aaCloseBtn;
    private readonly List<(string Mode, Button Btn)> _aaThemeBtns = [];
    private bool _aaHasWarmthRow;
    private TextBlock? _warmthLabel;
    private Slider? _warmthSlider;
    private TextBlock? _fontLabel;
    private Slider? _fontSlider;
    private TextBlock? _lineLabel;
    private Slider? _lineSlider;
    private bool _syncingAaUi;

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

        _savePrefsTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(250) };
        _savePrefsTimer.Tick += (_, _) =>
        {
            _savePrefsTimer.Stop();
            if (_hasPendingPrefsSave)
            {
                _hasPendingPrefsSave = false;
                _state.SavePrefs();
            }
        };

        _state.ScrollToEntryRequested += OnScrollToEntryRequested;
        PreviewKeyDown += MainWindow_PreviewKeyDown;
        Closed += MainWindow_Closed;
        ScrollPeek.AttachHorizontalTouchpadScroll(this);

        RenderAll();
    }

    private void MainWindow_Closed(object? sender, EventArgs e)
    {
        _state.ScrollToEntryRequested -= OnScrollToEntryRequested;
        _toastTimer.Stop();
        _savePrefsTimer.Stop();
        if (_hasPendingPrefsSave)
        {
            _hasPendingPrefsSave = false;
            _state.SavePrefs();
        }
    }

    private void ScheduleSavePrefs()
    {
        _hasPendingPrefsSave = true;
        _savePrefsTimer.Stop();
        _savePrefsTimer.Start();
    }

    private WpfPalette CurrentPalette => WpfPalette.Resolve(_state.Prefs.ThemeMode, _state.Prefs.SepiaWarmth);

    private void MainWindow_PreviewKeyDown(object sender, KeyEventArgs e)
    {
        if (_state.TourStep is not null)
        {
            if (e.Key == Key.Left)
            {
                _state.PrevTourStep();
                UpdateAfterTourStepChanged();
                e.Handled = true;
                return;
            }
            if (e.Key == Key.Right)
            {
                _state.NextTourStep();
                UpdateAfterTourStepChanged();
                e.Handled = true;
                return;
            }
            if (e.Key == Key.Escape)
            {
                _state.SkipTour();
                UpdateAfterTourStepChanged();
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
                    ApplyThemeModeChange("sepia");
                    e.Handled = true;
                    break;
                case Key.D2:
                case Key.NumPad2:
                    ApplyThemeModeChange("light");
                    e.Handled = true;
                    break;
                case Key.D3:
                case Key.NumPad3:
                    ApplyThemeModeChange("dark");
                    e.Handled = true;
                    break;
                case Key.OemPlus:
                case Key.Add:
                    _state.Prefs.FontSize = Math.Min(30, _state.Prefs.FontSize + 1);
                    ScheduleSavePrefs();
                    ApplyTypographyChange();
                    e.Handled = true;
                    break;
                case Key.OemMinus:
                case Key.Subtract:
                    _state.Prefs.FontSize = Math.Max(14, _state.Prefs.FontSize - 1);
                    ScheduleSavePrefs();
                    ApplyTypographyChange();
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
        Dispatcher.BeginInvoke(DispatcherPriority.Loaded, () => ScrollReaderToEntry(entryIndex));
    }

    private void ScrollReaderToEntry(int entryIndex)
    {
        if (_entriesListBox is null || _readerItems.Count == 0) return;

        var target = _readerItems.OfType<ReaderEntryHeaderRow>().FirstOrDefault(x => x.EntryIndex == entryIndex);
        if (target is not null)
        {
            var scrollViewer = FindVisualChild<ScrollViewer>(_entriesListBox);
            if (target.Position == 0 && scrollViewer is not null)
            {
                scrollViewer.ScrollToTop();
            }
            else
            {
                _entriesListBox.ScrollIntoView(target);
                _entriesListBox.UpdateLayout();
                if (scrollViewer is not null &&
                    _entriesListBox.ItemContainerGenerator.ContainerFromItem(target) is FrameworkElement container)
                {
                    var pos = container.TransformToAncestor(scrollViewer).Transform(new Point(0, 0));
                    double desiredY = target.Position == 0 ? 0 : 12;
                    if (Math.Abs(pos.Y - desiredY) > 2)
                    {
                        scrollViewer.ScrollToVerticalOffset(Math.Max(0, scrollViewer.VerticalOffset + pos.Y - desiredY));
                    }
                }
            }
        }

        if (_tocListBox is not null)
        {
            var tocTarget = _tocItems.FirstOrDefault(t => t.Item.EntryIndex == entryIndex);
            if (tocTarget is not null)
            {
                _tocListBox.ScrollIntoView(tocTarget);
            }
        }
    }

    private int GetTopVisibleEntryIndex()
    {
        if (_entriesListBox is null) return _state.ActiveEntryIndex;
        var scrollViewer = FindVisualChild<ScrollViewer>(_entriesListBox);
        if (scrollViewer is null) return _state.ActiveEntryIndex;

        foreach (var item in _readerItems)
        {
            if (item is not IReaderEntryRow row) continue;
            if (_entriesListBox.ItemContainerGenerator.ContainerFromItem(item) is FrameworkElement fe)
            {
                var top = fe.TransformToAncestor(scrollViewer).Transform(new Point(0, 0)).Y;
                if (top + fe.ActualHeight > 24)
                {
                    return row.EntryIndex;
                }
            }
        }
        return _state.ActiveEntryIndex;
    }

    private static T? FindVisualChild<T>(DependencyObject parent) where T : DependencyObject
    {
        int count = VisualTreeHelper.GetChildrenCount(parent);
        for (int i = 0; i < count; i++)
        {
            var child = VisualTreeHelper.GetChild(parent, i);
            if (child is T typed) return typed;
            var found = FindVisualChild<T>(child);
            if (found is not null) return found;
        }
        return null;
    }

    private void RenderAll()
    {
        var pal = CurrentPalette;
        WpfPalette.ApplyScrollBrushes(pal);
        RootGrid.Background = pal.Bg;
        ContentHost.IsHitTestVisible = _state.TourStep is null;

        ResetReaderRefs();
        ContentHost.Children.Clear();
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

    private void ResetReaderRefs()
    {
        _readerStyle = null;
        _readerCardContext = null;
        _entriesListBox = null;
        _readerItems = [];
        _tocListBox = null;
        _tocItems = [];
        _tocPane = null;
        _teekaBar = null;
        _tocToggleBtn = null;
        _moolaToggleBtn = null;
        _bhashyaToggleBtn = null;
        _teekaToggleBtn = null;
        _sideToggleBtn = null;
        _teekaOptionBtns.Clear();
        _readerPaletteUpdaters.Clear();
    }

    private void UpdateAfterTourStepChanged()
    {
        ContentHost.IsHitTestVisible = _state.TourStep is null;
        if (_state.ActiveBook is null)
        {
            RenderAll();
        }
        else
        {
            RenderTour();
        }
    }

    private void ApplyThemeModeChange(string mode)
    {
        _state.Prefs.ThemeMode = mode;
        ScheduleSavePrefs();
        if (_state.ActiveBook is not null && _readerStyle is not null)
        {
            var pal = CurrentPalette;
            ApplyReaderPalette(pal);
            RenderAaPopover(pal);
        }
        else
        {
            RenderAll();
        }
    }

    private void ApplyTypographyChange()
    {
        if (_state.ActiveBook is not null && _readerStyle is not null)
        {
            _readerStyle.UpdateTypography(_state.Prefs.FontSize, _state.Prefs.LineSpacing);
            if (_showAaPanel)
            {
                SyncAaPopoverValues(CurrentPalette);
            }
        }
        else
        {
            var pal = CurrentPalette;
            if (_showAaPanel)
            {
                SyncAaPopoverValues(pal);
            }
        }
    }

    private void ApplyReaderPalette(WpfPalette pal)
    {
        WpfPalette.ApplyScrollBrushes(pal);
        RootGrid.Background = pal.Bg;
        _readerStyle?.UpdatePalette(pal);
        foreach (var updater in _readerPaletteUpdaters)
        {
            updater(pal);
        }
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
                CornerRadius = new CornerRadius(8),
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

        _readerStyle = new ReaderStyleState(
            pal,
            _state.Prefs.FontSize,
            _state.Prefs.LineSpacing,
            _state.ShowMoola,
            _state.ShowBhashya,
            _state.ShowTeeka,
            _state.SideBySide,
            _state.ActiveTeekaId,
            _state.ActiveEntryIndex);

        _readerCardContext = new ReaderCardContext
        {
            State = _state,
            Style = _readerStyle,
            NavigateInReader = NavigateInReader,
            ShowToast = ShowToast,
            JumpPrevSection = () => { _state.JumpToPrevSection(); RenderAll(); },
            JumpNextSection = () => { _state.JumpToNextSection(); RenderAll(); }
        };
        var cardContext = _readerCardContext;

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
        _readerPaletteUpdaters.Add(p => UiHelpers.UpdatePillButton(backBtn, null, p, active: false));
        leftGroup.Children.Add(backBtn);

        _tocToggleBtn = UiHelpers.CreatePillButton(_state.ShowToc ? "☰ सूचीं गोपयतु" : "☰ सूचीं दर्शयतु", pal, active: true);
        _tocToggleBtn.Margin = new Thickness(0, 0, 10, 0);
        _tocToggleBtn.Click += (_, _) =>
        {
            _state.ShowToc = !_state.ShowToc;
            if (_tocToggleBtn is not null)
            {
                UiHelpers.UpdatePillButton(_tocToggleBtn, _state.ShowToc ? "☰ सूचीं गोपयतु" : "☰ सूचीं दर्शयतु", CurrentPalette, active: true);
            }
            if (_tocPane is not null)
            {
                _tocPane.Visibility = _state.ShowToc ? Visibility.Visible : Visibility.Collapsed;
            }
        };
        _readerPaletteUpdaters.Add(p =>
        {
            if (_tocToggleBtn is not null) UiHelpers.UpdatePillButton(_tocToggleBtn, null, p, active: true);
        });
        leftGroup.Children.Add(_tocToggleBtn);

        var titleStack = new StackPanel { Orientation = Orientation.Vertical, VerticalAlignment = VerticalAlignment.Center };
        var bookTitleTb = new TextBlock
        {
            Text = book.TitleSa,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 15,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Text,
            TextTrimming = TextTrimming.CharacterEllipsis,
            MaxWidth = 260
        };
        var chapTitleTb = new TextBlock
        {
            Text = chapTitle,
            FontFamily = UiHelpers.DevaFont,
            FontSize = 12,
            Foreground = pal.Accent,
            TextTrimming = TextTrimming.CharacterEllipsis,
            MaxWidth = 260
        };
        _readerPaletteUpdaters.Add(p =>
        {
            bookTitleTb.Foreground = p.Text;
            chapTitleTb.Foreground = p.Accent;
        });
        titleStack.Children.Add(bookTitleTb);
        titleStack.Children.Add(chapTitleTb);
        leftGroup.Children.Add(titleStack);
        DockPanel.SetDock(leftGroup, Dock.Left);
        topDock.Children.Add(leftGroup);

        var rightGroup = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };

        _moolaToggleBtn = UiHelpers.CreatePillButton("मूलम्", pal, active: _state.ShowMoola);
        _moolaToggleBtn.Margin = new Thickness(0, 0, 6, 0);
        _moolaToggleBtn.Click += (_, _) =>
        {
            _state.ShowMoola = !_state.ShowMoola;
            SyncReaderSectionControls();
        };
        _readerPaletteUpdaters.Add(p =>
        {
            if (_moolaToggleBtn is not null) UiHelpers.UpdatePillButton(_moolaToggleBtn, null, p, active: _state.ShowMoola);
        });
        rightGroup.Children.Add(_moolaToggleBtn);

        _bhashyaToggleBtn = UiHelpers.CreatePillButton("भाष्यम्", pal, active: _state.ShowBhashya);
        _bhashyaToggleBtn.Margin = new Thickness(0, 0, 6, 0);
        _bhashyaToggleBtn.Click += (_, _) =>
        {
            _state.ShowBhashya = !_state.ShowBhashya;
            SyncReaderSectionControls();
        };
        _readerPaletteUpdaters.Add(p =>
        {
            if (_bhashyaToggleBtn is not null) UiHelpers.UpdatePillButton(_bhashyaToggleBtn, null, p, active: _state.ShowBhashya);
        });
        rightGroup.Children.Add(_bhashyaToggleBtn);

        if (book.TeekaOptions.Count > 0)
        {
            _teekaToggleBtn = UiHelpers.CreatePillButton("टीका", pal, active: _state.ShowTeeka);
            _teekaToggleBtn.Margin = new Thickness(0, 0, 6, 0);
            _teekaToggleBtn.Click += (_, _) =>
            {
                _state.ShowTeeka = !_state.ShowTeeka;
                SyncReaderSectionControls();
            };
            _readerPaletteUpdaters.Add(p =>
            {
                if (_teekaToggleBtn is not null) UiHelpers.UpdatePillButton(_teekaToggleBtn, null, p, active: _state.ShowTeeka);
            });
            rightGroup.Children.Add(_teekaToggleBtn);

            _sideToggleBtn = UiHelpers.CreatePillButton("पार्श्वे", pal, active: _state.SideBySide, solid: _state.SideBySide);
            _sideToggleBtn.Margin = new Thickness(0, 0, 6, 0);
            _sideToggleBtn.Click += (_, _) =>
            {
                _state.SideBySide = !_state.SideBySide;
                SyncReaderSectionControls();
            };
            _readerPaletteUpdaters.Add(p =>
            {
                if (_sideToggleBtn is not null) UiHelpers.UpdatePillButton(_sideToggleBtn, null, p, active: _state.SideBySide, solid: _state.SideBySide);
            });
            rightGroup.Children.Add(_sideToggleBtn);
        }

        var srchBtn = UiHelpers.CreatePillButton("🔍 अन्वेषणम्", pal, active: false);
        srchBtn.Margin = new Thickness(0, 0, 6, 0);
        srchBtn.Click += (_, _) => OpenSearchDialog();
        _readerPaletteUpdaters.Add(p => UiHelpers.UpdatePillButton(srchBtn, null, p, active: false));
        rightGroup.Children.Add(srchBtn);

        var refBtn = UiHelpers.CreatePillButton("⧉ सन्दर्भः", pal, active: false);
        refBtn.Margin = new Thickness(0, 0, 6, 0);
        refBtn.Click += (_, _) => _app.OpenNewMainWindow();
        _readerPaletteUpdaters.Add(p => UiHelpers.UpdatePillButton(refBtn, null, p, active: false));
        rightGroup.Children.Add(refBtn);

        var aaBtn = UiHelpers.CreatePillButton("अआ", pal, active: true, weight: FontWeights.Bold);
        aaBtn.Click += (_, _) =>
        {
            _showAaPanel = !_showAaPanel;
            RenderAaPopover(CurrentPalette);
        };
        _readerPaletteUpdaters.Add(p => UiHelpers.UpdatePillButton(aaBtn, null, p, active: true));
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
        _readerPaletteUpdaters.Add(p =>
        {
            topbar.Background = p.Card;
            topbar.BorderBrush = p.Border;
        });
        DockPanel.SetDock(topbar, Dock.Top);
        root.Children.Add(topbar);

        // Left TOC Pane (280px) - kept alive & toggled via Visibility
        var tocDock = new DockPanel();
        var tocTop = new StackPanel { Orientation = Orientation.Vertical };

        var tocHeaderText = new TextBlock
        {
            Text = "विषयसूची",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 13,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Accent,
            Margin = new Thickness(0, 0, 0, 8)
        };
        _readerPaletteUpdaters.Add(p => tocHeaderText.Foreground = p.Accent);
        tocTop.Children.Add(tocHeaderText);

        // Chapter Pills
        var chapScroll = new ScrollViewer
        {
            HorizontalScrollBarVisibility = ScrollBarVisibility.Auto,
            VerticalScrollBarVisibility = ScrollBarVisibility.Disabled,
            Padding = new Thickness(0, 0, 0, 9),
            Margin = new Thickness(0, 0, 0, 2)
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
            _readerPaletteUpdaters.Add(p => UiHelpers.UpdatePillButton(chBtn, null, p, active: num == _state.ActiveChapterNum));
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
                Padding = new Thickness(0, 0, 0, 9),
                Margin = new Thickness(0, 0, 0, 2)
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
                    padding: new Thickness(10, 4, 10, 4),
                    cornerRadius: new CornerRadius(10));
                pBtn.Margin = new Thickness(0, 0, 6, 0);
                var capturedPada = pada;
                pBtn.Click += (_, _) =>
                {
                    _state.SelectPada(capturedPada);
                    RenderAll();
                };
                _readerPaletteUpdaters.Add(p =>
                {
                    bool isAct = capturedPada == _state.ActivePada;
                    UiHelpers.UpdatePillButton(pBtn, null, p, active: isAct, solid: isAct);
                });
                padaStack.Children.Add(pBtn);
            }
            padaScroll.Content = padaStack;
            tocTop.Children.Add(padaScroll);
        }

        var tocDivider = new Border
        {
            Height = 1,
            Background = pal.Border,
            Margin = new Thickness(0, 4, 0, 8)
        };
        _readerPaletteUpdaters.Add(p => tocDivider.Background = p.Border);
        tocTop.Children.Add(tocDivider);

        DockPanel.SetDock(tocTop, Dock.Top);
        tocDock.Children.Add(tocTop);

        _tocItems = _state.GetVisibleToc().Select(t => new ReaderTocItem(t, cardContext)).ToList();
        _tocListBox = CreateVirtualizedListBox(typeof(ReaderTocCard));
        _tocListBox.ItemsSource = _tocItems;
        tocDock.Children.Add(_tocListBox);

        _tocPane = new Border
        {
            Width = 280,
            Background = pal.Card,
            BorderBrush = pal.Border,
            BorderThickness = new Thickness(0, 0, 1, 0),
            Padding = new Thickness(10, 10, 4, 10),
            Visibility = _state.ShowToc ? Visibility.Visible : Visibility.Collapsed,
            Child = tocDock
        };
        _readerPaletteUpdaters.Add(p =>
        {
            if (_tocPane is not null)
            {
                _tocPane.Background = p.Card;
                _tocPane.BorderBrush = p.Border;
            }
        });
        DockPanel.SetDock(_tocPane, Dock.Left);
        root.Children.Add(_tocPane);

        // Right Reader Workspace
        var workspace = new DockPanel();

        // Teeka Selector Bar
        if (book.TeekaOptions.Count > 0)
        {
            var tkStack = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
            var tkPrompt = new TextBlock
            {
                Text = "व्याख्याः :",
                FontFamily = UiHelpers.DevaFont,
                FontSize = 12,
                FontWeight = FontWeights.SemiBold,
                Foreground = pal.Muted,
                VerticalAlignment = VerticalAlignment.Center,
                Margin = new Thickness(0, 0, 8, 0)
            };
            _readerPaletteUpdaters.Add(p => tkPrompt.Foreground = p.Muted);
            tkStack.Children.Add(tkPrompt);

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
                    cornerRadius: new CornerRadius(10));
                optBtn.Margin = new Thickness(0, 0, 8, 0);
                var optId = opt.Id;
                optBtn.Click += (_, _) =>
                {
                    _state.ActiveTeekaId = optId;
                    SyncReaderSectionControls();
                };
                _teekaOptionBtns.Add((opt.Id, opt.NameSa, optBtn));
                tkStack.Children.Add(optBtn);
            }

            var tkScroll = new ScrollViewer
            {
                HorizontalScrollBarVisibility = ScrollBarVisibility.Auto,
                VerticalScrollBarVisibility = ScrollBarVisibility.Disabled,
                Padding = new Thickness(0, 0, 0, 9),
                Content = tkStack
            };
            _teekaBar = new Border
            {
                Background = pal.Card,
                BorderBrush = pal.Border,
                BorderThickness = new Thickness(0, 0, 0, 1),
                Padding = new Thickness(18, 8, 18, 1),
                Visibility = _state.ShowTeeka ? Visibility.Visible : Visibility.Collapsed,
                Child = tkScroll
            };
            _readerPaletteUpdaters.Add(p =>
            {
                if (_teekaBar is not null)
                {
                    _teekaBar.Background = p.Card;
                    _teekaBar.BorderBrush = p.Border;
                }
                foreach (var (id, name, btn) in _teekaOptionBtns)
                {
                    bool act = id == _state.ActiveTeekaId;
                    UiHelpers.UpdatePillButton(btn, (act ? "✓ " : "") + name, p, active: act, solid: act);
                }
            });
            DockPanel.SetDock(_teekaBar, Dock.Top);
            workspace.Children.Add(_teekaBar);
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
                _readerPaletteUpdaters.Add(p => padaLbl.Foreground = p.Accent);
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
                _readerPaletteUpdaters.Add(p => UiHelpers.UpdatePillButton(prevSecBtn, null, p, active: false));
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
                _readerPaletteUpdaters.Add(p => UiHelpers.UpdatePillButton(nextSecBtn, null, p, active: true));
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
            _readerPaletteUpdaters.Add(p =>
            {
                secBar.Background = p.Card;
                secBar.BorderBrush = p.Border;
            });
            DockPanel.SetDock(secBar, Dock.Top);
            workspace.Children.Add(secBar);
        }

        // Virtualized Sliced Entries ListBox
        _readerItems = BuildReaderRows(book, cardContext);

        _entriesListBox = CreateVirtualizedListBox(new ReaderItemTemplateSelector());
        _entriesListBox.ItemsSource = _readerItems;

        workspace.Children.Add(_entriesListBox);
        root.Children.Add(workspace);

        return root;
    }

    private List<object> BuildReaderRows(BookSummary book, ReaderCardContext ctx)
    {
        var rows = new List<object>(_state.Entries.Count * 2);
        string teekaId = _state.ActiveTeekaId;
        string teekaName = book.TeekaOptions.FirstOrDefault(o => o.Id == teekaId)?.NameSa ?? "टीका";
        string bhashyaTitle = book.ProseLabelSa;

        for (int i = 0; i < _state.Entries.Count; i++)
        {
            var entry = _state.Entries[i];
            string teekaText = entry.Teekas.TryGetValue(teekaId, out var tv) ? tv : entry.Teeka;
            bool showBh = _state.ShowBhashya && !string.IsNullOrEmpty(entry.Bhashya);
            bool showTk = _state.ShowTeeka && !string.IsNullOrEmpty(teekaText);
            bool hasBody = showBh || showTk;

            rows.Add(new ReaderEntryHeaderRow(entry, i, book, hasBody, ctx));
            if (!hasBody) continue;

            if (_state.SideBySide && showBh && showTk)
            {
                var bhSlices = ctx.GetSlices(entry.EntryIndex, "__bh__", entry.Bhashya);
                var tkSlices = ctx.GetSlices(entry.EntryIndex, teekaId, teekaText);
                int count = Math.Max(bhSlices.Count, tkSlices.Count);
                for (int r = 0; r < count; r++)
                {
                    var bh = r < bhSlices.Count ? bhSlices[r] : null;
                    var tk = r < tkSlices.Count ? tkSlices[r] : null;
                    rows.Add(new ReaderSplitSliceRow(
                        entry.EntryIndex,
                        bhashyaTitle,
                        bh,
                        IsFirstBhashya: r == 0,
                        IsLastBhashya: r == bhSlices.Count - 1,
                        teekaName,
                        tk,
                        IsFirstTeeka: r == 0,
                        IsLastTeeka: r == tkSlices.Count - 1,
                        ctx));
                }
            }
            else
            {
                if (showBh)
                {
                    var bhSlices = ctx.GetSlices(entry.EntryIndex, "__bh__", entry.Bhashya);
                    for (int r = 0; r < bhSlices.Count; r++)
                    {
                        bool isLast = r == bhSlices.Count - 1;
                        rows.Add(new ReaderProseSliceRow(
                            entry.EntryIndex,
                            IsBhashya: true,
                            bhashyaTitle,
                            bhSlices[r],
                            IsFirstInBox: r == 0,
                            IsLastInBox: isLast,
                            HasBottomGap: isLast && showTk,
                            ctx));
                    }
                }
                if (showTk)
                {
                    var tkSlices = ctx.GetSlices(entry.EntryIndex, teekaId, teekaText);
                    for (int r = 0; r < tkSlices.Count; r++)
                    {
                        rows.Add(new ReaderProseSliceRow(
                            entry.EntryIndex,
                            IsBhashya: false,
                            teekaName,
                            tkSlices[r],
                            IsFirstInBox: r == 0,
                            IsLastInBox: r == tkSlices.Count - 1,
                            HasBottomGap: false,
                            ctx));
                    }
                }
            }

            rows.Add(new ReaderEntryFooterRow(entry.EntryIndex, ctx));
        }

        if (_state.HasPrevSection() || _state.HasNextSection())
        {
            rows.Add(new ReaderNavFooterItem(book, ctx));
        }
        return rows;
    }

    private void SyncReaderSectionControls()
    {
        var pal = CurrentPalette;
        int anchorEntryIndex = GetTopVisibleEntryIndex();

        if (_moolaToggleBtn is not null) UiHelpers.UpdatePillButton(_moolaToggleBtn, null, pal, active: _state.ShowMoola);
        if (_bhashyaToggleBtn is not null) UiHelpers.UpdatePillButton(_bhashyaToggleBtn, null, pal, active: _state.ShowBhashya);
        if (_teekaToggleBtn is not null) UiHelpers.UpdatePillButton(_teekaToggleBtn, null, pal, active: _state.ShowTeeka);
        if (_sideToggleBtn is not null) UiHelpers.UpdatePillButton(_sideToggleBtn, null, pal, active: _state.SideBySide, solid: _state.SideBySide);
        if (_teekaBar is not null) _teekaBar.Visibility = _state.ShowTeeka ? Visibility.Visible : Visibility.Collapsed;

        foreach (var (id, name, btn) in _teekaOptionBtns)
        {
            bool act = id == _state.ActiveTeekaId;
            UiHelpers.UpdatePillButton(btn, (act ? "✓ " : "") + name, pal, active: act, solid: act);
        }

        _readerStyle?.UpdateSections(
            _state.ShowMoola,
            _state.ShowBhashya,
            _state.ShowTeeka,
            _state.SideBySide,
            _state.ActiveTeekaId);

        if (_entriesListBox is not null && _state.ActiveBook is { } book && _readerCardContext is not null)
        {
            _readerItems = BuildReaderRows(book, _readerCardContext);
            _entriesListBox.ItemsSource = _readerItems;
            ScrollReaderToEntry(anchorEntryIndex);
        }
    }

    private static ListBox CreateVirtualizedListBox(object templateOrSelector)
    {
        var lb = new ListBox
        {
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Padding = new Thickness(0),
            HorizontalContentAlignment = HorizontalAlignment.Stretch,
            SelectionMode = SelectionMode.Single
        };
        ScrollViewer.SetHorizontalScrollBarVisibility(lb, ScrollBarVisibility.Disabled);
        ScrollViewer.SetVerticalScrollBarVisibility(lb, ScrollBarVisibility.Auto);
        ScrollViewer.SetCanContentScroll(lb, true);
        VirtualizingPanel.SetIsVirtualizing(lb, true);
        VirtualizingPanel.SetVirtualizationMode(lb, VirtualizationMode.Recycling);
        VirtualizingPanel.SetScrollUnit(lb, ScrollUnit.Pixel);
        VirtualizingPanel.SetCacheLengthUnit(lb, VirtualizationCacheLengthUnit.Page);
        VirtualizingPanel.SetCacheLength(lb, new VirtualizationCacheLength(0.25, 0.5));

        var lbTemplate = new ControlTemplate(typeof(ListBox));
        var svFactory = new FrameworkElementFactory(typeof(ScrollViewer));
        svFactory.SetValue(Control.PaddingProperty, new Thickness(0));
        svFactory.SetValue(UIElement.FocusableProperty, false);
        svFactory.SetValue(ScrollViewer.CanContentScrollProperty, true);
        svFactory.SetValue(ScrollViewer.HorizontalScrollBarVisibilityProperty, ScrollBarVisibility.Disabled);
        svFactory.SetValue(ScrollViewer.VerticalScrollBarVisibilityProperty, ScrollBarVisibility.Auto);
        var itemsFactory = new FrameworkElementFactory(typeof(ItemsPresenter));
        svFactory.AppendChild(itemsFactory);
        lbTemplate.VisualTree = svFactory;
        lb.Template = lbTemplate;

        lb.ItemsPanel = new ItemsPanelTemplate(new FrameworkElementFactory(typeof(VirtualizingStackPanel)));

        var itemStyle = new Style(typeof(ListBoxItem));
        itemStyle.Setters.Add(new Setter(Control.BackgroundProperty, Brushes.Transparent));
        itemStyle.Setters.Add(new Setter(Control.BorderThicknessProperty, new Thickness(0)));
        itemStyle.Setters.Add(new Setter(Control.PaddingProperty, new Thickness(0)));
        itemStyle.Setters.Add(new Setter(Control.MarginProperty, new Thickness(0)));
        itemStyle.Setters.Add(new Setter(Control.HorizontalContentAlignmentProperty, HorizontalAlignment.Stretch));
        itemStyle.Setters.Add(new Setter(UIElement.FocusableProperty, false));
        var itemTemplate = new ControlTemplate(typeof(ListBoxItem));
        itemTemplate.VisualTree = new FrameworkElementFactory(typeof(ContentPresenter));
        itemStyle.Setters.Add(new Setter(Control.TemplateProperty, itemTemplate));
        lb.ItemContainerStyle = itemStyle;

        if (templateOrSelector is DataTemplateSelector selector)
        {
            lb.ItemTemplateSelector = selector;
        }
        else if (templateOrSelector is Type elementType)
        {
            var dt = new DataTemplate { VisualTree = new FrameworkElementFactory(elementType) };
            lb.ItemTemplate = dt;
        }

        return lb;
    }

    private void NavigateInReader(Action navigate)
    {
        int prevChap = _state.ActiveChapterNum;
        string prevPada = _state.ActivePada;
        navigate();
        if (_state.ActiveChapterNum == prevChap && _state.ActivePada == prevPada)
        {
            UpdateActiveEntryHighlight(_state.ActiveEntryIndex);
        }
        else
        {
            RenderAll();
        }
    }

    private void UpdateActiveEntryHighlight(int newIdx)
    {
        _readerStyle?.SetActiveEntryIndex(newIdx);
    }

    private void RenderAaPopover(WpfPalette pal)
    {
        if (!_showAaPanel)
        {
            AaPopoverHost.Visibility = Visibility.Collapsed;
            return;
        }

        bool needsWarmthRow = _state.Prefs.ThemeMode == "sepia";
        if (_aaCard is not null && AaPopoverHost.Children.Count > 0 && _aaHasWarmthRow == needsWarmthRow)
        {
            SyncAaPopoverValues(pal);
            AaPopoverHost.Visibility = Visibility.Visible;
            return;
        }

        AaPopoverHost.Children.Clear();
        _aaThemeBtns.Clear();
        _warmthLabel = null;
        _warmthSlider = null;
        _aaHasWarmthRow = needsWarmthRow;

        var stack = new StackPanel { Orientation = Orientation.Vertical };

        var hdr = new DockPanel { Margin = new Thickness(0, 0, 0, 12) };
        _aaTitleText = new TextBlock
        {
            Text = "वर्णः अक्षरविन्यासश्च",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 14,
            FontWeight = FontWeights.Bold,
            Foreground = pal.Text,
            VerticalAlignment = VerticalAlignment.Center
        };
        DockPanel.SetDock(_aaTitleText, Dock.Left);
        _aaCloseBtn = UiHelpers.CreatePillButton("✕", pal, active: false);
        _aaCloseBtn.Click += (_, _) =>
        {
            _showAaPanel = false;
            RenderAaPopover(CurrentPalette);
        };
        DockPanel.SetDock(_aaCloseBtn, Dock.Right);
        hdr.Children.Add(_aaCloseBtn);
        hdr.Children.Add(_aaTitleText);
        stack.Children.Add(hdr);

        // Theme buttons
        var themeGrid = new UniformGrid { Columns = 4, Margin = new Thickness(0, 0, 0, 12) };
        foreach (var (lbl, mode) in new[] { ("स्वतः", "system"), ("पत्रम्", "sepia"), ("शुक्लम्", "light"), ("रात्रिः", "dark") })
        {
            bool active = _state.Prefs.ThemeMode == mode;
            var btn = UiHelpers.CreatePillButton(lbl, pal, active: active, solid: active, fontSize: 12.5, weight: FontWeights.SemiBold);
            btn.Margin = new Thickness(0, 0, 4, 0);
            var m = mode;
            btn.Click += (_, _) => ApplyThemeModeChange(m);
            _aaThemeBtns.Add((mode, btn));
            themeGrid.Children.Add(btn);
        }
        stack.Children.Add(themeGrid);

        // Sepia Warmth
        if (needsWarmthRow)
        {
            _warmthLabel = new TextBlock
            {
                Text = $"पत्रोष्णता : {SanskritFormat.ToDevaNum((int)Math.Round(_state.Prefs.SepiaWarmth * 100))}%",
                FontFamily = UiHelpers.DevaFont,
                FontSize = 12,
                Foreground = pal.Muted,
                Margin = new Thickness(0, 0, 0, 4)
            };
            _warmthSlider = new Slider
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
            _warmthSlider.ValueChanged += (_, e) =>
            {
                if (_syncingAaUi) return;
                _state.Prefs.SepiaWarmth = e.NewValue;
                ScheduleSavePrefs();
                var nextPal = CurrentPalette;
                if (_state.ActiveBook is not null && _readerStyle is not null)
                {
                    ApplyReaderPalette(nextPal);
                    SyncAaPopoverValues(nextPal);
                }
                else
                {
                    WpfPalette.ApplyScrollBrushes(nextPal);
                    RootGrid.Background = nextPal.Bg;
                    ContentHost.Children.Clear();
                    ContentHost.Children.Add(BuildLibraryView(nextPal));
                    SyncAaPopoverValues(nextPal);
                }
            };
            stack.Children.Add(_warmthLabel);
            stack.Children.Add(_warmthSlider);
        }

        // Font Size
        _fontLabel = new TextBlock
        {
            Text = $"अक्षरप्रमाणम् : {SanskritFormat.ToDevaNum((int)Math.Round(_state.Prefs.FontSize))}",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 12,
            Foreground = pal.Muted,
            Margin = new Thickness(0, 0, 0, 4)
        };
        _fontSlider = new Slider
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
        _fontSlider.ValueChanged += (_, e) =>
        {
            if (_syncingAaUi) return;
            _state.Prefs.FontSize = e.NewValue;
            ScheduleSavePrefs();
            ApplyTypographyChange();
        };
        stack.Children.Add(_fontLabel);
        stack.Children.Add(_fontSlider);

        // Line Spacing
        _lineLabel = new TextBlock
        {
            Text = $"पङ्क्त्यन्तरम् : {SanskritFormat.ToDevaNum((int)Math.Round(_state.Prefs.LineSpacing))}",
            FontFamily = UiHelpers.DevaFont,
            FontSize = 12,
            Foreground = pal.Muted,
            Margin = new Thickness(0, 0, 0, 4)
        };
        _lineSlider = new Slider
        {
            Minimum = 2,
            Maximum = 14,
            SmallChange = 1,
            LargeChange = 2,
            TickFrequency = 1,
            IsSnapToTickEnabled = true,
            Value = _state.Prefs.LineSpacing
        };
        _lineSlider.ValueChanged += (_, e) =>
        {
            if (_syncingAaUi) return;
            _state.Prefs.LineSpacing = e.NewValue;
            ScheduleSavePrefs();
            ApplyTypographyChange();
        };
        stack.Children.Add(_lineLabel);
        stack.Children.Add(_lineSlider);

        _aaCard = new Border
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

        AaPopoverHost.Children.Add(_aaCard);
        AaPopoverHost.Visibility = Visibility.Visible;
    }

    private void SyncAaPopoverValues(WpfPalette pal)
    {
        if (_aaCard is null) return;
        _syncingAaUi = true;
        try
        {
            _aaCard.Background = pal.Card;
            _aaCard.BorderBrush = pal.Border;
            if (_aaTitleText is not null) _aaTitleText.Foreground = pal.Text;
            if (_aaCloseBtn is not null) UiHelpers.UpdatePillButton(_aaCloseBtn, null, pal, active: false);
            foreach (var (mode, btn) in _aaThemeBtns)
            {
                bool active = _state.Prefs.ThemeMode == mode;
                UiHelpers.UpdatePillButton(btn, null, pal, active: active, solid: active);
            }
            if (_warmthLabel is not null)
            {
                _warmthLabel.Foreground = pal.Muted;
                _warmthLabel.Text = $"पत्रोष्णता : {SanskritFormat.ToDevaNum((int)Math.Round(_state.Prefs.SepiaWarmth * 100))}%";
            }
            if (_warmthSlider is not null) _warmthSlider.Value = _state.Prefs.SepiaWarmth;
            if (_fontLabel is not null)
            {
                _fontLabel.Foreground = pal.Muted;
                _fontLabel.Text = $"अक्षरप्रमाणम् : {SanskritFormat.ToDevaNum((int)Math.Round(_state.Prefs.FontSize))}";
            }
            if (_fontSlider is not null) _fontSlider.Value = _state.Prefs.FontSize;
            if (_lineLabel is not null)
            {
                _lineLabel.Foreground = pal.Muted;
                _lineLabel.Text = $"पङ्क्त्यन्तरम् : {SanskritFormat.ToDevaNum((int)Math.Round(_state.Prefs.LineSpacing))}";
            }
            if (_lineSlider is not null) _lineSlider.Value = _state.Prefs.LineSpacing;
        }
        finally
        {
            _syncingAaUi = false;
        }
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
            UpdateAfterTourStepChanged();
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
            UpdateAfterTourStepChanged();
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
                UpdateAfterTourStepChanged();
            };
            DockPanel.SetDock(prevBtn, Dock.Left);
            navRow.Children.Add(prevBtn);
        }
        var nextBtn = UiHelpers.CreatePillButton(isLast ? "समाप्तम् ✓" : "अग्रिमम् →", pal, active: true, solid: true, fontSize: 13.5, weight: FontWeights.Bold);
        nextBtn.Click += (_, _) =>
        {
            _state.NextTourStep();
            UpdateAfterTourStepChanged();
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
