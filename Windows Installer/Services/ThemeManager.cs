using System.Windows;

namespace LocalBypassInstaller.Services;

public enum AppTheme
{
    Light = 0,
    Dark = 1
}

/// <summary>
/// Swaps the Material 3 palette dictionary at runtime. Styles and views use
/// DynamicResource for colors, so existing windows update without recreation.
/// </summary>
public static class ThemeManager
{
    private static AppTheme _current = AppTheme.Light;

    public static AppTheme CurrentTheme => _current;

    public static event EventHandler? ThemeChanged;

    public static void Initialize(AppTheme theme)
    {
        _current = theme;
        ApplyDictionary(theme);
    }

    public static void SetTheme(AppTheme theme)
    {
        if (theme == _current)
        {
            return;
        }

        _current = theme;
        ApplyDictionary(theme);
        ThemeChanged?.Invoke(null, EventArgs.Empty);
    }

    public static void Toggle()
    {
        SetTheme(_current == AppTheme.Light ? AppTheme.Dark : AppTheme.Light);
    }

    private static void ApplyDictionary(AppTheme theme)
    {
        var app = Application.Current;
        if (app is null)
        {
            return;
        }

        var merged = app.Resources.MergedDictionaries;
        var existing = merged.FirstOrDefault(
            dictionary => dictionary.Source?.OriginalString.Contains("Palette.", StringComparison.OrdinalIgnoreCase) == true);

        var assemblyName = typeof(ThemeManager).Assembly.GetName().Name;
        var source = new Uri(
            $"pack://application:,,,/{assemblyName};component/Styles/Palette.{(theme == AppTheme.Dark ? "Dark" : "Light")}.xaml",
            UriKind.Absolute);
        var dictionary = new ResourceDictionary { Source = source };

        if (existing is null)
        {
            merged.Insert(0, dictionary);
            return;
        }

        var index = merged.IndexOf(existing);
        merged[index] = dictionary;
    }
}
