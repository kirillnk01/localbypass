using System.IO;
using System.Diagnostics;
using System.Text;

namespace LocalBypassInstaller.Services;

public sealed record ProcessResult(int ExitCode, string StandardOutput, string StandardError);

public static class ProcessRunner
{
    public static async Task<ProcessResult> RunAsync(
        string fileName,
        IEnumerable<string> arguments,
        Action<string>? onOutput = null,
        CancellationToken cancellationToken = default,
        TimeSpan? timeout = null,
        string? workingDirectory = null)
    {
        var startInfo = new ProcessStartInfo
        {
            FileName = fileName,
            UseShellExecute = false,
            CreateNoWindow = true,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            StandardOutputEncoding = Encoding.UTF8,
            StandardErrorEncoding = Encoding.UTF8,
            WorkingDirectory = string.IsNullOrWhiteSpace(workingDirectory)
                ? Environment.CurrentDirectory
                : workingDirectory
        };

        foreach (var argument in arguments)
        {
            startInfo.ArgumentList.Add(argument);
        }

        startInfo.Environment["PYTHONIOENCODING"] = "utf-8";
        startInfo.Environment["PYTHONUTF8"] = "1";
        startInfo.Environment["PYTHONUNBUFFERED"] = "1";
        startInfo.Environment["PIP_DISABLE_PIP_VERSION_CHECK"] = "1";
        startInfo.Environment["PIP_NO_INPUT"] = "1";
        startInfo.Environment["PIP_NO_COLOR"] = "1";

        using var process = new Process { StartInfo = startInfo };
        try
        {
            if (!process.Start())
            {
                throw new LocalizedInstallerException("ErrorProcessStart", Path.GetFileName(fileName));
            }
        }
        catch (Exception ex) when (ex is not InstallerException)
        {
            throw new LocalizedInstallerException("ErrorProcessStart", ex, Path.GetFileName(fileName));
        }

        var output = new StringBuilder();
        var error = new StringBuilder();
        var outputGate = new object();

        var stdoutTask = PumpAsync(process.StandardOutput, output, outputGate, onOutput, cancellationToken);
        var stderrTask = PumpAsync(process.StandardError, error, outputGate, onOutput, cancellationToken);

        using var timeoutCts = timeout.HasValue ? new CancellationTokenSource(timeout.Value) : null;
        using var linkedCts = timeoutCts is null
            ? CancellationTokenSource.CreateLinkedTokenSource(cancellationToken)
            : CancellationTokenSource.CreateLinkedTokenSource(cancellationToken, timeoutCts.Token);

        try
        {
            await process.WaitForExitAsync(linkedCts.Token).ConfigureAwait(false);
        }
        catch (OperationCanceledException)
        {
            TryKill(process);
            try
            {
                await Task.WhenAll(stdoutTask, stderrTask)
                    .WaitAsync(TimeSpan.FromSeconds(2), CancellationToken.None)
                    .ConfigureAwait(false);
            }
            catch (Exception)
            {
                // The process is already gone; output flushing is best effort.
            }

            if (timeoutCts is not null && timeoutCts.IsCancellationRequested && !cancellationToken.IsCancellationRequested)
            {
                throw new LocalizedInstallerException(
                    "ErrorProcessTimeout",
                    Path.GetFileName(fileName));
            }

            throw;
        }

        try
        {
            await Task.WhenAll(stdoutTask, stderrTask)
                .WaitAsync(TimeSpan.FromSeconds(5), CancellationToken.None)
                .ConfigureAwait(false);
        }
        catch (TimeoutException)
        {
            // A child process can keep the inherited pipes open after the parent
            // exits. Do not let that hang the installer.
        }

        string stdout;
        string stderr;
        lock (outputGate)
        {
            stdout = output.ToString();
            stderr = error.ToString();
        }

        return new ProcessResult(process.ExitCode, stdout, stderr);
    }

    public static async Task TerminateProcessesAsync(
        IEnumerable<string> processNames,
        Action<string>? onStatus = null,
        CancellationToken cancellationToken = default)
    {
        foreach (var processName in processNames.Distinct(StringComparer.OrdinalIgnoreCase))
        {
            cancellationToken.ThrowIfCancellationRequested();

            Process[] processes;
            try
            {
                processes = Process.GetProcessesByName(processName);
            }
            catch (Exception)
            {
                continue;
            }

            foreach (var process in processes)
            {
                try
                {
                    if (process.HasExited)
                    {
                        continue;
                    }

                    onStatus?.Invoke(Localization.Format("StatusClosingProcess", processName));
                    process.Kill(entireProcessTree: true);
                    await process.WaitForExitAsync(cancellationToken)
                        .WaitAsync(TimeSpan.FromSeconds(3), cancellationToken)
                        .ConfigureAwait(false);
                }
                catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
                {
                    throw;
                }
                catch (Exception)
                {
                    // A process can exit between the checks; that is fine.
                }
                finally
                {
                    process.Dispose();
                }
            }
        }

        // Give Windows a moment to release file handles.
        await Task.Delay(500, cancellationToken).ConfigureAwait(false);
    }

    private static async Task PumpAsync(
        StreamReader reader,
        StringBuilder sink,
        object gate,
        Action<string>? onOutput,
        CancellationToken cancellationToken)
    {
        try
        {
            while (true)
            {
                var line = await reader.ReadLineAsync(cancellationToken).ConfigureAwait(false);
                if (line is null)
                {
                    break;
                }

                lock (gate)
                {
                    sink.AppendLine(line);
                }

                var trimmed = line.Trim();
                if (trimmed.Length == 0)
                {
                    continue;
                }

                if (trimmed.Length > 400)
                {
                    trimmed = trimmed[..400] + "…";
                }

                onOutput?.Invoke(trimmed);
            }
        }
        catch (OperationCanceledException)
        {
            // Expected when the process is stopped.
        }
        catch (ObjectDisposedException)
        {
            // The process exited while its streams were being read.
        }
    }

    private static void TryKill(Process process)
    {
        try
        {
            if (!process.HasExited)
            {
                process.Kill(entireProcessTree: true);
            }
        }
        catch (Exception)
        {
            // Nothing else we can do here.
        }
    }
}
