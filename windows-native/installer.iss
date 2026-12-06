#ifndef AppVersion
  #define AppVersion "1.0.14"
#endif
#ifndef PublishDir
  #define PublishDir "..\dist\win-x64"
#endif
#ifndef OutputDir
  #define OutputDir "..\dist"
#endif

[Setup]
AppId={{8E5F2A7D-3B19-4C8E-9A41-7C2E9D1B0F44}
AppName=Advaita GranthaaH
AppVersion={#AppVersion}
AppVerName=Advaita GranthaaH {#AppVersion}
AppPublisher=Advaita GranthaaH
DefaultDirName={commonpf64}\Advaita GranthaaH
DefaultGroupName=Advaita GranthaaH
DisableProgramGroupPage=yes
SetupIconFile=..\resources\AppIcon.ico
UninstallDisplayIcon={app}\AdvaitaGranthaaH.exe
OutputDir={#OutputDir}
OutputBaseFilename=Advaita.GranthaaH_{#AppVersion}_win-x64-setup
Compression=lzma2/fast
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
PrivilegesRequired=admin
Uninstallable=not IsPortable

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Check: not IsPortable

[Files]
Source: "{#PublishDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "portable.marker"; DestDir: "{app}"; Flags: ignoreversion; Check: IsPortable

[InstallDelete]
Type: files; Name: "{app}\portable.marker"; Check: not IsPortable

[Icons]
Name: "{group}\Advaita GranthaaH"; Filename: "{app}\AdvaitaGranthaaH.exe"; Check: not IsPortable
Name: "{group}\Uninstall Advaita GranthaaH"; Filename: "{uninstallexe}"; Check: not IsPortable
Name: "{autodesktop}\Advaita GranthaaH"; Filename: "{app}\AdvaitaGranthaaH.exe"; Tasks: desktopicon; Check: not IsPortable

[Run]
Filename: "{app}\AdvaitaGranthaaH.exe"; Description: "{cm:LaunchProgram,Advaita GranthaaH}"; Flags: nowait postinstall skipifsilent

[Code]
var
  ModePage: TInputOptionWizardPage;
  LastModeIndex: Integer;

procedure InitializeWizard;
begin
  ModePage := CreateInputOptionPage(
    wpWelcome,
    'Installation Mode',
    'Choose how you want to install Advaita GranthaaH',
    'Select Standard Install (Program Files) or Portable (keeps all files & user data inside one subfolder).',
    True,
    False
  );
  ModePage.Add('Install to Program Files (Recommended) — Creates Start Menu shortcut & uninstaller');
  ModePage.Add('Portable Mode — Keeps all files & bookmarks in one self-contained subfolder');
  ModePage.SelectedValueIndex := 0;
  LastModeIndex := 0;
end;

function IsPortable: Boolean;
begin
  Result := Assigned(ModePage) and (ModePage.SelectedValueIndex = 1);
end;

procedure CurPageChanged(CurPageID: Integer);
begin
  if CurPageID = wpSelectDir then
  begin
    if ModePage.SelectedValueIndex <> LastModeIndex then
    begin
      LastModeIndex := ModePage.SelectedValueIndex;
      if IsPortable then
        WizardForm.DirEdit.Text := ExpandConstant('{userdesktop}\Advaita GranthaaH')
      else
        WizardForm.DirEdit.Text := ExpandConstant('{commonpf64}\Advaita GranthaaH');
    end;
  end;
end;
