# Removes CloudStreamX (the app, shortcuts and registry entry). Your library, settings, downloads and extensions are kept.
param([string]$Dest)
$ErrorActionPreference = 'SilentlyContinue'
Add-Type -AssemblyName System.Windows.Forms
$resolved = if ($Dest) { Resolve-Path -LiteralPath $Dest }
$target = if ($resolved) { $resolved.Path.TrimEnd('\') }
# Only ever touch a real CloudStream install: an empty or wrong folder would otherwise match every javaw.exe below
# and hand an arbitrary path to rmdir.
if (-not $target -or -not (Test-Path -LiteralPath (Join-Path $target 'lib')) -or -not (Test-Path -LiteralPath (Join-Path $target 'runtime\bin\javaw.exe'))) {
    [System.Windows.Forms.MessageBox]::Show("CloudStreamX was not found in:`n$Dest", 'CloudStream Uninstall', 'OK', 'Error') | Out-Null
    exit 1
}
$ask = [System.Windows.Forms.MessageBox]::Show("Remove CloudStreamX?`n`nYour library, settings and downloads are kept.", 'CloudStream Uninstall', 'YesNo', 'Question')
if ($ask -ne 'Yes') { exit }
Get-CimInstance Win32_Process -Filter "Name='javaw.exe'" | Where-Object { $_.ExecutablePath -and $_.ExecutablePath.StartsWith("$target\", [StringComparison]::OrdinalIgnoreCase) } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
Remove-Item (Join-Path ([Environment]::GetFolderPath('Programs')) 'CloudStreamX.lnk') -Force
Remove-Item (Join-Path ([Environment]::GetFolderPath('Desktop')) 'CloudStreamX.lnk') -Force
Remove-Item 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\CloudStream' -Recurse -Force
# The script lives inside the folder it deletes, so hand deletion to a detached shell that waits a moment
Start-Process cmd.exe -ArgumentList "/c ping -n 3 127.0.0.1 >nul & rmdir /s /q `"$target`"" -WindowStyle Hidden
