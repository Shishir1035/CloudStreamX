# Removes CloudStream (the app, shortcuts and registry entry). Your library, settings, downloads and extensions are kept.
param([string]$Dest)
$ErrorActionPreference = 'SilentlyContinue'
Add-Type -AssemblyName System.Windows.Forms
$dest = (Resolve-Path $Dest).Path.TrimEnd('\')
$ask = [System.Windows.Forms.MessageBox]::Show("Remove CloudStream?`n`nYour library, settings and downloads are kept.", 'CloudStream Uninstall', 'YesNo', 'Question')
if ($ask -ne 'Yes') { exit }
Get-CimInstance Win32_Process -Filter "Name='javaw.exe'" | Where-Object { $_.ExecutablePath -like "$dest*" } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
Remove-Item (Join-Path ([Environment]::GetFolderPath('Programs')) 'CloudStream.lnk') -Force
Remove-Item (Join-Path ([Environment]::GetFolderPath('Desktop')) 'CloudStream.lnk') -Force
Remove-Item 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\CloudStream' -Recurse -Force
# The script lives inside the folder it deletes, so hand deletion to a detached shell that waits a moment
Start-Process cmd.exe -ArgumentList "/c ping -n 3 127.0.0.1 >nul & rmdir /s /q `"$dest`"" -WindowStyle Hidden
