@echo off
rem Fast debug build and install of RiSound for Samsung Galaxy S25 / arm64-v8a.
rem Bypasses tests, uses persistent ReVanced CLI temp cache, reads signing keys from local/secrets.
setlocal enabledelayedexpansion
chcp 65001 >nul
cd /d "%~dp0.."

echo [RiSound] Fast Build starting...

rem Environment setup
set "JAVA_HOME=C:\Users\heavenrito\.gradle\jdks\jetbrains_s_r_o_-21-amd64-windows.2"
set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
set "PATH=%JAVA_HOME%\bin;%ANDROID_HOME%\platform-tools;%PATH%"

set "APK_IN=local\apk\phone-12.04\sc-2026.12.04-arm64-merged.apk"
set "APK_OUT=local\out\risound-debug.apk"
set "CACHE_DIR=local\tmp_cache"
set "KEYSTORE_PROPS=local\secrets\keystore.properties"

rem Patch bundle is named from the single version source; fail closed when it cannot be read.
set "VERSION_NAME="
if exist "version.properties" (
    for /f "usebackq tokens=1,2 delims==" %%A in ("version.properties") do (
        if "%%A"=="VERSION_NAME" set "VERSION_NAME=%%B"
    )
)
if not defined VERSION_NAME (
    echo [Error] VERSION_NAME missing in version.properties
    exit /b 1
)

if not exist "%APK_IN%" (
    echo [Error] Target SoundCloud APK not found: %APK_IN%
    exit /b 1
)

rem Fail closed: the merged APK must be the supported build, and the source splits must carry the pinned SoundCloud signer.
powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\verify-soundcloud-apk.ps1" -MergedApk "%APK_IN%" -SplitDir "local\apk\phone-12.04" || exit /b 1

if not exist "%KEYSTORE_PROPS%" (
    echo [Error] Keystore configuration not found: %KEYSTORE_PROPS%
    exit /b 1
)

for /f "usebackq tokens=1,2 delims==" %%A in ("%KEYSTORE_PROPS%") do (
    if "%%A"=="STORE_FILE" set "STORE_FILE=%%B"
    if "%%A"=="STORE_PASSWORD" set "STORE_PASSWORD=%%B"
    if "%%A"=="KEY_ALIAS" set "KEY_ALIAS=%%B"
    if "%%A"=="KEY_PASSWORD" set "KEY_PASSWORD=%%B"
)

set "KEYSTORE_PATH=local\secrets\%STORE_FILE%"
if not exist "%KEYSTORE_PATH%" set "KEYSTORE_PATH=%STORE_FILE%"

if not exist "%KEYSTORE_PATH%" (
    echo [Error] Keystore file not found: %KEYSTORE_PATH%
    exit /b 1
)

if not exist "local\out" mkdir "local\out"
if not exist "%CACHE_DIR%" mkdir "%CACHE_DIR%"

echo [RiSound] 1/3 Compiling patches (tests skipped for fast build)...
call "%~dp0..\gradlew.bat" :patches:buildAndroid -x test --console=plain || (
    echo [Error] Gradle build failed.
    exit /b 1
)

set "RVP=patches\build\libs\patches-%VERSION_NAME%.rvp"
if not exist "%RVP%" (
    echo [Error] Patches bundle not found: %RVP%
    exit /b 1
)

echo [RiSound] Using patches bundle: %RVP%
echo [RiSound] 2/3 Patching APK with persistent cache...

java -jar local\tools\revanced-cli-6.0.0-all.jar patch ^
  -p "%RVP%" -b --exclusive ^
  -e "RiSound: основа" ^
  -e "RiSound: без лишнего" ^
  -e "RiSound: скачивание" ^
  -e "RiSound: своя музыка" ^
  -e "RiSound: мгновенные плейлисты" ^
  -e "RiSound: сеть и батарея" ^
  -e "RiSound: без дубликатов" ^
  -e "RiSound: плеер" ^
  -e "Change package name" -O "Package name=com.risound.app" ^
  --keystore "%KEYSTORE_PATH%" --keystore-password=%STORE_PASSWORD% ^
  --keystore-entry-alias=%KEY_ALIAS% --keystore-entry-password=%KEY_PASSWORD% --signer RiSound ^
  -t "%CACHE_DIR%" ^
  -o "%APK_OUT%" "%APK_IN%" > local\out\patch-fast.log 2>&1

set "PATCH_EXIT=%errorlevel%"
type local\out\patch-fast.log

if not "%PATCH_EXIT%"=="0" (
    echo [Error] ReVanced CLI patching failed with exit code %PATCH_EXIT%.
    exit /b 1
)

findstr /c:"SEVERE:" local\out\patch-fast.log >nul && (
    echo [Error] Severe errors occurred during patching. See local\out\patch-fast.log.
    exit /b 1
)

echo [RiSound] Fast build succeeded: %APK_OUT%
echo [RiSound] 3/3 Checking for connected ADB devices...

set "ADB_BIN=adb"
if exist "%ANDROID_HOME%\platform-tools\adb.exe" set "ADB_BIN=%ANDROID_HOME%\platform-tools\adb.exe"

set "FOUND_DEVICE=0"
set "INSTALL_FAILED=0"
for /f "skip=1 tokens=1,2" %%A in ('"%ADB_BIN%" devices') do (
    if "%%B"=="device" (
        set "FOUND_DEVICE=1"
        echo [RiSound] Installing onto device: %%A
        "%ADB_BIN%" -s %%A install -r --user 0 "%APK_OUT%"
        if "!errorlevel!"=="0" (
            echo [RiSound] Successfully installed on %%A.
        ) else (
            echo [Warning] Installation failed on %%A.
            set "INSTALL_FAILED=1"
        )
    )
)

if "%FOUND_DEVICE%"=="0" (
    echo [Info] No connected devices found. APK is ready at: %APK_OUT%
)

if "%INSTALL_FAILED%"=="1" (
    echo [Error] Installation failed on one or more connected devices.
    exit /b 1
)

echo [RiSound] Fast build workflow complete.
exit /b 0
