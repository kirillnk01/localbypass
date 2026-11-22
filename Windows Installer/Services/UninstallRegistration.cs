using System.Reflection;
using System.Text;
using Microsoft.Win32;

namespace LocalBypassInstaller.Services;

public static class UninstallRegistration
{
    public static void Register()
    {
        Directory.CreateDirectory(AppPaths.InstallDirectory);
        File.WriteAllText(
            AppPaths.UninstallScriptPath,
            BuildUninstallScript(),
            new UTF8Encoding(encoderShouldEmitUTF8Identifier: true));

        try
        {
            using var key = Registry.CurrentUser.CreateSubKey(AppPaths.UninstallRegistryKey, writable: true)
                            ?? throw new LocalizedInstallerException("ErrorRegistryOpen");

            var version = Assembly.GetExecutingAssembly().GetName().Version?.ToString(3) ?? "1.0.0";
            var powershell = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.System),
                "WindowsPowerShell",
                "v1.0",
                "powershell.exe");

            if (!File.Exists(powershell))
            {
                powershell = "powershell.exe";
            }

            var uninstallCommand =
                $"\"{powershell}\" -NoProfile -ExecutionPolicy Bypass -File \"{AppPaths.UninstallScriptPath}\"";

            key.SetValue("DisplayName", AppPaths.AppDisplayName, RegistryValueKind.String);
            key.SetValue("DisplayVersion", version, RegistryValueKind.String);
            key.SetValue("Publisher", "LocalBypass", RegistryValueKind.String);
            key.SetValue("Comments", Localization.Get("AppComments"), RegistryValueKind.String);
            key.SetValue("InstallLocation", AppPaths.InstallDirectory, RegistryValueKind.String);
            key.SetValue(
                "DisplayIcon",
                (File.Exists(AppPaths.AppIconPath) ? AppPaths.AppIconPath : AppPaths.AppExePath) + ",0",
                RegistryValueKind.String);
            key.SetValue("UninstallString", uninstallCommand, RegistryValueKind.String);
            key.SetValue("QuietUninstallString", uninstallCommand + " -Quiet", RegistryValueKind.String);
            key.SetValue("InstallDate", DateTime.Now.ToString("yyyyMMdd"), RegistryValueKind.String);
            key.SetValue("NoModify", 1, RegistryValueKind.DWord);
            key.SetValue("NoRepair", 1, RegistryValueKind.DWord);
            key.SetValue("EstimatedSize", GetEstimatedSizeKb(), RegistryValueKind.DWord);
        }
        catch (InstallerException)
        {
            throw;
        }
        catch (Exception ex)
        {
            throw new LocalizedInstallerException("ErrorRegistry", ex);
        }
    }

    private static int GetEstimatedSizeKb()
    {
        try
        {
            var bytes = Directory
                .EnumerateFiles(AppPaths.InstallDirectory, "*", SearchOption.AllDirectories)
                .Sum(file =>
                {
                    try
                    {
                        return new FileInfo(file).Length;
                    }
                    catch (Exception)
                    {
                        return 0L;
                    }
                });

            return (int)Math.Min(int.MaxValue, Math.Max(1, bytes / 1024));
        }
        catch (Exception)
        {
            return 1;
        }
    }

    private static string BuildUninstallScript()
    {
        var uninstallMessage = Localization.Get("UninstallDone").Replace("'", "''");

        return $$"""
               param([switch]$Quiet)

               $ErrorActionPreference = 'SilentlyContinue'
               $installDir = Split-Path -Parent $MyInvocation.MyCommand.Path
               $desktop = [Environment]::GetFolderPath('DesktopDirectory')
               $startMenu = [Environment]::GetFolderPath('Programs')

               Get-Process -Name 'LocalBypass', 'byedpi', 'tgwsproxy' | Stop-Process -Force
               Start-Sleep -Milliseconds 500

               Remove-Item -LiteralPath (Join-Path $desktop 'LocalBypass.lnk') -Force
               Remove-Item -LiteralPath (Join-Path $startMenu 'LocalBypass.lnk') -Force
               Remove-Item -LiteralPath 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\LocalBypass' -Recurse -Force

               if (-not $Quiet) {
                   Add-Type -AssemblyName System.Windows.Forms
                   [System.Windows.Forms.MessageBox]::Show(
                       '{{uninstallMessage}}',
                       'LocalBypass',
                       [System.Windows.Forms.MessageBoxButtons]::OK,
                       [System.Windows.Forms.MessageBoxIcon]::Information
                   ) | Out-Null
               }

               $cleanup = 'timeout /t 2 /nobreak >nul & rmdir /s /q "' + $installDir + '"'
               Start-Process -WindowStyle Hidden -FilePath $env:ComSpec -ArgumentList '/c', $cleanup
               """;
    }
}
