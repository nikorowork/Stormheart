@echo off
setlocal
cd /d "%~dp0"
call "%~dp0gradlew.bat" --console=plain runGameTestServer
set "RESULT=%ERRORLEVEL%"
if not "%RESULT%"=="0" pause
exit /b %RESULT%
