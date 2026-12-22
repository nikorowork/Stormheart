@echo off
setlocal
cd /d "%~dp0"
call "%~dp0gradlew.bat" --console=plain build
set "RESULT=%ERRORLEVEL%"
if not "%RESULT%"=="0" pause
exit /b %RESULT%
