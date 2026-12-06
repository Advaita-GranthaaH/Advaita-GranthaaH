using System.Windows;
using AdvaitaGranthaaH.Core;

namespace AdvaitaGranthaaH.Wpf;

public partial class App : Application
{
    private AppDatabase? _sharedDb;

    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        _sharedDb = new AppDatabase();
        OpenNewMainWindow();
    }

    public void OpenNewMainWindow()
    {
        if (_sharedDb is null) return;
        var state = new AppState(_sharedDb);
        var win = new MainWindow(state, this);
        win.Show();
    }

    protected override void OnExit(ExitEventArgs e)
    {
        _sharedDb?.Dispose();
        base.OnExit(e);
    }
}
