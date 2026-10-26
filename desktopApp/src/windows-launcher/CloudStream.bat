@echo off
rem Starts CloudStream with the bundled Java runtime, no console window.
start "" "%~dp0runtime\bin\javaw.exe" --enable-native-access=ALL-UNNAMED -Xmx1g -Dcloudstream.home="%~dp0." -cp "%~dp0lib\*" com.lagradost.cloudstream4.MainKt
