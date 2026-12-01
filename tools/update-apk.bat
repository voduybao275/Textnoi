@echo off
setlocal EnableExtensions

for %%f in ("%~dp0..") do set "ROOT=%%~ff"
set "JAVA_HOME=D:\Android\jdk17"
set "ANDROID_HOME=D:\Android\Sdk"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
set "APK=%ROOT%\app\build\outputs\apk\debug\app-debug.apk"
set "OUT=%ROOT%\TextNoi.apk"

cd /d "%ROOT%"

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [ERROR] JDK not found at %JAVA_HOME%
    goto :fail
)

echo [1/2] Building APK...
echo       Gradle chi rebuild khi code thay doi; neu khong doi se la UP-TO-DATE
call gradlew.bat assembleDebug --console=plain
if errorlevel 1 goto :fail
if not exist "%APK%" goto :fail

echo [2/2] Copying to TextNoi.apk...
copy /Y "%APK%" "%OUT%" >nul
if errorlevel 1 goto :fail
rem copy giu nguyen "ngay sua" cua file nguon; touch lai de de thay file da cap nhat.
copy /b "%OUT%"+,, >nul 2>&1

echo.
echo Done: %OUT%
for %%f in ("%OUT%") do echo Size: %%~zf bytes   Time: %%~tf
set "HASH="
for /f "skip=1 delims=" %%h in ('certutil -hashfile "%OUT%" SHA256') do if not defined HASH set "HASH=%%h"
if defined HASH echo SHA256: %HASH%
endlocal
exit /b 0

:fail
echo.
echo FAILED - see messages above.
pause
endlocal
exit /b 1
