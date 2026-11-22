using System.Runtime.InteropServices;
using Microsoft.Win32;

namespace LocalBypassInstaller.Services;

/// <summary>
/// Small helpers for the user environment. The installed application looks for
/// <c>LOCALBYPASS_PYTHON</c> first, so writing it here makes Python detection
/// reliable even before Explorer has picked up a refreshed PATH.
/// </summary>
public static class EnvironmentHelper
{
    public const string PythonOverrideVariable = "LOCALBYPASS_PYTHON";

    private static readonly IntPtr HwndBroadcast = new(0xffff);
    private const int WmSettingChange = 0x001A;
    private const int SmtoAbortIfHung = 0x0002;

    [DllImport("user32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern IntPtr SendMessageTimeout(
        IntPtr hWnd,
        int msg,
        IntPtr wParam,
        string lParam,
        int flags,
        int timeout,
        out IntPtr result);

    public static string? GetUserVariable(string name)
    {
        try
        {
            using var key = Registry.CurrentUser.OpenSubKey("Environment");
            return key?.GetValue(name) as string;
        }
        catch (Exception)
        {
            return null;
        }
    }

    public static void SetUserVariable(string name, string value)
    {
        try
        {
            using (var key = Registry.CurrentUser.CreateSubKey("Environment", writable: true))
            {
                key?.SetValue(name, value, RegistryValueKind.String);
            }

            Environment.SetEnvironmentVariable(name, value, EnvironmentVariableTarget.Process);
            BroadcastEnvironmentChange();
        }
        catch (Exception)
        {
            // Environment tweaks are a convenience; never fail the install over them.
        }
    }

    public static void BroadcastEnvironmentChange()
    {
        try
        {
            _ = SendMessageTimeout(
                HwndBroadcast,
                WmSettingChange,
                IntPtr.Zero,
                "Environment",
                SmtoAbortIfHung,
                3000,
                out _);
        }
        catch (Exception)
        {
            // Best effort.
        }
    }
}
