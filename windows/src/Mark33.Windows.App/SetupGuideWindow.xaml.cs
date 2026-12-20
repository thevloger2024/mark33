using System.Windows;

namespace Mark33.Windows.App;

public sealed record SetupGuideStep(string Title, string State, string Detail);

public partial class SetupGuideWindow : Window
{
    private readonly Func<IReadOnlyList<SetupGuideStep>> _getSteps;
    private readonly Action _openWorkspace;

    public SetupGuideWindow(Func<IReadOnlyList<SetupGuideStep>> getSteps, Action openWorkspace)
    {
        _getSteps = getSteps;
        _openWorkspace = openWorkspace;
        InitializeComponent();
        RefreshSteps();
    }

    private void RefreshSteps() => Steps.ItemsSource = _getSteps();
    private void OnRefresh(object sender, RoutedEventArgs e) => RefreshSteps();
    private void OnClose(object sender, RoutedEventArgs e) => Close();

    private void OnOpenWorkspace(object sender, RoutedEventArgs e)
    {
        Close();
        _openWorkspace();
    }
}
