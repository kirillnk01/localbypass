namespace LocalBypassInstaller.Services;

public class InstallerException : Exception
{
    public InstallerException(string message)
        : base(message)
    {
    }

    public InstallerException(string message, Exception? innerException)
        : base(message, innerException)
    {
    }
}

/// <summary>
/// An installer error that keeps its localization key, so the message can be
/// re-rendered when the user switches language after the failure.
/// </summary>
public sealed class LocalizedInstallerException : InstallerException
{
    public LocalizedInstallerException(string key, params object?[] arguments)
        : base(Localization.Format(key, arguments))
    {
        Key = key;
        Arguments = arguments;
    }

    public LocalizedInstallerException(string key, Exception? innerException, params object?[] arguments)
        : base(Localization.Format(key, arguments), innerException)
    {
        Key = key;
        Arguments = arguments;
    }

    public string Key { get; }

    public object?[] Arguments { get; }

    public string GetMessage() => Localization.Format(Key, Arguments);
}
