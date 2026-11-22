namespace LocalBypassInstaller.Services;

public static class AppPaths
{
    public const string AppDisplayName = "LocalBypass";
    public const string AppExeName = "LocalBypass.exe";
    public const string AppIconName = "LocalBypass.ico";
    public const string UninstallScriptName = "Uninstall.ps1";
    public const string UninstallRegistryKey = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\LocalBypass";

    private static readonly string ResolvedInstallDirectory = ResolveInstallDirectory();

    public static string InstallDirectory => ResolvedInstallDirectory;

    public static string AppExePath => Path.Combine(InstallDirectory, AppExeName);

    public static string AppIconPath => Path.Combine(InstallDirectory, AppIconName);

    public static string UninstallScriptPath => Path.Combine(InstallDirectory, UninstallScriptName);

    public static string DesktopShortcutPath =>
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), AppDisplayName + ".lnk");

    public static string StartMenuShortcutPath =>
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), AppDisplayName + ".lnk");

    public static string TempDirectory => Path.Combine(Path.GetTempPath(), "LocalBypassSetup");

    public static string CacheDirectory => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
        "LocalBypassSetup",
        "cache");

    public static string DisplayInstallPath => @"%LOCALAPPDATA%\Programs\LocalBypass";

    public static bool IsInstalled()
    {
        // A directory left over from an interrupted install must not turn the
        // first run into an "update". Only a real launcher counts as installed.
        try
        {
            return File.Exists(AppExePath);
        }
        catch (Exception)
        {
            return false;
        }
    }

    private static string ResolveInstallDirectory()
    {
        // Optional override is useful for portable installs and for automated UI tests.
        var overridePath = Environment.GetEnvironmentVariable("LOCALBYPASS_SETUP_INSTALL_DIR");
        if (!string.IsNullOrWhiteSpace(overridePath))
        {
            try
            {
                return Path.GetFullPath(Environment.ExpandEnvironmentVariables(overridePath));
            }
            catch (Exception)
            {
                // Fall through to the standard location.
            }
        }

        return Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "Programs",
            "LocalBypass");
    }
}
