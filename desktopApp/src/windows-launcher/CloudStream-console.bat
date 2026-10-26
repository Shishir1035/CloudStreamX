@echo off
rem Starts CloudStream with a console window showing its log output.
"%~dp0runtime\bin\java.exe" --enable-native-access=ALL-UNNAMED -Xmx1g -Dcloudstream.home="%~dp0." -cp "%~dp0lib\*" com.lagradost.cloudstream4.MainKt
pause
