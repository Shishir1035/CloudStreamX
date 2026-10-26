@echo off
rem Runs CloudStream with a console so errors are visible, then a quick self-test.
"%~dp0runtime\bin\java.exe" --enable-native-access=ALL-UNNAMED -cp "%~dp0lib\*" com.lagradost.cloudstream4.MainKt --selftest
pause
