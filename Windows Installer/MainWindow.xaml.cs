using System.ComponentModel;
using System.Diagnostics;
using System.Text;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using LocalBypassInstaller.Models;
using LocalBypassInstaller.Services;
using Localization = LocalBypassInstaller.Services.Localization;

namespace LocalBypassInstaller;

public partial class MainWindow : Window
{
    private static readonly Geometry MoonGeometry = Geometry.Parse(
        "M 9.8,2.3 A 6,6 0 1 0 13.7,9.9 A 4.6,4.6 0 0 1 9.8,2.3 Z");

    private static readonly Geometry SunGeometry = CreateSunGeometry();

    private static readonly string ErrorLogPath = Path.Combine(Path.GetTempPath(), "LocalBypassSetup.log");

    private readonly Border[] _stepChips;
    private readonly Border[] _stepDots;
    private readonly TextBlock[] _stepDotTexts;
    private readonly TextBlock[] _stepLabels;

    private CancellationTokenSource _cts = new();
    private InstallStage _currentStage = InstallStage.Preparing;
    private InstallResult? _lastResult;
    private Exception? _lastError;
    private string? _lastErrorTitleKey;
    private bool _isUpdate;
    private bool _busy;

    public MainWindow()
    {
        InitializeComponent();

        _stepChips = new[] { StepFilesChip, StepPythonChip, StepLibsChip };
        _stepDots = new[] { StepFilesDot, StepPythonDot, StepLibsDot };
        _stepDotTexts = new[] { StepFilesDotText, StepPythonDotText, StepLibsDotText };
        _stepLabels = new[] { StepFilesLabel, StepPythonLabel, StepLibsLabel };

        WindowSurface.Opacity = 0;

        InstallPathText.Text = AppPaths.InstallDirectory;
        InstallPathText.ToolTip = AppPaths.InstallDirectory;
        SuccessPathText.Text = AppPaths.InstallDirectory;

        UpdateHeaderButtons();
        SetStepVisuals(InstallStage.Preparing);

        Localization.LanguageChanged += OnLanguageChanged;
        ThemeManager.ThemeChanged += OnThemeChanged;
    }

    private async void Window_Loaded(object sender, RoutedEventArgs e)
    {
        AnimateWindowIn();

        _isUpdate = AppPaths.IsInstalled();
        ApplyModeVisuals();

        if (!_isUpdate)
        {
            ShowView(WelcomeView);
            return;
        }

        ProgressTitle.Text = Localization.Get("ProgressUpdatingTitle");
        StatusText.Text = Localization.Get("StatusSoon");
        ShowView(ProgressView);

        try
        {
            await Task.Delay(350, _cts.Token);
        }
        catch (OperationCanceledException)
        {
            return;
        }

        await RunAsync(isUpdate: true);
    }

    private async Task RunAsync(bool isUpdate)
    {
        if (_busy)
        {
            return;
        }

        SetBusy(true);
        _isUpdate = isUpdate;
        _lastResult = null;
        _lastError = null;
        _lastErrorTitleKey = null;

        StageProgressBar.BeginAnimation(ProgressBar.ValueProperty, null);
        StageProgressBar.Value = 0;
        StageProgressBar.IsIndeterminate = true;
        PercentText.Text = "…";
        DetailText.Text = "…";
        ProgressTitle.Text = Localization.Get(isUpdate ? "ProgressUpdatingTitle" : "ProgressInstallingTitle");
        StatusText.Text = Localization.Get("StatusReady");
        ApplyModeVisuals();
        SetStepVisuals(InstallStage.Preparing);
        ShowView(ProgressView);

        try
        {
            var service = new InstallationService(new Progress<InstallerUpdate>(OnInstallerUpdate));
            var result = await service.RunAsync(isUpdate, _cts.Token);
            SetBusy(false);
            ShowSuccess(result);
        }
        catch (OperationCanceledException)
        {
            SetBusy(false);
        }
        catch (Exception ex)
        {
            SetBusy(false);
            ShowError(ex);
        }
    }

    private void SetBusy(bool busy)
    {
        _busy = busy;
        LanguageButton.IsEnabled = !busy;
    }

    private void OnInstallerUpdate(InstallerUpdate update)
    {
        if (!_busy)
        {
            return;
        }

        ProgressTitle.Text = update.Title;
        StatusText.Text = update.Status;
        DetailText.Text = string.IsNullOrWhiteSpace(update.Detail) ? "…" : update.Detail;
        SetStepVisuals(update.Stage);

        if (update.IsIndeterminate)
        {
            StageProgressBar.IsIndeterminate = true;
            PercentText.Text = "…";
        }
        else
        {
            StageProgressBar.IsIndeterminate = false;
            AnimateProgress(update.Percent);
            PercentText.Text = $"{Math.Round(update.Percent):0}%";
        }
    }

    private void ShowSuccess(InstallResult result)
    {
        _lastResult = result;
        _lastError = null;
        _lastErrorTitleKey = null;

        ApplySuccessText(result);
        SetStepVisuals(InstallStage.Finished);
        ShowView(SuccessView);
    }

    private void ApplySuccessText(InstallResult result)
    {
        SuccessTitle.Text = Localization.Get(
            result.WasUpdate ? "SuccessUpdatedTitle" : "SuccessInstalledTitle");
        SuccessSubtitle.Text = Localization.Get(
            result.WasUpdate ? "SuccessUpdatedSubtitle" : "SuccessInstalledSubtitle");
    }

    private void ShowError(Exception exception, string? titleKey = null)
    {
        LogError(exception);

        _lastError = exception;
        _lastErrorTitleKey = titleKey;

        ApplyErrorText(exception);
        ShowView(ErrorView);
    }

    private void ApplyErrorText(Exception exception)
    {
        ErrorTitle.Text = Localization.Get(
            _lastErrorTitleKey ?? (_isUpdate ? "ErrorUpdateTitle" : "ErrorInstallTitle"));
        ErrorMessage.Text = BuildErrorMessage(exception);
        ErrorHint.Text = BuildHint(exception);
    }

    private static string BuildErrorMessage(Exception exception)
    {
        if (exception is LocalizedInstallerException localized)
        {
            return localized.GetMessage();
        }

        if (exception is InstallerException)
        {
            return exception.Message;
        }

        if (Contains<UnauthorizedAccessException>(exception))
        {
            return Localization.Get("ErrorAccess");
        }

        if (Contains<HttpRequestException>(exception))
        {
            return Localization.Get("ErrorNetwork");
        }

        if (Contains<IOException>(exception))
        {
            return Localization.Get("ErrorWrite");
        }

        return Localization.Get("ErrorUnknown");
    }

    private static string BuildHint(Exception exception)
    {
        if (Contains<HttpRequestException>(exception))
        {
            return Localization.Get("HintNetwork");
        }

        if (Contains<UnauthorizedAccessException>(exception))
        {
            return Localization.Get("HintAccess");
        }

        if (Contains<IOException>(exception))
        {
            return Localization.Get("HintIo");
        }

        return Localization.Get("HintGeneric");
    }

    private static bool Contains<TException>(Exception exception)
        where TException : Exception
    {
        for (Exception? current = exception; current is not null; current = current.InnerException)
        {
            if (current is TException)
            {
                return true;
            }
        }

        return false;
    }

    private static void LogError(Exception exception)
    {
        try
        {
            File.AppendAllText(
                ErrorLogPath,
                $"[{DateTime.Now:O}] {exception}{Environment.NewLine}{Environment.NewLine}",
                Encoding.UTF8);
        }
        catch (Exception)
        {
            // Diagnostics must never break the installer.
        }
    }

    private void AnimateProgress(double value)
    {
        var animation = new DoubleAnimation
        {
            To = Math.Clamp(value, 0, 100),
            Duration = TimeSpan.FromMilliseconds(320),
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut },
            FillBehavior = FillBehavior.HoldEnd
        };

        StageProgressBar.BeginAnimation(ProgressBar.ValueProperty, animation);
    }

    private void SetStepVisuals(InstallStage stage)
    {
        _currentStage = stage;

        var activeIndex = stage switch
        {
            InstallStage.Preparing or InstallStage.Files => 0,
            InstallStage.Python => 1,
            InstallStage.Dependencies => 2,
            InstallStage.Finished => 3,
            _ => 0
        };

        var primary = (Brush)FindResource("PrimaryBrush");
        var onPrimary = (Brush)FindResource("OnPrimaryBrush");
        var secondary = (Brush)FindResource("SecondaryContainerBrush");
        var onSurface = (Brush)FindResource("OnSurfaceBrush");
        var onSurfaceVariant = (Brush)FindResource("OnSurfaceVariantBrush");
        var outline = (Brush)FindResource("OutlineBrush");

        for (var index = 0; index < _stepChips.Length; index++)
        {
            var chip = _stepChips[index];
            var dot = _stepDots[index];
            var dotText = _stepDotTexts[index];
            var label = _stepLabels[index];

            if (index < activeIndex)
            {
                chip.Background = Brushes.Transparent;
                dot.Background = primary;
                dotText.Text = "✓";
                dotText.Foreground = onPrimary;
                label.Foreground = onSurfaceVariant;
                label.Opacity = 1;
            }
            else if (index == activeIndex)
            {
                chip.Background = secondary;
                dot.Background = primary;
                dotText.Text = (index + 1).ToString();
                dotText.Foreground = onPrimary;
                label.Foreground = onSurface;
                label.Opacity = 1;
            }
            else
            {
                chip.Background = Brushes.Transparent;
                dot.Background = secondary;
                dotText.Text = (index + 1).ToString();
                dotText.Foreground = primary;
                label.Foreground = outline;
                label.Opacity = 0.72;
            }
        }
    }

    private void ApplyModeVisuals()
    {
        ModeChipText.Text = Localization.Get(_isUpdate ? "ModeUpdate" : "ModeInstall");
        ModeChip.Background = (Brush)FindResource(
            _isUpdate ? "TertiaryContainerBrush" : "PrimaryContainerBrush");
        ModeChipText.Foreground = (Brush)FindResource(
            _isUpdate ? "OnTertiaryContainerBrush" : "OnPrimaryContainerBrush");
    }

    private void UpdateHeaderButtons()
    {
        var isDark = ThemeManager.CurrentTheme == AppTheme.Dark;
        ThemeIconPath.Data = isDark ? SunGeometry : MoonGeometry;
        ThemeButton.ToolTip = Localization.Get(isDark ? "ThemeTooltipDark" : "ThemeTooltipLight");
        LanguageButtonText.Text = Localization.Get("LanguageSwitchLabel");
        LanguageButton.ToolTip = Localization.Get("LanguageTooltip");
    }

    private void OnLanguageChanged(object? sender, EventArgs e)
    {
        if (!Dispatcher.CheckAccess())
        {
            Dispatcher.BeginInvoke(new Action(RefreshLocalizedText));
            return;
        }

        RefreshLocalizedText();
    }

    private void RefreshLocalizedText()
    {
        ApplyModeVisuals();
        UpdateHeaderButtons();

        if (_lastResult is not null && SuccessView.Visibility == Visibility.Visible)
        {
            ApplySuccessText(_lastResult);
            return;
        }

        if (_lastError is not null && ErrorView.Visibility == Visibility.Visible)
        {
            ApplyErrorText(_lastError);
            return;
        }

        if (_busy)
        {
            return;
        }

        ProgressTitle.Text = Localization.Get(_isUpdate ? "ProgressUpdatingTitle" : "ProgressInstallingTitle");
        if (ProgressView.Visibility == Visibility.Visible)
        {
            StatusText.Text = Localization.Get("StatusSoon");
        }
    }

    private void OnThemeChanged(object? sender, EventArgs e)
    {
        if (!Dispatcher.CheckAccess())
        {
            Dispatcher.BeginInvoke(new Action(ApplyThemeVisuals));
            return;
        }

        ApplyThemeVisuals();
    }

    private void ApplyThemeVisuals()
    {
        ApplyModeVisuals();
        SetStepVisuals(_currentStage);
        UpdateHeaderButtons();
    }

    private void ShowView(FrameworkElement view)
    {
        foreach (var candidate in new FrameworkElement[] { WelcomeView, ProgressView, SuccessView, ErrorView })
        {
            if (!ReferenceEquals(candidate, view))
            {
                candidate.Visibility = Visibility.Collapsed;
            }
        }

        view.Visibility = Visibility.Visible;
        view.Opacity = 0;
        var translate = new TranslateTransform(0, 10);
        view.RenderTransform = translate;

        var storyboard = new Storyboard();
        var fade = new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(230))
        {
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut }
        };
        Storyboard.SetTarget(fade, view);
        Storyboard.SetTargetProperty(fade, new PropertyPath(UIElement.OpacityProperty));

        var move = new DoubleAnimation(10, 0, TimeSpan.FromMilliseconds(270))
        {
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut }
        };
        Storyboard.SetTarget(move, translate);
        Storyboard.SetTargetProperty(move, new PropertyPath(TranslateTransform.YProperty));

        storyboard.Children.Add(fade);
        storyboard.Children.Add(move);
        storyboard.Begin();
    }

    private void AnimateWindowIn()
    {
        WindowSurface.Opacity = 0;

        var storyboard = new Storyboard();

        var fade = new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(220))
        {
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut }
        };
        Storyboard.SetTarget(fade, WindowSurface);
        Storyboard.SetTargetProperty(fade, new PropertyPath(UIElement.OpacityProperty));

        storyboard.Children.Add(fade);
        storyboard.Begin();
    }

    private static Geometry CreateSunGeometry()
    {
        var group = new GeometryGroup { FillRule = FillRule.Nonzero };
        group.Children.Add(Geometry.Parse("M 8,4.7 A 3.3,3.3 0 1 1 7.9,4.7 Z"));
        group.Children.Add(Geometry.Parse(
            "M 8,1.5 L 8,3.1 M 8,12.9 L 8,14.5 M 1.5,8 L 3.1,8 M 12.9,8 L 14.5,8 " +
            "M 3.4,3.4 L 4.5,4.5 M 11.5,11.5 L 12.6,12.6 M 12.6,3.4 L 11.5,4.5 M 4.5,11.5 L 3.4,12.6"));
        return group;
    }

    private void Header_MouseLeftButtonDown(object sender, MouseButtonEventArgs e)
    {
        if (e.ChangedButton != MouseButton.Left || IsInteractive(e.OriginalSource as DependencyObject))
        {
            return;
        }

        try
        {
            DragMove();
        }
        catch (InvalidOperationException)
        {
            // The mouse button was released before the drag started.
        }
    }

    private static bool IsInteractive(DependencyObject? source)
    {
        while (source is not null)
        {
            if (source is ButtonBase)
            {
                return true;
            }

            try
            {
                source = VisualTreeHelper.GetParent(source);
            }
            catch (InvalidOperationException)
            {
                return false;
            }
        }

        return false;
    }

    private void Theme_Click(object sender, RoutedEventArgs e)
    {
        ThemeManager.Toggle();
    }

    private void Language_Click(object sender, RoutedEventArgs e)
    {
        if (_busy)
        {
            return;
        }

        Localization.Toggle();
    }

    private void Install_Click(object sender, RoutedEventArgs e)
    {
        _ = RunAsync(isUpdate: false);
    }

    private void Retry_Click(object sender, RoutedEventArgs e)
    {
        if (_busy)
        {
            return;
        }

        _cts.Dispose();
        _cts = new CancellationTokenSource();
        _ = RunAsync(_isUpdate);
    }

    private void OpenLog_Click(object sender, RoutedEventArgs e)
    {
        try
        {
            if (!File.Exists(ErrorLogPath))
            {
                MessageBox.Show(
                    this,
                    Localization.Get("LogNotFound"),
                    Localization.Get("AppName"),
                    MessageBoxButton.OK,
                    MessageBoxImage.Information);
                return;
            }

            Process.Start(new ProcessStartInfo
            {
                FileName = ErrorLogPath,
                UseShellExecute = true
            });
        }
        catch (Exception)
        {
            // Nothing else can be done if the log cannot be opened.
        }
    }

    private void Minimize_Click(object sender, RoutedEventArgs e)
    {
        WindowState = WindowState.Minimized;
    }

    private void Close_Click(object sender, RoutedEventArgs e)
    {
        Close();
    }

    private void Window_KeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Escape)
        {
            Close();
        }
    }

    private void Window_Closing(object? sender, CancelEventArgs e)
    {
        if (_busy)
        {
            var result = MessageBox.Show(
                this,
                Localization.Get("ConfirmCloseMessage"),
                Localization.Get("ConfirmCloseTitle"),
                MessageBoxButton.YesNo,
                MessageBoxImage.Question);

            if (result != MessageBoxResult.Yes)
            {
                e.Cancel = true;
                return;
            }
        }

        _cts.Cancel();
    }

    protected override void OnClosed(EventArgs e)
    {
        Localization.LanguageChanged -= OnLanguageChanged;
        ThemeManager.ThemeChanged -= OnThemeChanged;
        base.OnClosed(e);
    }
}
