@echo off
:: Copy to %TEMP% first: the script deletes the folder it lives in.
copy /y "%~dp0uninstall.ps1" "%TEMP%\cloudstream-uninstall.ps1" >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%TEMP%\cloudstream-uninstall.ps1" -Dest "%~dp0."
