using System.Globalization;
using System.Text.Json;
using System.Text.Json.Serialization;
using Microsoft.Win32;

namespace LocalBypassInstaller.Services;

public sealed class AppSettings
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        WriteIndented = true,
        Converters = { new JsonStringEnumConverter() }
    };

    public AppLanguage Language { get; set; } = DetectLanguage();

    public AppTheme Theme { get; set; } = DetectTheme();

    public static AppSettings Current { get; private set; } = new();

    public static string SettingsPath => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
        "LocalBypassSetup",
        "settings.json");

    public static void Load()
    {
        Current = Read();
    }

    public static void SaveCurrent()
    {
        Current.Save();
    }

    public void Save()
    {
        try
        {
            var directory = Path.GetDirectoryName(SettingsPath);
            if (!string.IsNullOrEmpty(directory))
            {
                Directory.CreateDirectory(directory);
            }

            File.WriteAllText(SettingsPath, JsonSerializer.Serialize(this, JsonOptions));
        }
        catch (Exception)
        {
            // Settings are a convenience; never break the installer over them.
        }
    }

    private static AppSettings Read()
    {
        try
        {
            if (!File.Exists(SettingsPath))
            {
                return new AppSettings();
            }

            var json = File.ReadAllText(SettingsPath);
            var settings = JsonSerializer.Deserialize<AppSettings>(json, JsonOptions);
            return settings ?? new AppSettings();
        }
        catch (Exception)
        {
            return new AppSettings();
        }
    }

    private static AppLanguage DetectLanguage()
    {
        var language = CultureInfo.CurrentUICulture.TwoLetterISOLanguageName;
        return language is "ru" or "uk" or "be" or "kk"
            ? AppLanguage.Russian
            : AppLanguage.English;
    }

    private static AppTheme DetectTheme()
    {
        try
        {
            using var key = Registry.CurrentUser.OpenSubKey(
                @"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize");
            if (key?.GetValue("AppsUseLightTheme") is int useLightTheme && useLightTheme == 0)
            {
                return AppTheme.Dark;
            }
        }
        catch (Exception)
        {
            // Registry access can be restricted; fall back to light.
        }

        return AppTheme.Light;
    }
}
