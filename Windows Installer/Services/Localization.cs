using System.Globalization;
using System.Windows;

namespace LocalBypassInstaller.Services;

public enum AppLanguage
{
    Russian = 0,
    English = 1
}

/// <summary>
/// Single source of truth for every user-facing string. XAML uses
/// {DynamicResource Key}; code uses <see cref="Get"/> / <see cref="Format"/>.
/// The lookup dictionary is plain CLR data, so it is safe to read from
/// background threads (process output pumps, archive extraction, etc.).
/// </summary>
public static class Localization
{
    private const string MarkerKey = "__LanguageMarker";

    private static readonly Dictionary<string, (string Ru, string En)> Strings =
        new(StringComparer.Ordinal)
        {
            ["WindowTitle"] = ("LocalBypass Setup", "LocalBypass Setup"),
            ["AppName"] = ("LocalBypass", "LocalBypass"),
            ["ModeInstall"] = ("УСТАНОВКА", "INSTALL"),
            ["ModeUpdate"] = ("ОБНОВЛЕНИЕ", "UPDATE"),
            ["WelcomeTitle"] = (
                "Привет! Установим LocalBypass на твой ПК",
                "Hi! Let's install LocalBypass on your PC"),
            ["WelcomeSubtitle"] = (
                "Python 3.9+ и нужные библиотеки поставим автоматически — ничего настраивать не нужно.",
                "Python 3.9+ and the required libraries will be installed automatically — no setup needed."),
            ["WelcomeFootnote"] = ("Займёт около минуты", "Takes about a minute"),
            ["WelcomePathLabel"] = ("Куда установим", "Install location"),
            ["WelcomeFeaturesTitle"] = ("Что сделает установщик", "What the installer does"),
            ["WelcomeTip"] = (
                "Уже есть Python 3.9 или новее? Используем его и не будем ставить второй.",
                "Already have Python 3.9 or newer? We'll reuse it instead of installing another one."),
            ["WelcomeAdminFree"] = (
                "Права администратора не нужны",
                "No administrator rights needed"),
            ["FeatureFilesTitle"] = ("Файлы приложения", "Application files"),
            ["FeatureFilesText"] = (
                "Распакуем LocalBypass и создадим ярлыки.",
                "Unpack LocalBypass and create shortcuts."),
            ["FeaturePythonTitle"] = ("Python", "Python"),
            ["FeaturePythonText"] = (
                "Найдём подходящий или поставим 3.12 автоматически.",
                "Find a suitable one or install 3.12 automatically."),
            ["FeatureLibrariesTitle"] = ("Библиотеки", "Libraries"),
            ["FeatureLibrariesText"] = (
                "Установим cryptography и httpx[http2].",
                "Install cryptography and httpx[http2]."),
            ["InstallButton"] = ("Установить", "Install"),
            ["ProgressDetails"] = ("ПОДРОБНОСТИ", "DETAILS"),
            ["ProgressFooterHint"] = ("Не закрывайте окно", "Keep this window open"),
            ["ProgressHint"] = (
                "Обычно установка занимает меньше минуты. Окно можно свернуть — процесс не остановится.",
                "Installation usually takes less than a minute. You can minimize the window — it keeps running."),
            ["StepFiles"] = ("Файлы", "Files"),
            ["StepPython"] = ("Python", "Python"),
            ["StepLibraries"] = ("Библиотеки", "Libraries"),
            ["SetupFooter"] = ("LocalBypass Setup", "LocalBypass Setup"),
            ["SuccessInstalledTitle"] = ("Готово!", "Done!"),
            ["SuccessUpdatedTitle"] = ("Готово!", "Done!"),
            ["SuccessInstalledSubtitle"] = (
                "LocalBypass установлен и готов к работе.",
                "LocalBypass is installed and ready to use."),
            ["SuccessUpdatedSubtitle"] = (
                "LocalBypass обновлён и готов к работе.",
                "LocalBypass has been updated and is ready to use."),
            ["SuccessReadyNote"] = (
                "Ярлык LocalBypass уже на рабочем столе.",
                "The LocalBypass shortcut is on your desktop."),
            ["FinishButton"] = ("Готово", "Done"),
            ["Close"] = ("Закрыть", "Close"),
            ["Retry"] = ("Повторить", "Retry"),
            ["ErrorInstallTitle"] = (
                "Не удалось установить LocalBypass",
                "Couldn't install LocalBypass"),
            ["ErrorUpdateTitle"] = (
                "Не удалось обновить LocalBypass",
                "Couldn't update LocalBypass"),
            ["MinimizeTooltip"] = ("Свернуть", "Minimize"),
            ["CloseTooltip"] = ("Закрыть", "Close"),
            ["ThemeTooltipLight"] = ("Тёмная тема", "Dark theme"),
            ["ThemeTooltipDark"] = ("Светлая тема", "Light theme"),
            ["LanguageTooltip"] = ("Переключить на английский", "Switch to Russian"),
            ["LanguageSwitchLabel"] = ("EN", "RU"),
            ["AlreadyRunning"] = (
                "Установщик LocalBypass уже запущен.",
                "LocalBypass Setup is already running."),
            ["ConfirmCloseMessage"] = (
                "Установка ещё идёт. Закрыть установщик?",
                "Installation is still running. Close the installer?"),
            ["ConfirmCloseTitle"] = ("LocalBypass", "LocalBypass"),
            ["StatusReady"] = ("Готовимся…", "Getting ready…"),
            ["StatusSoon"] = ("Скоро начнём…", "Starting soon…"),
            ["ProgressInstallingTitle"] = ("Устанавливаем LocalBypass...", "Installing LocalBypass..."),
            ["ProgressUpdatingTitle"] = ("Обновляем LocalBypass...", "Updating LocalBypass..."),
            ["ErrorUnknown"] = (
                "Что-то пошло не так во время установки.",
                "Something went wrong during installation."),
            ["HintGeneric"] = (
                "Попробуйте ещё раз. Если не поможет — перезапустите установщик.",
                "Try again. If that doesn't help, restart the installer."),
            ["ErrorLogHint"] = ("Подробности: {0}", "Details: {0}"),

            ["StatusPreparing"] = ("Закрываем запущенные процессы…", "Closing running processes…"),
            ["StatusClosingProcess"] = ("Закрываем {0}.exe…", "Closing {0}.exe…"),
            ["StatusUpdatingFiles"] = ("Обновляем файлы приложения…", "Updating application files…"),
            ["StatusExtractingFiles"] = ("Распаковываем файлы приложения…", "Extracting application files…"),
            ["StatusExtractingArchive"] = (
                "Распаковываем встроенный архив…",
                "Extracting the embedded archive…"),
            ["StatusFileProgress"] = (
                "{0} из {1} файлов · {2} из {3}",
                "{0} of {1} files · {2} of {3}"),
            ["StatusShortcuts"] = (
                "Создаём ярлыки и запись в реестре…",
                "Creating shortcuts and registry entry…"),
            ["StatusCheckingPython"] = ("Проверяем Python 3.9+…", "Checking for Python 3.9+…"),
            ["StatusDownloadingPython"] = (
                "Скачиваем и устанавливаем Python…",
                "Downloading and installing Python…"),
            ["StatusPythonNotFound"] = (
                "Python 3.9+ не найден — установим Python 3.12.",
                "Python 3.9+ wasn't found — installing Python 3.12."),
            ["StatusDownloadingPythonOrg"] = (
                "Скачиваем Python 3.12 с python.org…",
                "Downloading Python 3.12 from python.org…"),
            ["StatusInstallingPython"] = ("Устанавливаем Python 3.12…", "Installing Python 3.12…"),
            ["StatusInstallingPythonWinget"] = (
                "Устанавливаем Python 3.12 через winget…",
                "Installing Python 3.12 with winget…"),
            ["StatusPythonFallbackWinget"] = (
                "Установка с python.org не удалась — пробуем winget…",
                "The python.org install failed — trying winget…"),
            ["StatusSignatureSkipped"] = (
                "Не удалось проверить подпись ({0}) — продолжаем установку.",
                "Couldn't verify the signature ({0}) — continuing anyway."),
            ["StatusDownloadComplete"] = (
                "Загрузка завершена, запускаем установку…",
                "Download complete, starting installation…"),
            ["StatusDownloadProgress"] = (
                "Скачиваем Python 3.12… {0:P0}",
                "Downloading Python 3.12… {0:P0}"),
            ["StatusPythonFound"] = ("Python {0} · {1}", "Python {0} · {1}"),
            ["StatusPythonFoundDetail"] = ("Python {0} найден.", "Python {0} found."),
            ["StatusCheckingLibraries"] = (
                "Проверяем библиотеки Python…",
                "Checking Python libraries…"),
            ["StatusInstallingLibraries"] = (
                "Устанавливаем библиотеки Python…",
                "Installing Python libraries…"),
            ["StatusRepairingPython"] = (
                "Python не готов — ставим чистую версию 3.12…",
                "Python isn't ready — installing a clean 3.12…"),
            ["StatusLibrariesPresent"] = (
                "Библиотеки Python уже установлены.",
                "Python libraries are already installed."),
            ["StatusLibrariesMissing"] = (
                "Не хватает библиотек Python — устанавливаем…",
                "Some Python libraries are missing — installing…"),
            ["StatusLibrariesReady"] = (
                "Библиотеки Python готовы.",
                "Python libraries are ready."),
            ["StatusPipMissing"] = ("pip не найден — включаем его…", "pip wasn't found — enabling it…"),
            ["StatusInstallingPackages"] = (
                "Устанавливаем cryptography и httpx[http2]…",
                "Installing cryptography and httpx[http2]…"),
            ["StatusUpgradingPip"] = ("Обновляем pip…", "Updating pip…"),
            ["StatusBinaryOnlyPackages"] = (
                "Пробуем готовые пакеты без сборки из исходников…",
                "Trying prebuilt packages instead of building from source…"),
            ["StatusUserInstall"] = (
                "Нет прав на системный Python — ставим библиотеки в профиль пользователя…",
                "No permission for the system Python — installing libraries for the current user…"),
            ["StatusUpdateComplete"] = ("Обновление завершено!", "Update complete!"),
            ["StatusInstallComplete"] = ("Всё установлено!", "All set!"),
            ["StatusDone"] = ("Готово", "Done"),

            ["UnitBytes"] = ("Б", "B"),
            ["UnitKilobytes"] = ("КБ", "KB"),
            ["UnitMegabytes"] = ("МБ", "MB"),
            ["UnitGigabytes"] = ("ГБ", "GB"),

            ["ErrorEmbeddedArchiveMissing"] = (
                "Встроенный архив приложения не найден. Установщик собран неправильно — скачайте его заново.",
                "The embedded application archive is missing. The installer was built incorrectly — please download it again."),
            ["ErrorInvalidArchivePath"] = (
                "Архив приложения содержит недопустимый путь.",
                "The application archive contains an invalid path."),
            ["ErrorFolderInPlaceOfFile"] = (
                "Не удалось обновить файл «{0}»: на его месте находится папка.",
                "Couldn't update “{0}”: a folder is in the way."),
            ["ErrorFileWrite"] = (
                "Не удалось записать файл «{0}». Возможно, он занят другой программой — закройте LocalBypass и повторите попытку.",
                "Couldn't write “{0}”. It may be locked by another program — close LocalBypass and try again."),
            ["ErrorProcessStart"] = ("Не удалось запустить «{0}».", "Couldn't start “{0}”."),
            ["ErrorProcessTimeout"] = (
                "Команда «{0}» выполнялась слишком долго и была остановлена.",
                "“{0}” took too long and was stopped."),
            ["ErrorPythonDownload"] = (
                "Не удалось скачать установщик Python. Проверьте подключение к интернету и повторите попытку.",
                "Couldn't download the Python installer. Check your internet connection and try again."),
            ["ErrorPythonDownloadInterrupted"] = (
                "Загрузка Python прервалась раньше времени.",
                "The Python download was interrupted."),
            ["ErrorPythonInstallerExit"] = (
                "Установщик Python завершился с кодом {0}. {1} Попробуйте установить Python 3.12 вручную с python.org и запустить установщик снова.",
                "The Python installer exited with code {0}. {1} Try installing Python 3.12 manually from python.org and run the installer again."),
            ["ErrorPythonInstallFailed"] = (
                "Не удалось установить Python автоматически. {0} Скачайте Python 3.12 с python.org, установите его и нажмите «Повторить».",
                "Couldn't install Python automatically. {0} Download Python 3.12 from python.org, install it, and press “Retry”."),
            ["ErrorPythonRepairFailed"] = (
                "Не удалось подготовить Python. {0}",
                "Couldn't prepare Python. {0}"),
            ["ErrorPythonNotFoundAfterInstall"] = (
                "Python установлен, но не найден в системе. Перезапустите установщик LocalBypass. Журнал: {0}",
                "Python was installed but couldn't be found. Restart the LocalBypass installer. Log: {0}"),
            ["ErrorPipMissing"] = (
                "В установленном Python нет pip, и включить его не удалось. {0} Переустановите Python с python.org и повторите попытку.",
                "The installed Python has no pip, and enabling it failed. {0} Reinstall Python from python.org and try again."),
            ["ErrorPipInstall"] = (
                "Не удалось установить библиотеки Python (cryptography, httpx[http2]). {0}",
                "Couldn't install the Python libraries (cryptography, httpx[http2]). {0}"),
            ["ErrorSignatureOwner"] = (
                "Цифровая подпись загруженного установщика Python не принадлежит Python Software Foundation.",
                "The downloaded Python installer is not signed by the Python Software Foundation."),
            ["ErrorSignatureCheck"] = (
                "Не удалось проверить цифровую подпись установщика Python. Скачайте Python 3.12 вручную с python.org и повторите попытку.",
                "Couldn't verify the Python installer's digital signature. Download Python 3.12 manually from python.org and try again."),
            ["ErrorShortcut"] = ("Не удалось создать ярлык «{0}».", "Couldn't create the shortcut “{0}”."),
            ["ErrorRegistryOpen"] = (
                "Не удалось открыть раздел реестра для удаления программы.",
                "Couldn't open the registry key for uninstalling the app."),
            ["ErrorRegistry"] = (
                "Не удалось добавить LocalBypass в список установленных программ.",
                "Couldn't add LocalBypass to the installed programs list."),
            ["ErrorAppExeMissing"] = (
                "В архиве установщика не найден LocalBypass.exe. Скачайте установщик заново.",
                "LocalBypass.exe is missing from the installer archive. Please download the installer again."),
            ["ErrorAccess"] = (
                "Windows не разрешила установщику изменить файлы установки.",
                "Windows didn't allow the installer to modify the installation files."),
            ["ErrorNetwork"] = (
                "Не удалось скачать нужные файлы из интернета.",
                "Couldn't download the required files from the internet."),
            ["ErrorWrite"] = (
                "Не удалось записать файлы установки.",
                "Couldn't write the installation files."),
            ["HintNetwork"] = (
                "Похоже, нет подключения к интернету. Проверьте сеть и нажмите «Повторить».",
                "It looks like there's no internet connection. Check your network and press “Retry”."),
            ["HintAccess"] = (
                "Windows не дала доступ к файлам. Закройте LocalBypass и нажмите «Повторить».",
                "Windows denied access to the files. Close LocalBypass and press “Retry”."),
            ["HintIo"] = (
                "Файлы заняты другой программой. Закройте LocalBypass и нажмите «Повторить».",
                "The files are in use by another program. Close LocalBypass and press “Retry”."),
            ["ErrorOpenLog"] = ("Открыть журнал", "Open log"),
            ["LogNotFound"] = (
                "Журнал ошибок пока пуст.",
                "The error log is empty so far."),

            ["ShortcutDescription"] = (
                "LocalBypass — быстрый и удобный обход блокировок",
                "LocalBypass — fast and convenient bypass"),
            ["AppComments"] = (
                "LocalBypass — быстрый и удобный обход блокировок",
                "LocalBypass — fast and convenient bypass"),
            ["UninstallDone"] = (
                "LocalBypass удалён с этого компьютера.",
                "LocalBypass has been removed from this computer.")
        };

    private static AppLanguage _current = AppLanguage.Russian;

    public static AppLanguage CurrentLanguage => _current;

    public static event EventHandler? LanguageChanged;

    public static void Initialize(AppLanguage language)
    {
        _current = language;
        ApplyDictionary(language);
    }

    public static void SetLanguage(AppLanguage language)
    {
        if (language == _current)
        {
            return;
        }

        _current = language;
        ApplyDictionary(language);
        LanguageChanged?.Invoke(null, EventArgs.Empty);
    }

    public static void Toggle()
    {
        SetLanguage(_current == AppLanguage.Russian ? AppLanguage.English : AppLanguage.Russian);
    }

    public static string Get(string key)
    {
        if (!Strings.TryGetValue(key, out var value))
        {
            return key;
        }

        return _current == AppLanguage.Russian ? value.Ru : value.En;
    }

    public static string Format(string key, params object?[] args)
    {
        var culture = _current == AppLanguage.Russian
            ? CultureInfo.GetCultureInfo("ru-RU")
            : CultureInfo.GetCultureInfo("en-US");

        try
        {
            return string.Format(culture, Get(key), args);
        }
        catch (FormatException)
        {
            return Get(key);
        }
    }

    private static void ApplyDictionary(AppLanguage language)
    {
        var app = Application.Current;
        if (app is null)
        {
            return;
        }

        var merged = app.Resources.MergedDictionaries;
        var existing = merged.FirstOrDefault(dictionary => dictionary.Contains(MarkerKey));

        var dictionary = new ResourceDictionary { [MarkerKey] = language.ToString() };
        foreach (var pair in Strings)
        {
            dictionary[pair.Key] = language == AppLanguage.Russian ? pair.Value.Ru : pair.Value.En;
        }

        if (existing is null)
        {
            merged.Add(dictionary);
            return;
        }

        var index = merged.IndexOf(existing);
        merged[index] = dictionary;
    }
}
