@echo off
setlocal EnableExtensions

for %%f in ("%~dp0..") do set "ROOT=%%~ff"
set "JAVA_HOME=D:\Android\jdk17"
set "ANDROID_HOME=D:\Android\Sdk"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
set "APK=%ROOT%\app\build\outputs\apk\debug\app-debug.apk"
set "OUT=%ROOT%\TextNoi.apk"

cd /d "%ROOT%"

rem Giai ma keystore debug dung chung (de CI va may nay ky giong nhau).
if not exist "%ROOT%\keystore\debug.keystore" (
    if exist "%ROOT%\keystore\debug.keystore.b64" (
        echo Giai ma keystore debug dung chung...
        certutil -decode "%ROOT%\keystore\debug.keystore.b64" "%ROOT%\keystore\debug.keystore" >nul
        if errorlevel 1 echo [WARNING] Khong giai ma duoc keystore, se dung keystore mac dinh cua may.
    )
)

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [ERROR] Khong tim thay JDK tai %JAVA_HOME%
    goto :fail
)

echo [1/2] Bien dich APK (assembleDebug)...
call gradlew.bat assembleDebug --console=plain
if errorlevel 1 goto :fail
if not exist "%APK%" goto :failNoApk

echo [2/2] Chep ra TextNoi.apk o thu muc goc...
copy /Y "%APK%" "%OUT%" >nul
if errorlevel 1 goto :fail
rem copy giu nguyen "ngay sua" cua file nguon; touch lai de de thay file da cap nhat.
copy /b "%OUT%"+,, >nul 2>&1

echo.
echo Xong: %OUT%
for %%f in ("%OUT%") do echo Kich thuoc: %%~zf bytes   Thoi gian: %%~tf
set "HASH="
for /f "skip=1 delims=" %%h in ('certutil -hashfile "%OUT%" SHA256') do if not defined HASH set "HASH=%%h"
if defined HASH echo SHA256: %HASH%
endlocal
exit /b 0

:failNoApk
echo [ERROR] Khong thay file APK sau khi build: %APK%

:fail
echo.
echo THAT BAI - xem thong bao phia tren.
pause
endlocal
exit /b 1