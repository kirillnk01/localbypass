namespace LocalBypassInstaller.Models;

public enum InstallStage
{
    Preparing = 0,
    Files = 1,
    Python = 2,
    Dependencies = 3,
    Finished = 4
}

public sealed record InstallerUpdate(
    string Title,
    string Status,
    string? Detail,
    double Percent,
    bool IsIndeterminate,
    InstallStage Stage);

public sealed record InstallResult(bool WasUpdate, string PythonVersion);

public sealed record ArchiveProgress(int FilesDone, int TotalFiles, long BytesDone, long TotalBytes);
