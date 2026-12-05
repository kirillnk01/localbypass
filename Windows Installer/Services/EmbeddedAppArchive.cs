using System.IO;
using System.IO.Compression;
using System.Reflection;
using LocalBypassInstaller.Models;

namespace LocalBypassInstaller.Services;

public static class EmbeddedAppArchive
{
    public const string ResourceName = "LocalBypassInstaller.Resources.app.zip";

    public static Stream Open()
    {
        var stream = typeof(EmbeddedAppArchive).Assembly.GetManifestResourceStream(ResourceName);
        if (stream is null)
        {
            throw new LocalizedInstallerException("ErrorEmbeddedArchiveMissing");
        }

        return stream;
    }

    public static (int Files, long Bytes) ReadInfo()
    {
        using var stream = Open();
        using var archive = new ZipArchive(stream, ZipArchiveMode.Read);
        var files = archive.Entries.Where(entry => !string.IsNullOrEmpty(entry.Name)).ToList();
        return (files.Count, files.Sum(entry => entry.Length));
    }

    public static async Task ExtractAsync(
        string destinationDirectory,
        IProgress<ArchiveProgress>? progress,
        CancellationToken cancellationToken)
    {
        var destinationRoot = Path.GetFullPath(destinationDirectory);
        Directory.CreateDirectory(destinationRoot);

        var destinationRootWithSeparator = destinationRoot.TrimEnd(
            Path.DirectorySeparatorChar,
            Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;

        using var stream = Open();
        using var archive = new ZipArchive(stream, ZipArchiveMode.Read);

        var fileEntries = archive.Entries
            .Where(entry => !string.IsNullOrEmpty(entry.Name))
            .ToList();
        var totalBytes = fileEntries.Sum(entry => entry.Length);
        var totalFiles = fileEntries.Count;

        long bytesDone = 0;
        var filesDone = 0;

        foreach (var entry in archive.Entries)
        {
            cancellationToken.ThrowIfCancellationRequested();

            var relativePath = entry.FullName
                .Replace('/', Path.DirectorySeparatorChar)
                .Replace('\\', Path.DirectorySeparatorChar)
                .TrimStart(Path.DirectorySeparatorChar);

            if (relativePath.Length == 0 || relativePath == ".")
            {
                continue;
            }

            var targetPath = Path.GetFullPath(Path.Combine(destinationRootWithSeparator, relativePath));
            if (!targetPath.StartsWith(destinationRootWithSeparator, StringComparison.OrdinalIgnoreCase))
            {
                throw new LocalizedInstallerException("ErrorInvalidArchivePath");
            }

            if (string.IsNullOrEmpty(entry.Name))
            {
                Directory.CreateDirectory(targetPath);
                continue;
            }

            var parentDirectory = Path.GetDirectoryName(targetPath);
            if (!string.IsNullOrEmpty(parentDirectory))
            {
                Directory.CreateDirectory(parentDirectory);
            }

            await ExtractEntryWithRetryAsync(entry, targetPath, cancellationToken).ConfigureAwait(false);

            filesDone++;
            bytesDone += entry.Length;
            progress?.Report(new ArchiveProgress(filesDone, totalFiles, bytesDone, totalBytes));
        }
    }

    private static async Task ExtractEntryWithRetryAsync(
        ZipArchiveEntry entry,
        string targetPath,
        CancellationToken cancellationToken)
    {
        Exception? lastError = null;

        for (var attempt = 1; attempt <= 3; attempt++)
        {
            cancellationToken.ThrowIfCancellationRequested();

            try
            {
                if (Directory.Exists(targetPath))
                {
                    throw new LocalizedInstallerException(
                        "ErrorFolderInPlaceOfFile",
                        Path.GetFileName(targetPath));
                }

                if (File.Exists(targetPath))
                {
                    File.SetAttributes(targetPath, FileAttributes.Normal);
                    File.Delete(targetPath);
                }

                await using (var source = entry.Open())
                await using (var destination = new FileStream(
                                 targetPath,
                                 FileMode.CreateNew,
                                 FileAccess.Write,
                                 FileShare.None,
                                 131072,
                                 FileOptions.Asynchronous | FileOptions.SequentialScan))
                {
                    await source.CopyToAsync(destination, 131072, cancellationToken).ConfigureAwait(false);
                    await destination.FlushAsync(cancellationToken).ConfigureAwait(false);
                }

                try
                {
                    File.SetLastWriteTime(targetPath, entry.LastWriteTime.LocalDateTime);
                }
                catch (Exception)
                {
                    // Timestamps are cosmetic; ignore invalid archive dates.
                }

                return;
            }
            catch (InstallerException)
            {
                throw;
            }
            catch (Exception ex) when (ex is IOException or UnauthorizedAccessException)
            {
                lastError = ex;
                if (attempt < 3)
                {
                    await Task.Delay(250 * attempt, cancellationToken).ConfigureAwait(false);
                }
            }
        }

        throw new LocalizedInstallerException(
            "ErrorFileWrite",
            lastError,
            Path.GetFileName(targetPath));
    }
}
