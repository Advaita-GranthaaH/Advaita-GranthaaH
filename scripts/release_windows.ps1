$ErrorActionPreference = "Stop"

$RootDir = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
Set-Location $RootDir

$Version = (Get-Content "VERSION" -Raw).Trim()
$Tag = "v$Version"
$PublishDir = Join-Path $RootDir "dist\win-x64"
$DistDir = Join-Path $RootDir "dist"
$SetupExe = Join-Path $DistDir "Advaita.GranthaaH_${Version}_win-x64-setup.exe"

Write-Host "=== Running Core Unit & Integration Tests ($Tag) ==="
dotnet test "windows-native\AdvaitaGranthaaH.Tests\AdvaitaGranthaaH.Tests.csproj" -c Release
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "=== Publishing Windows WPF App ($Tag) ==="
if (Test-Path $PublishDir) { Remove-Item $PublishDir -Recurse -Force }
dotnet publish "windows-native\AdvaitaGranthaaH.Wpf\AdvaitaGranthaaH.Wpf.csproj" `
    -c Release `
    -r win-x64 `
    --self-contained true `
    -p:PublishSingleFile=true `
    -p:IncludeNativeLibrariesForSelfExtract=true `
    -p:Version=$Version `
    -o $PublishDir
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "=== Building Single-File Installer (Setup.exe) ==="
$Iscc = Get-Command iscc -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
if (-not $Iscc) {
    $Candidates = @(
        "C:\Program Files (x86)\Inno Setup 6\ISCC.exe",
        (Join-Path $env:LOCALAPPDATA "Programs\Inno Setup 6\ISCC.exe"),
        "C:\Program Files\Inno Setup 6\ISCC.exe"
    )
    $Iscc = $Candidates | Where-Object { Test-Path $_ } | Select-Object -First 1
    if (-not $Iscc) {
        throw "Inno Setup 6 (ISCC.exe) not found. Install Inno Setup 6 and retry."
    }
}

& $Iscc "/DAppVersion=$Version" "/DPublishDir=..\dist\win-x64" "/DOutputDir=..\dist" "windows-native\installer.iss"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

if (-not (Test-Path $SetupExe)) {
    throw "Expected installer not found at $SetupExe"
}

git pull --rebase origin main
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
git push origin HEAD
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$ErrorActionPreference = "Continue"
gh release view $Tag 2>$null | Out-Null
$releaseExists = ($LASTEXITCODE -eq 0)
$ErrorActionPreference = "Stop"
if ($releaseExists) {
    Write-Host "=== Uploading $(Split-Path $SetupExe -Leaf) to existing release $Tag ==="
    gh release upload $Tag $SetupExe --clobber
} else {
    git tag -f $Tag
    git push origin "refs/tags/${Tag}" --force
    Write-Host "=== Creating release $Tag with $(Split-Path $SetupExe -Leaf) ==="
    $ErrorActionPreference = "Continue"
    $PrevTag = git describe --tags --abbrev=0 --match "v*" "${Tag}^" 2>$null
    if ($LASTEXITCODE -ne 0) { $PrevTag = $null }
    $ErrorActionPreference = "Stop"
    $Range = if ($PrevTag) { "${PrevTag}..HEAD" } else { "HEAD" }
    $Commits = git log $Range --no-merges --pretty=format:"%h`t%s" | Where-Object { $_ -and ($_ -notmatch "`tchore: bump version") }
    $NotesPath = [System.IO.Path]::GetTempFileName()
    $Lines = @(
        "अद्वैतग्रन्थाः — 100% ऑफ़्लाइन् संस्कृतग्रन्थाध्ययनम् (SQLite FTS5).",
        "",
        "## Changelog",
        "",
        "### Windows (``windows-native``)"
    )
    if ($Commits) {
        foreach ($c in $Commits) {
            $parts = $c -split "`t", 2
            $Lines += "- $($parts[1]) (``$($parts[0])``)"
        }
    } else {
        $Lines += "- Release ``$Tag``"
    }
    Set-Content -Path $NotesPath -Value ($Lines -join "`n") -Encoding UTF8
    gh release create $Tag $SetupExe --title "Advaita GranthaaH $Tag" --notes-file $NotesPath
    Remove-Item $NotesPath -Force -ErrorAction SilentlyContinue
}

Write-Host "Done: https://github.com/param1903/Advaita-GranthaaH-Desktop/releases/tag/$Tag"
