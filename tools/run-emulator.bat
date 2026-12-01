@echo off
setlocal EnableExtensions

set "ROOT=%~dp0.."
set "JAVA_HOME=D:\Android\jdk17"
set "ANDROID_HOME=D:\Android\Sdk"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
set "EMULATOR=%ANDROID_HOME%\emulator\emulator.exe"
set "AVD=kivy_test"
set "APP_ID=com.textnoi.app"
set "APK=%ROOT%\app\build\outputs\apk\debug\app-debug.apk"

cd /d "%ROOT%"

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [ERROR] JDK not found at %JAVA_HOME%
    goto :fail
)
if not exist "%EMULATOR%" (
    echo [ERROR] Emulator not found at %EMULATOR%
    goto :fail
)

echo [1/5] Building APK...
call gradlew.bat assembleDebug --console=plain
if errorlevel 1 goto :fail
if not exist "%APK%" goto :fail

echo [2/5] Checking emulator...
"%ADB%" start-server >nul 2>&1
"%ADB%" devices | findstr /r "^emulator-[0-9][0-9]*.*device" >nul
if not errorlevel 1 (
    echo       Emulator already running.
) else (
    echo       Starting AVD %AVD% ...
    start "Android Emulator - %AVD%" "%EMULATOR%" -avd %AVD% -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot-save
)

echo [3/5] Waiting for boot...
"%ADB%" wait-for-device
set /a tries=0
:waitboot
set /a tries+=1
"%ADB%" shell getprop sys.boot_completed 2>nul | findstr /b "1" >nul
if not errorlevel 1 goto :booted
if %tries% geq 90 goto :fail
ping -n 4 127.0.0.1 >nul
goto :waitboot
:booted
echo       Booted.

echo [4/5] Granting overlay permission...
"%ADB%" shell appops set %APP_ID% SYSTEM_ALERT_WINDOW allow >nul 2>&1

echo [5/5] Installing and launching...
"%ADB%" install -r "%APK%"
if errorlevel 1 goto :fail
"%ADB%" shell am start -n %APP_ID%/.MainActivity >nul
if errorlevel 1 goto :fail

echo.
echo Done. App is running on emulator-5554.
echo Close the emulator window to stop it.
endlocal
exit /b 0

:fail
echo.
echo FAILED - see messages above.
pause
endlocal
exit /b 1
