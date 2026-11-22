using System.Text;

namespace LocalBypassInstaller.Services;

public static class SelfTest
{
    public static string LogPath => Path.Combine(Path.GetTempPath(), "LocalBypassSetup.selftest.log");

    public static async Task<int> RunAsync()
    {
        var lines = new List<string>();

        void Log(string message)
        {
            lines.Add($"[{DateTime.Now:HH:mm:ss}] {message}");
        }

        try
        {
            Log("LocalBypass Setup self-test started.");
            Log($"Assembly: {typeof(SelfTest).Assembly.GetName().Name} {typeof(SelfTest).Assembly.GetName().Version}");

            using (var probe = EmbeddedAppArchive.Open())
            {
                Log($"Embedded app.zip: {probe.Length:N0} bytes, seekable={probe.CanSeek}");
            }

            var info = EmbeddedAppArchive.ReadInfo();
            Log($"Archive contains {info.Files} files, {info.Bytes:N0} bytes.");
            if (info.Files < 10 || info.Bytes < 1_000_000)
            {
                throw new InvalidOperationException("Embedded archive looks incomplete.");
            }

            var sandbox = Path.Combine(
                Path.GetTempPath(),
                "LocalBypassSetup_SelfTest_" + Guid.NewGuid().ToString("N"));

            try
            {
                Log($"Sandbox: {sandbox}");
                await EmbeddedAppArchive.ExtractAsync(sandbox, null, CancellationToken.None);

                // jpackage bundles launch through LocalBypass.exe and load the JVM from
                // runtime\bin\java.dll, so java.exe is intentionally absent here.
                var requiredFiles = new[]
                {
                    Path.Combine(sandbox, "LocalBypass.exe"),
                    Path.Combine(sandbox, "LocalBypass.ico"),
                    Path.Combine(sandbox, "app", "LocalBypass.cfg"),
                    Path.Combine(sandbox, "runtime", "release")
                };

                foreach (var required in requiredFiles)
                {
                    if (!File.Exists(required))
                    {
                        throw new InvalidOperationException("Missing extracted file: " + required);
                    }

                    Log("OK " + Path.GetRelativePath(sandbox, required));
                }

                var runtimeBin = Path.Combine(sandbox, "runtime", "bin");
                var javaRuntime = new[]
                    {
                        Path.Combine(runtimeBin, "java.dll"),
                        Path.Combine(runtimeBin, "java.exe")
                    }
                    .FirstOrDefault(File.Exists);

                if (javaRuntime is null)
                {
                    throw new InvalidOperationException(
                        "Missing JVM runtime in runtime\\bin (java.dll or java.exe).");
                }

                Log("OK " + Path.GetRelativePath(sandbox, javaRuntime));

                var jarCount = Directory.GetFiles(
                        Path.Combine(sandbox, "app"),
                        "*.jar",
                        SearchOption.TopDirectoryOnly)
                    .Length;
                if (jarCount == 0)
                {
                    throw new InvalidOperationException("The application bundle contains no JAR files.");
                }

                Log($"OK app JARs: {jarCount}");

                var fileCountBefore = Directory.GetFiles(sandbox, "*", SearchOption.AllDirectories).Length;
                Log($"Extracted files: {fileCountBefore}");

                await EmbeddedAppArchive.ExtractAsync(sandbox, null, CancellationToken.None);
                var fileCountAfter = Directory.GetFiles(sandbox, "*", SearchOption.AllDirectories).Length;
                if (fileCountBefore != fileCountAfter)
                {
                    throw new InvalidOperationException("Overwrite extraction changed the file count.");
                }

                Log("Overwrite extraction OK.");

                var shortcutPath = Path.Combine(sandbox, "LocalBypass Test.lnk");
                ShortcutHelper.CreateShortcut(
                    shortcutPath,
                    Path.Combine(sandbox, "LocalBypass.exe"),
                    sandbox,
                    Path.Combine(sandbox, "LocalBypass.ico"));

                if (!File.Exists(shortcutPath))
                {
                    throw new InvalidOperationException("Shortcut was not created.");
                }

                File.Delete(shortcutPath);
                Log("Shortcut creation OK.");

                var python = await PythonManager.FindAsync(message => Log("Python: " + message), CancellationToken.None);
                if (python is null)
                {
                    Log("WARNING: Python 3.9+ not found; the GUI would offer to install Python 3.12.");
                }
                else
                {
                    Log($"Python {python.DisplayVersion} at {python.FileName} {string.Join(' ', python.PrefixArguments)}");
                }
            }
            finally
            {
                try
                {
                    Directory.Delete(sandbox, recursive: true);
                }
                catch (Exception ex)
                {
                    Log("Cleanup warning: " + ex.Message);
                }
            }

            Log("SELF-TEST PASSED");
            File.WriteAllLines(LogPath, lines, new UTF8Encoding(encoderShouldEmitUTF8Identifier: false));
            return 0;
        }
        catch (Exception ex)
        {
            Log("SELF-TEST FAILED: " + ex);
            try
            {
                File.WriteAllLines(LogPath, lines, new UTF8Encoding(encoderShouldEmitUTF8Identifier: false));
            }
            catch (Exception)
            {
                // There is nowhere else to report the failure.
            }

            return 1;
        }
    }
}
