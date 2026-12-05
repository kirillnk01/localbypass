using System.Net.Http;
using System.Runtime.InteropServices;
using System.Security.Cryptography.X509Certificates;
using System.Text.RegularExpressions;
using Microsoft.Win32;

namespace LocalBypassInstaller.Services;

public sealed record PythonRuntime(string FileName, IReadOnlyList<string> PrefixArguments, Version Version)
{
    public string DisplayVersion => $"{Version.Major}.{Version.Minor}.{Version.Build}";

    public string CommandLine => PrefixArguments.Count == 0
        ? FileName
        : FileName + " " + string.Join(' ', PrefixArguments);
}

public static class PythonManager
{
    private static readonly Version MinimumVersion = new(3, 9);

    // 3.12 is the sweet spot: modern enough for current wheels and old enough
    // to have stable installers for every supported Windows architecture.
    private static readonly string[] PythonVersions = { "3.12.10", "3.12.9", "3.12.8" };

    private static readonly string[] Packages = { "cryptography", "httpx[http2]" };

    public static async Task<PythonRuntime?> FindAsync(
        Action<string>? log,
        CancellationToken cancellationToken,
        bool probePip = true)
    {
        var candidates = BuildCandidates();
        PythonRuntime? withoutPip = null;

        foreach (var candidate in candidates)
        {
            cancellationToken.ThrowIfCancellationRequested();

            var version = await GetVersionAsync(candidate, cancellationToken).ConfigureAwait(false);
            if (version is null || version < MinimumVersion)
            {
                continue;
            }

            var runtime = new PythonRuntime(candidate.FileName, candidate.PrefixArguments, version);

            if (!probePip || await HasPipAsync(runtime, null, cancellationToken).ConfigureAwait(false))
            {
                log?.Invoke(Localization.Format("StatusPythonFoundDetail", version));
                return runtime;
            }

            // Remember the first working interpreter even when pip is missing:
            // EnsurePackagesAsync can bootstrap pip with ensurepip.
            withoutPip ??= runtime;
        }

        if (withoutPip is not null)
        {
            log?.Invoke(Localization.Format("StatusPythonFoundDetail", withoutPip.Version));
        }

        return withoutPip;
    }

    public static async Task<PythonRuntime> InstallPythonAsync(
        IProgress<double>? downloadProgress,
        Action<string>? log,
        CancellationToken cancellationToken,
        bool forceFreshInstall = false)
    {
        if (!forceFreshInstall)
        {
            var existing = await FindAsync(log, cancellationToken).ConfigureAwait(false);
            if (existing is not null)
            {
                RememberRuntime(existing);
                return existing;
            }
        }

        Exception? lastError = null;

        try
        {
            var runtime = await InstallFromPythonOrgAsync(downloadProgress, log, cancellationToken)
                .ConfigureAwait(false);
            if (runtime is not null)
            {
                return runtime;
            }
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception ex)
        {
            lastError = ex;
            log?.Invoke(Localization.Get("StatusPythonFallbackWinget"));
        }

        try
        {
            var runtime = await InstallWithWingetAsync(log, cancellationToken).ConfigureAwait(false);
            if (runtime is not null)
            {
                return runtime;
            }
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception ex)
        {
            lastError ??= ex;
        }

        // The installer may have finished after our last probe, or a usable
        // interpreter may have been present all along.
        var recovered = await WaitForPythonAsync(log, cancellationToken, attempts: 6, delayMilliseconds: 700)
            .ConfigureAwait(false);
        if (recovered is not null)
        {
            return recovered;
        }

        var details = LastLines(lastError?.Message, 3);
        throw new LocalizedInstallerException("ErrorPythonInstallFailed", lastError, details);
    }

    public static async Task EnsurePackagesAsync(
        PythonRuntime python,
        Action<string>? onOutput,
        CancellationToken cancellationToken,
        bool onlyIfMissing = false)
    {
        // During updates an offline machine should still be able to refresh the
        // app when the libraries are already present. h2 is the httpx[http2] extra.
        if (onlyIfMissing)
        {
            if (await HasPackagesAsync(python, onOutput, cancellationToken).ConfigureAwait(false))
            {
                onOutput?.Invoke(Localization.Get("StatusLibrariesPresent"));
                return;
            }

            onOutput?.Invoke(Localization.Get("StatusLibrariesMissing"));
        }

        if (!await HasPipAsync(python, onOutput, cancellationToken).ConfigureAwait(false))
        {
            onOutput?.Invoke(Localization.Get("StatusPipMissing"));
            await EnsurePipAsync(python, onOutput, cancellationToken).ConfigureAwait(false);
        }

        onOutput?.Invoke(Localization.Get("StatusInstallingPackages"));
        var install = await InstallPackagesAsync(
                python,
                user: false,
                onlyBinary: false,
                onOutput,
                cancellationToken)
            .ConfigureAwait(false);

        if (install.ExitCode != 0 && LooksLikePermissionError(install.StandardError + install.StandardOutput))
        {
            onOutput?.Invoke(Localization.Get("StatusUserInstall"));
            install = await InstallPackagesAsync(
                    python,
                    user: true,
                    onlyBinary: false,
                    onOutput,
                    cancellationToken)
                .ConfigureAwait(false);
        }

        if (install.ExitCode != 0)
        {
            // An outdated pip often cannot resolve wheels for a newer Python.
            onOutput?.Invoke(Localization.Get("StatusUpgradingPip"));
            await UpgradePipAsync(python, onOutput, cancellationToken).ConfigureAwait(false);

            install = await InstallPackagesAsync(
                    python,
                    user: false,
                    onlyBinary: false,
                    onOutput,
                    cancellationToken)
                .ConfigureAwait(false);
        }

        if (install.ExitCode != 0)
        {
            // Cryptography has no source build fallback on most machines (it
            // needs Rust), so ask pip for wheels only as a last attempt.
            onOutput?.Invoke(Localization.Get("StatusBinaryOnlyPackages"));
            install = await InstallPackagesAsync(
                    python,
                    user: LooksLikePermissionError(install.StandardError + install.StandardOutput),
                    onlyBinary: true,
                    onOutput,
                    cancellationToken)
                .ConfigureAwait(false);
        }

        if (install.ExitCode != 0
            || !await HasPackagesAsync(python, onOutput, cancellationToken).ConfigureAwait(false))
        {
            var details = LastLines(install.StandardError, 4);
            if (string.IsNullOrWhiteSpace(details))
            {
                details = LastLines(install.StandardOutput, 4);
            }

            throw new LocalizedInstallerException("ErrorPipInstall", details);
        }

        onOutput?.Invoke(Localization.Get("StatusLibrariesReady"));
    }

    private static async Task<PythonRuntime?> InstallFromPythonOrgAsync(
        IProgress<double>? downloadProgress,
        Action<string>? log,
        CancellationToken cancellationToken)
    {
        Directory.CreateDirectory(AppPaths.CacheDirectory);

        var architecture = GetInstallerArchitecture();
        var installerPath = Path.Combine(AppPaths.CacheDirectory, $"python-3.12-{architecture}.exe");
        var installLogPath = Path.Combine(AppPaths.CacheDirectory, "python-install.log");

        Exception? lastDownloadError = null;
        var downloaded = false;

        foreach (var version in PythonVersions)
        {
            cancellationToken.ThrowIfCancellationRequested();

            var url = $"https://www.python.org/ftp/python/{version}/python-{version}-{architecture}.exe";
            try
            {
                log?.Invoke(Localization.Get("StatusDownloadingPythonOrg"));
                await DownloadAsync(url, installerPath, downloadProgress, cancellationToken)
                    .ConfigureAwait(false);
                downloaded = true;
                break;
            }
            catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
            {
                throw;
            }
            catch (Exception ex) when (ex is HttpRequestException or IOException or TaskCanceledException)
            {
                lastDownloadError = ex;
                TryDelete(installerPath);
            }
        }

        if (!downloaded || !File.Exists(installerPath) || new FileInfo(installerPath).Length < 1_000_000)
        {
            throw new LocalizedInstallerException("ErrorPythonDownload", lastDownloadError);
        }

        VerifyPythonInstallerSignature(installerPath, log);

        log?.Invoke(Localization.Get("StatusInstallingPython"));
        TryDelete(installLogPath);

        var arguments = new List<string>
        {
            "/quiet",
            "/log", installLogPath,
            "InstallAllUsers=0",
            "PrependPath=1",
            "Include_pip=1",
            "Include_launcher=1",
            "InstallLauncherAllUsers=0",
            "Include_test=0",
            "Include_doc=0",
            "Include_symbols=0",
            "Include_debug=0",
            "Shortcuts=0",
            "AssociateFiles=0"
        };

        var result = await ProcessRunner.RunAsync(
                installerPath,
                arguments,
                log,
                cancellationToken,
                timeout: TimeSpan.FromMinutes(20))
            .ConfigureAwait(false);

        if (!IsInstallerSuccess(result.ExitCode))
        {
            var details = BuildInstallerFailureDetails(result, installLogPath);
            throw new LocalizedInstallerException("ErrorPythonInstallerExit", result.ExitCode, details);
        }

        RefreshPath();
        EnvironmentHelper.BroadcastEnvironmentChange();
        TryDelete(installerPath);

        var python = await WaitForPythonAsync(
                log,
                cancellationToken,
                attempts: 15,
                delayMilliseconds: 800,
                preferredVersion: new Version(3, 12))
            .ConfigureAwait(false);

        if (python is null)
        {
            throw new LocalizedInstallerException(
                "ErrorPythonNotFoundAfterInstall",
                File.Exists(installLogPath) ? installLogPath : string.Empty);
        }

        RememberRuntime(python);
        return python;
    }

    private static async Task<PythonRuntime?> InstallWithWingetAsync(
        Action<string>? log,
        CancellationToken cancellationToken)
    {
        var winget = FindWinget();
        if (winget is null)
        {
            return null;
        }

        log?.Invoke(Localization.Get("StatusInstallingPythonWinget"));

        ProcessResult result;
        try
        {
            result = await ProcessRunner.RunAsync(
                    winget,
                    new[]
                    {
                        "install", "--id", "Python.Python.3.12", "--exact", "--silent",
                        "--accept-package-agreements", "--accept-source-agreements",
                        "--disable-interactivity"
                    },
                    log,
                    cancellationToken,
                    timeout: TimeSpan.FromMinutes(20))
                .ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception)
        {
            return null;
        }

        RefreshPath();
        EnvironmentHelper.BroadcastEnvironmentChange();

        var python = await WaitForPythonAsync(
                log,
                cancellationToken,
                attempts: 10,
                delayMilliseconds: 800,
                preferredVersion: new Version(3, 12))
            .ConfigureAwait(false);

        if (python is not null)
        {
            RememberRuntime(python);
            return python;
        }

        if (result.ExitCode != 0)
        {
            log?.Invoke(LastLines(result.StandardError, 2));
        }

        return null;
    }

    private static async Task<PythonRuntime?> WaitForPythonAsync(
        Action<string>? log,
        CancellationToken cancellationToken,
        int attempts,
        int delayMilliseconds,
        Version? preferredVersion = null)
    {
        for (var attempt = 0; attempt < attempts; attempt++)
        {
            cancellationToken.ThrowIfCancellationRequested();

            RefreshPath();

            var python = preferredVersion is null
                ? null
                : await FindByVersionAsync(preferredVersion, cancellationToken).ConfigureAwait(false);

            python ??= await FindAsync(log, cancellationToken, probePip: false).ConfigureAwait(false);
            if (python is not null)
            {
                return python;
            }

            var managed = FindInDefaultPerUserDirectory(preferredVersion);
            if (managed is not null)
            {
                var version = await GetVersionAsync(
                        new PythonCandidate(managed, Array.Empty<string>()),
                        cancellationToken)
                    .ConfigureAwait(false);

                if (version is not null && version >= MinimumVersion)
                {
                    return new PythonRuntime(managed, Array.Empty<string>(), version);
                }
            }

            if (attempt + 1 < attempts)
            {
                await Task.Delay(delayMilliseconds, cancellationToken).ConfigureAwait(false);
            }
        }

        return null;
    }

    private static async Task<PythonRuntime?> FindByVersionAsync(
        Version target,
        CancellationToken cancellationToken)
    {
        foreach (var candidate in BuildCandidates())
        {
            cancellationToken.ThrowIfCancellationRequested();

            var version = await GetVersionAsync(candidate, cancellationToken).ConfigureAwait(false);
            if (version is null
                || version.Major != target.Major
                || version.Minor != target.Minor)
            {
                continue;
            }

            return new PythonRuntime(candidate.FileName, candidate.PrefixArguments, version);
        }

        return null;
    }

    private static async Task<bool> HasPipAsync(
        PythonRuntime python,
        Action<string>? onOutput,
        CancellationToken cancellationToken)
    {
        var result = await RunPythonAsync(
                python,
                new[] { "-m", "pip", "--version" },
                onOutput,
                cancellationToken,
                TimeSpan.FromMinutes(1))
            .ConfigureAwait(false);

        return result.ExitCode == 0;
    }

    private static async Task EnsurePipAsync(
        PythonRuntime python,
        Action<string>? onOutput,
        CancellationToken cancellationToken)
    {
        var result = await RunPythonAsync(
                python,
                new[] { "-m", "ensurepip", "--upgrade", "--default-pip" },
                onOutput,
                cancellationToken,
                TimeSpan.FromMinutes(3))
            .ConfigureAwait(false);

        if (result.ExitCode == 0)
        {
            return;
        }

        result = await RunPythonAsync(
                python,
                new[] { "-m", "ensurepip", "--upgrade" },
                onOutput,
                cancellationToken,
                TimeSpan.FromMinutes(3))
            .ConfigureAwait(false);

        if (result.ExitCode != 0)
        {
            throw new LocalizedInstallerException(
                "ErrorPipMissing",
                LastLines(result.StandardError, 3));
        }
    }

    private static async Task<ProcessResult> InstallPackagesAsync(
        PythonRuntime python,
        bool user,
        bool onlyBinary,
        Action<string>? onOutput,
        CancellationToken cancellationToken)
    {
        var arguments = new List<string>
        {
            "-m", "pip", "--isolated", "install",
            "--disable-pip-version-check", "--no-input",
            "--retries", "5", "--timeout", "60"
        };

        if (user)
        {
            arguments.Add("--user");
        }

        if (onlyBinary)
        {
            arguments.Add("--only-binary=:all:");
        }

        arguments.AddRange(Packages);

        return await RunPythonAsync(
                python,
                arguments,
                onOutput,
                cancellationToken,
                TimeSpan.FromMinutes(20))
            .ConfigureAwait(false);
    }

    private static async Task UpgradePipAsync(
        PythonRuntime python,
        Action<string>? onOutput,
        CancellationToken cancellationToken)
    {
        await RunPythonAsync(
                python,
                new[]
                {
                    "-m", "pip", "--isolated", "install", "--upgrade",
                    "--disable-pip-version-check", "--no-input",
                    "--retries", "5", "--timeout", "60", "pip"
                },
                onOutput,
                cancellationToken,
                TimeSpan.FromMinutes(5))
            .ConfigureAwait(false);
    }

    private static async Task<bool> HasPackagesAsync(
        PythonRuntime python,
        Action<string>? onOutput,
        CancellationToken cancellationToken)
    {
        var result = await RunPythonAsync(
                python,
                new[] { "-c", "import cryptography, httpx, h2" },
                onOutput,
                cancellationToken,
                TimeSpan.FromMinutes(1))
            .ConfigureAwait(false);

        return result.ExitCode == 0;
    }

    private static Task<ProcessResult> RunPythonAsync(
        PythonRuntime python,
        IEnumerable<string> arguments,
        Action<string>? onOutput,
        CancellationToken cancellationToken,
        TimeSpan timeout)
    {
        return ProcessRunner.RunAsync(
            python.FileName,
            python.PrefixArguments.Concat(arguments),
            onOutput,
            cancellationToken,
            timeout);
    }

    private static async Task<Version?> GetVersionAsync(
        PythonCandidate candidate,
        CancellationToken cancellationToken)
    {
        try
        {
            var result = await ProcessRunner.RunAsync(
                    candidate.FileName,
                    candidate.PrefixArguments.Concat(new[] { "--version" }),
                    onOutput: null,
                    cancellationToken,
                    timeout: TimeSpan.FromSeconds(10))
                .ConfigureAwait(false);

            var text = (result.StandardOutput + "\n" + result.StandardError).Trim();
            return ParseVersion(text);
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception)
        {
            return null;
        }
    }

    private static List<PythonCandidate> BuildCandidates()
    {
        var candidates = new List<PythonCandidate>();
        var seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

        void Add(string fileName, string[] prefixArguments)
        {
            if (string.IsNullOrWhiteSpace(fileName))
            {
                return;
            }

            var key = fileName + "|" + string.Join(" ", prefixArguments);
            if (seen.Add(key))
            {
                candidates.Add(new PythonCandidate(fileName, prefixArguments));
            }
        }

        // An explicit override always wins.
        var overrideValue = Environment.GetEnvironmentVariable(EnvironmentHelper.PythonOverrideVariable);
        if (string.IsNullOrWhiteSpace(overrideValue))
        {
            overrideValue = EnvironmentHelper.GetUserVariable(EnvironmentHelper.PythonOverrideVariable);
        }

        var overrideTokens = SplitCommandLine(overrideValue).FirstOrDefault();
        if (overrideTokens is { Length: > 0 })
        {
            Add(overrideTokens[0], overrideTokens.Skip(1).ToArray());
        }

        foreach (var path in EnumerateKnownPythonPaths())
        {
            Add(path, Array.Empty<string>());
        }

        Add("python", Array.Empty<string>());
        Add("python3", Array.Empty<string>());
        Add("py", new[] { "-3" });
        Add("py", Array.Empty<string>());

        return candidates;
    }

    private static async Task DownloadAsync(
        string url,
        string destinationPath,
        IProgress<double>? progress,
        CancellationToken cancellationToken)
    {
        using var client = new HttpClient { Timeout = TimeSpan.FromMinutes(15) };
        client.DefaultRequestHeaders.UserAgent.ParseAdd("LocalBypassSetup/1.0");

        using var response = await client
            .GetAsync(url, HttpCompletionOption.ResponseHeadersRead, cancellationToken)
            .ConfigureAwait(false);
        response.EnsureSuccessStatusCode();

        var totalBytes = response.Content.Headers.ContentLength;
        await using var source = await response.Content.ReadAsStreamAsync(cancellationToken).ConfigureAwait(false);
        await using var destination = new FileStream(
            destinationPath,
            FileMode.Create,
            FileAccess.Write,
            FileShare.None,
            131072,
            FileOptions.Asynchronous | FileOptions.SequentialScan);

        var buffer = new byte[131072];
        long bytesRead = 0;
        var lastReportedPercent = -1;

        progress?.Report(-1);

        while (true)
        {
            var read = await source.ReadAsync(buffer, cancellationToken).ConfigureAwait(false);
            if (read == 0)
            {
                break;
            }

            await destination.WriteAsync(buffer.AsMemory(0, read), cancellationToken).ConfigureAwait(false);
            bytesRead += read;

            if (totalBytes is > 0)
            {
                var percent = bytesRead / (double)totalBytes.Value;
                var percentInt = (int)(percent * 100);
                if (percentInt != lastReportedPercent)
                {
                    lastReportedPercent = percentInt;
                    progress?.Report(percent);
                }
            }
        }

        await destination.FlushAsync(cancellationToken).ConfigureAwait(false);

        if (totalBytes is > 0 && bytesRead < totalBytes.Value)
        {
            throw new IOException(Localization.Get("ErrorPythonDownloadInterrupted"));
        }

        progress?.Report(1);
    }

    private static void VerifyPythonInstallerSignature(string path, Action<string>? log)
    {
        try
        {
            using var certificate = X509Certificate.CreateFromSignedFile(path);
            if (certificate.Subject.IndexOf("Python Software Foundation", StringComparison.OrdinalIgnoreCase) < 0)
            {
                throw new LocalizedInstallerException("ErrorSignatureOwner");
            }
        }
        catch (InstallerException)
        {
            throw;
        }
        catch (Exception ex)
        {
            // The file comes from python.org over HTTPS. If this Windows build
            // cannot read the Authenticode blob, log it instead of blocking the
            // entire installation.
            log?.Invoke(Localization.Format("StatusSignatureSkipped", ex.Message));
        }
    }

    private static string GetInstallerArchitecture()
    {
        return RuntimeInformation.OSArchitecture switch
        {
            Architecture.Arm64 => "arm64",
            Architecture.X86 => "win32",
            _ => "amd64"
        };
    }

    private static bool IsInstallerSuccess(int exitCode)
    {
        // 1638: another version is already installed; a rescan will tell us if
        // it is usable. 3010/1641: success, reboot requested.
        return exitCode is 0 or 1638 or 3010 or 1641;
    }

    private static string BuildInstallerFailureDetails(ProcessResult result, string logPath)
    {
        var details = LastLines(result.StandardError, 3);
        if (string.IsNullOrWhiteSpace(details))
        {
            details = LastLines(result.StandardOutput, 3);
        }

        if (string.IsNullOrWhiteSpace(details) && File.Exists(logPath))
        {
            try
            {
                var tail = File.ReadAllText(logPath);
                details = LastLines(tail, 3);
            }
            catch (Exception)
            {
                // Diagnostics only.
            }
        }

        return details;
    }

    private static IEnumerable<string> EnumerateKnownPythonPaths()
    {
        var roots = new[]
        {
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs", "Python"),
            Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles),
            Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86),
            Path.GetPathRoot(Environment.GetFolderPath(Environment.SpecialFolder.Windows)) ?? "C:\\"
        };

        var directories = new List<string>();

        foreach (var root in roots.Where(path => !string.IsNullOrWhiteSpace(path) && Directory.Exists(path))
                     .Distinct(StringComparer.OrdinalIgnoreCase))
        {
            try
            {
                directories.AddRange(Directory.EnumerateDirectories(root, "Python3*"));
            }
            catch (Exception)
            {
                // Access can be restricted; registry lookup below still works.
            }
        }

        foreach (var directory in directories
                     .Distinct(StringComparer.OrdinalIgnoreCase)
                     .OrderByDescending(ParseDirectoryVersion)
                     .ThenByDescending(path => path, StringComparer.OrdinalIgnoreCase))
        {
            foreach (var executableName in new[] { "python.exe", "python3.exe" })
            {
                var executable = Path.Combine(directory, executableName);
                if (File.Exists(executable))
                {
                    yield return executable;
                }
            }
        }

        var hives = new[] { RegistryHive.CurrentUser, RegistryHive.LocalMachine };
        var views = new[] { RegistryView.Registry64, RegistryView.Registry32 };

        foreach (var hive in hives)
        {
            foreach (var view in views)
            {
                List<string>? paths = null;
                try
                {
                    using var baseKey = RegistryKey.OpenBaseKey(hive, view);
                    using var core = baseKey.OpenSubKey(@"Software\Python\PythonCore");
                    if (core is not null)
                    {
                        paths = new List<string>();
                        foreach (var name in core.GetSubKeyNames())
                        {
                            using var installPath = core.OpenSubKey(name + @"\InstallPath");
                            if (installPath is null)
                            {
                                continue;
                            }

                            if (installPath.GetValue("ExecutablePath") is string executable
                                && File.Exists(executable))
                            {
                                paths.Add(executable);
                            }

                            if (installPath.GetValue(null) is string directory)
                            {
                                var candidate = Path.Combine(directory, "python.exe");
                                if (File.Exists(candidate))
                                {
                                    paths.Add(candidate);
                                }
                            }
                        }
                    }
                }
                catch (Exception)
                {
                    // Registry access can be restricted; PATH lookup still works.
                }

                if (paths is not null)
                {
                    foreach (var path in paths.Distinct(StringComparer.OrdinalIgnoreCase))
                    {
                        yield return path;
                    }
                }
            }
        }
    }

    private static string? FindInDefaultPerUserDirectory(Version? preferredVersion)
    {
        var root = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "Programs",
            "Python");

        if (!Directory.Exists(root))
        {
            return null;
        }

        try
        {
            var directories = Directory.EnumerateDirectories(root, "Python3*");

            if (preferredVersion is not null)
            {
                directories = directories.Where(directory =>
                {
                    var version = ParseDirectoryVersion(directory);
                    return version.Major == preferredVersion.Major
                           && version.Minor == preferredVersion.Minor;
                });
            }

            return directories
                .OrderByDescending(ParseDirectoryVersion)
                .Select(directory => Path.Combine(directory, "python.exe"))
                .FirstOrDefault(File.Exists);
        }
        catch (Exception)
        {
            return null;
        }
    }

    private static Version ParseDirectoryVersion(string directory)
    {
        var name = Path.GetFileName(directory);
        var match = Regex.Match(name, @"Python(\d)(\d+)");
        if (match.Success
            && int.TryParse(match.Groups[1].Value, out var major)
            && int.TryParse(match.Groups[2].Value, out var minor))
        {
            return new Version(major, minor);
        }

        return new Version(0, 0);
    }

    private static Version? ParseVersion(string text)
    {
        var match = Regex.Match(text, @"Python\s+(\d+)\.(\d+)(?:\.(\d+))?", RegexOptions.IgnoreCase);
        if (!match.Success)
        {
            return null;
        }

        var major = int.Parse(match.Groups[1].Value);
        var minor = int.Parse(match.Groups[2].Value);
        var patch = match.Groups[3].Success ? int.Parse(match.Groups[3].Value) : 0;
        return new Version(major, minor, patch);
    }

    private static IEnumerable<string[]> SplitCommandLine(string? commandLine)
    {
        if (string.IsNullOrWhiteSpace(commandLine))
        {
            yield break;
        }

        var tokens = new List<string>();
        var current = new System.Text.StringBuilder();
        var inQuotes = false;

        foreach (var character in commandLine)
        {
            if (character == '"')
            {
                inQuotes = !inQuotes;
                continue;
            }

            if (character == ' ' && !inQuotes)
            {
                if (current.Length > 0)
                {
                    tokens.Add(current.ToString());
                    current.Clear();
                }

                continue;
            }

            current.Append(character);
        }

        if (current.Length > 0)
        {
            tokens.Add(current.ToString());
        }

        if (tokens.Count > 0)
        {
            yield return tokens.ToArray();
        }
    }

    private static bool LooksLikePermissionError(string text)
    {
        return text.Contains("permission", StringComparison.OrdinalIgnoreCase)
               || text.Contains("access is denied", StringComparison.OrdinalIgnoreCase)
               || text.Contains("winerror 5", StringComparison.OrdinalIgnoreCase)
               || text.Contains("not writable", StringComparison.OrdinalIgnoreCase)
               || text.Contains("requires administrator", StringComparison.OrdinalIgnoreCase)
               || text.Contains("отказано в доступе", StringComparison.OrdinalIgnoreCase);
    }

    private static string LastLines(string? text, int count)
    {
        if (string.IsNullOrWhiteSpace(text))
        {
            return string.Empty;
        }

        var lines = text.Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries)
            .Select(line => line.Trim())
            .Where(line => line.Length > 0)
            .TakeLast(count)
            .ToList();

        var result = string.Join(" ", lines);
        return result.Length > 300 ? result[..300] + "…" : result;
    }

    private static string? FindWinget()
    {
        try
        {
            var path = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "Microsoft",
                "WindowsApps",
                "winget.exe");

            if (File.Exists(path))
            {
                return path;
            }
        }
        catch (Exception)
        {
            // Fall through to PATH lookup.
        }

        return "winget.exe";
    }

    public static void RememberRuntime(PythonRuntime python)
    {
        // The app resolves LOCALBYPASS_PYTHON first. Only write it when the
        // interpreter is an absolute, space-free path: the app splits the
        // variable on spaces, and PATH already covers bare command names.
        if (!Path.IsPathRooted(python.FileName)
            || python.PrefixArguments.Count > 0
            || python.FileName.Contains(' '))
        {
            return;
        }

        var existing = EnvironmentHelper.GetUserVariable(EnvironmentHelper.PythonOverrideVariable);
        if (!string.IsNullOrWhiteSpace(existing))
        {
            // Respect a custom interpreter chosen by the user.
            var trimmed = existing.Trim().Trim('"');
            if (File.Exists(trimmed)
                || trimmed.Equals("python", StringComparison.OrdinalIgnoreCase)
                || trimmed.Equals("py", StringComparison.OrdinalIgnoreCase)
                || trimmed.StartsWith("py ", StringComparison.OrdinalIgnoreCase))
            {
                return;
            }
        }

        EnvironmentHelper.SetUserVariable(EnvironmentHelper.PythonOverrideVariable, python.FileName);
    }

    private static void RefreshPath()
    {
        try
        {
            var current = Environment.GetEnvironmentVariable("Path") ?? string.Empty;
            var machine = Environment.GetEnvironmentVariable("Path", EnvironmentVariableTarget.Machine) ?? string.Empty;
            var user = Environment.GetEnvironmentVariable("Path", EnvironmentVariableTarget.User) ?? string.Empty;

            var parts = current.Split(';', StringSplitOptions.RemoveEmptyEntries)
                .Concat(machine.Split(';', StringSplitOptions.RemoveEmptyEntries))
                .Concat(user.Split(';', StringSplitOptions.RemoveEmptyEntries))
                .Where(part => !string.IsNullOrWhiteSpace(part))
                .Distinct(StringComparer.OrdinalIgnoreCase);

            Environment.SetEnvironmentVariable("Path", string.Join(';', parts));
        }
        catch (Exception)
        {
            // The installer will still find Python through the registry.
        }
    }

    private static void TryDelete(string path)
    {
        try
        {
            if (File.Exists(path))
            {
                File.SetAttributes(path, FileAttributes.Normal);
                File.Delete(path);
            }
        }
        catch (Exception)
        {
            // Best effort.
        }
    }

    private sealed record PythonCandidate(string FileName, string[] PrefixArguments);
}
