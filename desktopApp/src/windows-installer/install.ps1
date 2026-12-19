# CloudStream per-user installer. Run by setup.cmd from the extracted installer folder.
param([string]$Source = (Join-Path $PSScriptRoot 'CloudStream'))
$ErrorActionPreference = 'Stop'
$dest = Join-Path $env:LOCALAPPDATA 'Programs\CloudStream'
$versionFile = Join-Path $Source 'version.txt'
$version = if (Test-Path -LiteralPath $versionFile) { (Get-Content -LiteralPath $versionFile -Raw).Trim() } else { '0.0.0' }

Add-Type -AssemblyName System.Windows.Forms
# Stop a running copy so its files can be replaced (user data in %APPDATA% is kept)
Get-CimInstance Win32_Process -Filter "Name='javaw.exe'" -ErrorAction SilentlyContinue |
    Where-Object { $_.ExecutablePath -and $_.ExecutablePath.StartsWith("$dest\", [StringComparison]::OrdinalIgnoreCase) } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
# Copy next to the old install first; the old one is removed only after the copy worked, so a failed update keeps a working app
$staging = "$dest.new"
if (Test-Path $staging) { Remove-Item $staging -Recurse -Force }
New-Item -ItemType Directory -Path $staging -Force | Out-Null
Copy-Item -Path (Join-Path $Source '*') -Destination $staging -Recurse -Force
if (-not (Test-Path (Join-Path $staging 'runtime\bin\javaw.exe'))) { Remove-Item $staging -Recurse -Force; throw 'The installer files are incomplete.' }
if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }
Move-Item -LiteralPath $staging -Destination $dest
Copy-Item (Join-Path $PSScriptRoot 'uninstall.ps1') $dest -Force
Copy-Item (Join-Path $PSScriptRoot 'uninstall.cmd') $dest -Force

$shell = New-Object -ComObject WScript.Shell
$javaw = Join-Path $dest 'runtime\bin\javaw.exe'
$javaArgs = "--enable-native-access=ALL-UNNAMED -Xmx1g -Dcloudstream.home=`"$dest`" -cp `"$dest\lib\*`" com.lagradost.cloudstream4.MainKt"
$links = @(
    (Join-Path ([Environment]::GetFolderPath('Programs')) 'CloudStreamX.lnk'),
    (Join-Path ([Environment]::GetFolderPath('Desktop')) 'CloudStreamX.lnk')
)
foreach ($path in $links) {
    $lnk = $shell.CreateShortcut($path)
    $lnk.TargetPath = $javaw; $lnk.Arguments = $javaArgs; $lnk.WorkingDirectory = $dest
    $lnk.IconLocation = (Join-Path $dest 'CloudStream.ico'); $lnk.Description = 'CloudStreamX'
    $lnk.Save()
}

# Add/Remove Programs entry (current user, no admin rights needed)
$key = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\CloudStream'
New-Item -Path $key -Force | Out-Null
$size = [int]((Get-ChildItem $dest -Recurse -File | Measure-Object Length -Sum).Sum / 1KB)
@{
    DisplayName = 'CloudStreamX'; DisplayVersion = $version; Publisher = 'CloudStreamX'; InstallLocation = $dest
    DisplayIcon = (Join-Path $dest 'CloudStream.ico'); UninstallString = "`"$dest\uninstall.cmd`""; EstimatedSize = $size
}.GetEnumerator() | ForEach-Object { Set-ItemProperty -Path $key -Name $_.Key -Value $_.Value }
Set-ItemProperty -Path $key -Name NoModify -Value 1 -Type DWord
Set-ItemProperty -Path $key -Name NoRepair -Value 1 -Type DWord

$answer = [System.Windows.Forms.MessageBox]::Show("CloudStreamX was installed.`n`nStart it now?", 'CloudStream Setup', 'YesNo', 'Information')
if ($answer -eq 'Yes') { Start-Process -FilePath $javaw -ArgumentList $javaArgs -WorkingDirectory $dest }
