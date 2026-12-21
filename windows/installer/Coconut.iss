; Build through windows/scripts/build-installer.ps1 using a complete self-contained publish.
#if Ver < EncodeVer(6,7,1,0)
  #error Inno Setup 6.7.1 is required to build Coconut.
#endif
#if Ver >= EncodeVer(6,7,2,0)
  #error Inno Setup 6.7.1 is required to build Coconut.
#endif
#define PublishDir GetEnv("COCONUT_PUBLISH_DIR")
#define InstallerDir GetEnv("COCONUT_INSTALLER_DIR")
#define AppVersion GetEnv("COCONUT_APP_VERSION")
#if PublishDir == ""
  #error Build this installer with build-installer.ps1.
#endif
#if InstallerDir == ""
  #error Build this installer with build-installer.ps1.
#endif
#if AppVersion == ""
  #error Build this installer with build-installer.ps1.
#endif

[Setup]
AppId=Coconut.Mark33.Desktop
AppName=Coconut
AppVersion={#AppVersion}
AppVerName=Coconut {#AppVersion}
VersionInfoVersion={#AppVersion}.0
DefaultDirName={localappdata}\Programs\Coconut
DefaultGroupName=Coconut
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
UninstallDisplayName=Coconut
UninstallDisplayIcon={app}\Mark33.Windows.Companion.exe
AppMutex=Local\MARK33.Windows.Companion
CloseApplications=no
RestartApplications=no
OutputDir={#InstallerDir}
OutputBaseFilename=Coconut-Setup-{#AppVersion}-x64
Compression=lzma2
SolidCompression=yes
WizardStyle=modern

[Tasks]
Name: "desktopicon"; Description: "Create a Desktop shortcut"; Flags: unchecked

[Files]
Source: "{#PublishDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\Coconut"; Filename: "{app}\Mark33.Windows.Companion.exe"; WorkingDir: "{app}"
Name: "{autodesktop}\Coconut"; Filename: "{app}\Mark33.Windows.Companion.exe"; WorkingDir: "{app}"; Tasks: desktopicon

[Run]
Filename: "{app}\Mark33.Windows.Companion.exe"; Description: "Launch Coconut"; WorkingDir: "{app}"; Flags: nowait postinstall skipifsilent
