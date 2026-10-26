@echo off
rem Starts CloudStream with a console window showing its log output.
"%~dp0runtime\bin\java.exe" --enable-native-access=ALL-UNNAMED -Xmx1g -cp "%~dp0lib\*" com.lagradost.cloudstream4.MainKt
pause
