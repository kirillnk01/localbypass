using LocalBypassInstaller.Models;

namespace LocalBypassInstaller.Services;

public sealed class InstallationService
{
    private readonly IProgress<InstallerUpdate> _progress;
    private readonly object _gate = new();

    private string _title = string.Empty;
    private string _status = string.Empty;
    private double _percent;
    private bool _isIndeterminate;
    private InstallStage _stage;

    public InstallationService(IProgress<InstallerUpdate> progress)
    {
        _progress = progress;
    }

    public async Task<InstallResult> RunAsync(bool isUpdate, CancellationToken cancellationToken)
    {
        _title = Localization.Get(isUpdate ? "ProgressUpdatingTitle" : "ProgressInstallingTitle");

        Report(Localization.Get("StatusPreparing"), 2, true, InstallStage.Preparing);
        await ProcessRunner.TerminateProcessesAsync(
                new[] { "LocalBypass", "byedpi", "tgwsproxy" },
                Detail,
                cancellationToken)
            .ConfigureAwait(true);

        var filesStatus = Localization.Get(
            isUpdate ? "StatusUpdatingFiles" : "StatusExtractingFiles");
        Report(
            filesStatus,
            4,
            false,
            InstallStage.Files,
            Localization.Get("StatusExtractingArchive"));

        var extractionProgress = new Progress<ArchiveProgress>(progress =>
        {
            var percent = 4 + 36 * (progress.BytesDone / (double)Math.Max(1, progress.TotalBytes));
            Report(
                filesStatus,
                percent,
                false,
                InstallStage.Files,
                Localization.Format(
                    "StatusFileProgress",
                    progress.FilesDone,
                    progress.TotalFiles,
                    FormatBytes(progress.BytesDone),
                    FormatBytes(progress.TotalBytes)));
        });

        await EmbeddedAppArchive
            .ExtractAsync(AppPaths.InstallDirectory, extractionProgress, cancellationToken)
            .ConfigureAwait(true);

        if (!File.Exists(AppPaths.AppExePath))
        {
            throw new LocalizedInstallerException("ErrorAppExeMissing");
        }

        Report(Localization.Get("StatusShortcuts"), 42, true, InstallStage.Files);
        await Task.Run(
                () =>
                {
                    ShortcutHelper.CreateShortcuts();
                    UninstallRegistration.Register();
                },
                cancellationToken)
            .ConfigureAwait(true);

        Report(Localization.Get("StatusCheckingPython"), 46, true, InstallStage.Python);
        var python = await PythonManager.FindAsync(Detail, cancellationToken).ConfigureAwait(true);

        if (python is null)
        {
            python = await InstallPythonAsync(cancellationToken).ConfigureAwait(true);
        }
        else
        {
            PythonManager.RememberRuntime(python);
        }

        Detail(Localization.Format("StatusPythonFound", python.DisplayVersion, python.CommandLine));

        Report(
            Localization.Get(isUpdate ? "StatusCheckingLibraries" : "StatusInstallingLibraries"),
            78,
            true,
            InstallStage.Dependencies);

        try
        {
            await PythonManager
                .EnsurePackagesAsync(python, Detail, cancellationToken, onlyIfMissing: isUpdate)
                .ConfigureAwait(true);
        }
        catch (LocalizedInstallerException ex) when (!cancellationToken.IsCancellationRequested)
        {
            // A broken or locked-down system Python should not block the whole
            // installation. Install a clean 3.12 into the standard per-user
            // location and retry once with that interpreter.
            Report(
                Localization.Get("StatusRepairingPython"),
                78,
                true,
                InstallStage.Dependencies,
                ex.GetMessage());

            try
            {
                python = await InstallPythonAsync(cancellationToken, forceFreshInstall: true)
                    .ConfigureAwait(true);
                Detail(Localization.Format("StatusPythonFound", python.DisplayVersion, python.CommandLine));

                await PythonManager
                    .EnsurePackagesAsync(python, Detail, cancellationToken, onlyIfMissing: false)
                    .ConfigureAwait(true);
            }
            catch (OperationCanceledException)
            {
                throw;
            }
            catch (Exception repairError)
            {
                var repairMessage = repairError is LocalizedInstallerException localized
                    ? localized.GetMessage()
                    : repairError.Message;
                throw new LocalizedInstallerException(
                    "ErrorPythonRepairFailed",
                    repairError,
                    $"{ex.GetMessage()} {repairMessage}");
            }
        }

        Report(
            Localization.Get(isUpdate ? "StatusUpdateComplete" : "StatusInstallComplete"),
            100,
            false,
            InstallStage.Finished,
            Localization.Get("StatusDone"));

        return new InstallResult(isUpdate, python.DisplayVersion);
    }

    private async Task<PythonRuntime> InstallPythonAsync(
        CancellationToken cancellationToken,
        bool forceFreshInstall = false)
    {
        Report(
            Localization.Get("StatusDownloadingPython"),
            50,
            true,
            InstallStage.Python,
            Localization.Get("StatusPythonNotFound"));

        var downloadProgress = new Progress<double>(value =>
        {
            if (value < 0)
            {
                Report(
                    Localization.Get("StatusDownloadingPython"),
                    50,
                    true,
                    InstallStage.Python,
                    Localization.Get("StatusDownloadingPythonOrg"));
            }
            else if (value >= 0.999)
            {
                Report(
                    Localization.Get("StatusInstallingPython"),
                    74,
                    true,
                    InstallStage.Python,
                    Localization.Get("StatusDownloadComplete"));
            }
            else
            {
                Report(
                    Localization.Get("StatusDownloadingPython"),
                    50 + value * 22,
                    false,
                    InstallStage.Python,
                    Localization.Format("StatusDownloadProgress", value));
            }
        });

        return await PythonManager
            .InstallPythonAsync(downloadProgress, Detail, cancellationToken, forceFreshInstall)
            .ConfigureAwait(true);
    }

    private void Report(
        string status,
        double percent,
        bool isIndeterminate,
        InstallStage stage,
        string? detail = null)
    {
        InstallerUpdate update;
        lock (_gate)
        {
            _status = status;
            _percent = Math.Clamp(percent, 0, 100);
            _isIndeterminate = isIndeterminate;
            _stage = stage;
            update = new InstallerUpdate(_title, status, detail, _percent, _isIndeterminate, _stage);
        }

        _progress.Report(update);
    }

    private void Detail(string text)
    {
        InstallerUpdate update;
        lock (_gate)
        {
            update = new InstallerUpdate(_title, _status, text, _percent, _isIndeterminate, _stage);
        }

        _progress.Report(update);
    }

    private static string FormatBytes(long bytes)
    {
        const long kilobyte = 1024;
        const long megabyte = kilobyte * 1024;
        const long gigabyte = megabyte * 1024;

        return bytes switch
        {
            >= gigabyte => $"{bytes / (double)gigabyte:0.0} {Localization.Get("UnitGigabytes")}",
            >= megabyte => $"{bytes / (double)megabyte:0.0} {Localization.Get("UnitMegabytes")}",
            >= kilobyte => $"{bytes / (double)kilobyte:0} {Localization.Get("UnitKilobytes")}",
            _ => $"{bytes} {Localization.Get("UnitBytes")}"
        };
    }
}
