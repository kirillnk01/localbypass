using System.Threading;
using System.Windows;
using LocalBypassInstaller.Services;
using Localization = LocalBypassInstaller.Services.Localization;

namespace LocalBypassInstaller;

public partial class App : Application
{
    private Mutex? _singleInstanceMutex;

    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);

        AppSettings.Load();
        Localization.Initialize(AppSettings.Current.Language);
        ThemeManager.Initialize(AppSettings.Current.Theme);

        Localization.LanguageChanged += OnLanguageChanged;
        ThemeManager.ThemeChanged += OnThemeChanged;

        if (e.Args.Any(argument => string.Equals(argument, "--selftest", StringComparison.OrdinalIgnoreCase)))
        {
            ShutdownMode = ShutdownMode.OnExplicitShutdown;
            _ = RunSelfTestAsync();
            return;
        }

        _singleInstanceMutex = new Mutex(
            initiallyOwned: true,
            name: @"Local\LocalBypassSetup.SingleInstance",
            createdNew: out var createdNew);

        if (!createdNew)
        {
            MessageBox.Show(
                Localization.Get("AlreadyRunning"),
                Localization.Get("AppName"),
                MessageBoxButton.OK,
                MessageBoxImage.Information);
            Shutdown();
            return;
        }

        var window = new MainWindow();
        MainWindow = window;
        window.Show();
    }

    private static void OnLanguageChanged(object? sender, EventArgs e)
    {
        AppSettings.Current.Language = Localization.CurrentLanguage;
        AppSettings.SaveCurrent();
    }

    private static void OnThemeChanged(object? sender, EventArgs e)
    {
        AppSettings.Current.Theme = ThemeManager.CurrentTheme;
        AppSettings.SaveCurrent();
    }

    private async Task RunSelfTestAsync()
    {
        var exitCode = 1;
        try
        {
            exitCode = await SelfTest.RunAsync();
        }
        catch (Exception ex)
        {
            try
            {
                File.AppendAllText(
                    SelfTest.LogPath,
                    $"[{DateTime.Now:O}] FATAL: {ex}{Environment.NewLine}",
                    System.Text.Encoding.UTF8);
            }
            catch (Exception)
            {
                // Nothing else can be done.
            }
        }
        finally
        {
            Shutdown(exitCode);
        }
    }

    protected override void OnExit(ExitEventArgs e)
    {
        Localization.LanguageChanged -= OnLanguageChanged;
        ThemeManager.ThemeChanged -= OnThemeChanged;

        _singleInstanceMutex?.Dispose();
        _singleInstanceMutex = null;
        base.OnExit(e);
    }
}
