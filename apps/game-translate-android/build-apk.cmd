@echo off
chcp 65001 >nul
setlocal EnableExtensions DisableDelayedExpansion
title Build GameTranslate VI APK

rem Build APK debug của dự án Android Anh sang Việt.
rem Chạy file này từ Explorer; không cần mở PowerShell hoặc gõ lệnh Gradle.
pushd "%~dp0"
if errorlevel 1 goto :loi_thu_muc

echo.
echo ========================================================
echo   GameTranslate VI - Build APK Android tren Windows
echo ========================================================
echo.

rem Gradle 8.9 chay duoc voi JDK 17 den 22 (JDK 23 can Gradle moi hon).
set "JAVAC_BIN="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC_BIN=%JAVA_HOME%\bin\javac.exe"
if defined JAVAC_BIN (
    call :kiem_tra_java
    if not errorlevel 1 goto :da_co_java
)
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\javac.exe" (
    set "JAVAC_BIN=%ProgramFiles%\Android\Android Studio\jbr\bin\javac.exe"
    call :kiem_tra_java
    if not errorlevel 1 goto :da_co_java
)
set "JAVAC_BIN="
for /f "delims=" %%J in ('where javac 2^>nul') do if not defined JAVAC_BIN set "JAVAC_BIN=%%J"
if defined JAVAC_BIN (
    call :kiem_tra_java
    if not errorlevel 1 goto :da_co_java
)
echo [LOI] Khong tim thay JDK phu hop. Can JDK 17 den 22 (khuyen JDK 17).
goto :that_bai

:da_co_java
echo [OK] JAVA_HOME: %JAVA_HOME%

rem SDK mặc định của Android Studio trên Windows nằm trong LocalAppData.
if defined ANDROID_HOME if exist "%ANDROID_HOME%\platforms\android-35\android.jar" goto :da_co_sdk
if defined ANDROID_SDK_ROOT if exist "%ANDROID_SDK_ROOT%\platforms\android-35\android.jar" (
    set "ANDROID_HOME=%ANDROID_SDK_ROOT%"
    goto :da_co_sdk
)
if exist "%LOCALAPPDATA%\Android\Sdk\platforms\android-35\android.jar" (
    set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
    goto :da_co_sdk
)
echo [LOI] Chua co Android SDK Platform 35.
echo Mo Android Studio ^> Tools ^> SDK Manager, cai Android 15 API 35 va Build-Tools.
goto :that_bai

:da_co_sdk
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
echo [OK] Android SDK: %ANDROID_HOME%
set "HAS_BUILD_TOOLS="
for /d %%D in ("%ANDROID_HOME%\build-tools\*") do if exist "%%~fD\aapt2.exe" set "HAS_BUILD_TOOLS=1"
if not defined HAS_BUILD_TOOLS (
    echo [LOI] Chua co Android SDK Build-Tools.
    echo Mo Android Studio ^> Tools ^> SDK Manager ^> SDK Tools va cai Android SDK Build-Tools.
    goto :that_bai
)

rem Dùng Gradle wrapper nếu được thêm sau; còn lại cố định bản Gradle 8.9.
if exist "%~dp0gradlew.bat" (
    set "GRADLE_BIN=%~dp0gradlew.bat"
    goto :bat_dau_build
)

rem Máy mới chưa có Gradle: tải một lần bản 8.9 chính thức, kiểm SHA-256.
set "GRADLE_DIR=%LOCALAPPDATA%\GameTranslateVI\gradle"
set "GRADLE_BIN=%GRADLE_DIR%\gradle-8.9\bin\gradle.bat"
if exist "%GRADLE_BIN%" goto :bat_dau_build
if not exist "%GRADLE_DIR%" mkdir "%GRADLE_DIR%"
if errorlevel 1 goto :loi_gradle

echo [INFO] Chua co Gradle. Dang tai Gradle 8.9 tu services.gradle.org...
echo        Lan dau can Internet. Cac lan sau khong phai tai lai.
powershell -NoProfile -Command "$ErrorActionPreference='Stop'; $thuMuc=$env:GRADLE_DIR; $tepZip=Join-Path $thuMuc 'gradle-8.9-bin.zip'; $tepBam=Join-Path $thuMuc 'gradle-8.9-bin.zip.sha256'; if (!(Test-Path $tepZip)) { Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' -OutFile $tepZip }; Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-8.9-bin.zip.sha256' -OutFile $tepBam; $bamMongDoi=((Get-Content $tepBam -Raw).Trim() -split '\s+')[0].ToLower(); $bamThucTe=(Get-FileHash $tepZip -Algorithm SHA256).Hash.ToLower(); if ($bamMongDoi -ne $bamThucTe) { Remove-Item -LiteralPath $tepZip -Force; throw 'SHA256 Gradle khong khop, can tai lai.' }; Expand-Archive -Path $tepZip -DestinationPath $thuMuc -Force"
if errorlevel 1 goto :loi_gradle
if not exist "%GRADLE_BIN%" goto :loi_gradle

:bat_dau_build
echo.
echo [INFO] Dang build APK debug...
call "%GRADLE_BIN%" --no-daemon :app:assembleDebug
if errorlevel 1 goto :loi_build

set "APK_BUILD=%~dp0app\build\outputs\apk\debug\app-debug.apk"
if not exist "%APK_BUILD%" goto :loi_build
set "APK_OUTPUT_DIR=%~dp0dist"
if not exist "%APK_OUTPUT_DIR%" mkdir "%APK_OUTPUT_DIR%"
if errorlevel 1 goto :loi_build
copy /Y "%APK_BUILD%" "%APK_OUTPUT_DIR%\GameTranslateVI-debug.apk" >nul
if errorlevel 1 goto :loi_build
if not exist "%APK_OUTPUT_DIR%\GameTranslateVI-debug.apk" goto :loi_build

echo.
echo [THANH CONG] APK o:
echo   %APK_OUTPUT_DIR%\GameTranslateVI-debug.apk
echo.
echo Chep file .apk vao dien thoai de cai thu. Day la ban DEBUG chua thu nghiem thuc te.
start "" "%APK_OUTPUT_DIR%"
popd
pause
exit /b 0

:loi_gradle
echo [LOI] Tai hoac khoi tao Gradle that bai. Kiem tra ket noi mang va thu lai.
goto :that_bai

:loi_build
echo [LOI] Gradle build that bai. Xem thong bao LOI phia tren.
goto :that_bai

:loi_thu_muc
echo [LOI] Khong mo duoc thu muc du an.
pause
exit /b 1

:that_bai
echo.
echo Chua tao duoc APK. Chua co tep APK thanh cong nao duoc xac nhan.
popd
pause
exit /b 1

:kiem_tra_java
if not defined JAVAC_BIN exit /b 1
powershell -NoProfile -Command "$raw=(& $env:JAVAC_BIN -version 2>&1 | Out-String).Trim(); if ($raw -notmatch 'javac\s+(\d+)') { exit 1 }; $major=[int]$Matches[1]; Write-Host ('[INFO] Thu '+$raw); if ($major -lt 17 -or $major -gt 22) { exit 1 }"
if errorlevel 1 exit /b 1
for %%J in ("%JAVAC_BIN%") do for %%D in ("%%~dpJ..") do set "JAVA_HOME=%%~fD"
exit /b 0
