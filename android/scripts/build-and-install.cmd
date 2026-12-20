@echo off
rem Builds the patches, patches the SoundCloud APK and installs it next to the original app.
rem Usage: build-and-install.cmd [phone or emu] [china] [arm64] [apiNN]. Without phone or emu the APK goes to every
rem connected device.
rem "china" builds Arsound for Chinese firmware: under the package of a Chinese music player, which the control centre
rem player of vivo (and other firmwares with such a list) shows without any setup. It installs next to the usual build.
rem "arm64" builds from the SoundCloud APK with phone libraries only: the smaller APK posted in the Telegram channel.
rem "apiNN" (for example api30) is an experiment: the APK installs on Android from API level NN, below SoundCloud's 12L.
rem Local files (APK, tools, signing key) live in the "local" folder, which is not committed.
setlocal enabledelayedexpansion
rem The patch names are in Russian.
chcp 65001 >nul
cd /d "%~dp0.."
set "TARGET="
set "VARIANT="
set "ABI="
set "MINSDK="
set "BUMP="
:arguments
if "%~1"=="" goto arguments_done
set "ARG=%~1"
if /i "%~1"=="phone" (
  set "TARGET=phone"
) else if /i "%~1"=="emu" (
  set "TARGET=emu"
) else if /i "%~1"=="china" (
  set "VARIANT=china"
) else if /i "%~1"=="arm64" (
  set "ABI=arm64"
) else if /i "%~1"=="bump" (
  set "BUMP=patch"
) else if /i "%~1"=="patch" (
  set "BUMP=patch"
) else if /i "%~1"=="minor" (
  set "BUMP=minor"
) else if /i "%~1"=="major" (
  set "BUMP=major"
) else if /i "%~1"=="nobump" (
  set "BUMP=none"
) else if /i "%ARG:~0,3%"=="api" (
  set "MINSDK=%ARG:~3%"
) else (
  echo Unknown argument "%~1". Use phone or emu, china, arm64, apiNN, or bump/patch/minor/major/nobump.
  exit /b 1
)
shift
goto arguments
:arguments_done

rem Auto-bump version if RISOUND_AUTO_BUMP is 1 and no explicit bump argument was given
if not defined BUMP if defined RISOUND_AUTO_BUMP if "%RISOUND_AUTO_BUMP%"=="1" set "BUMP=patch"

rem Execute version bump if requested
if defined BUMP if not "%BUMP%"=="none" (
  powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\bump-version.ps1" %BUMP% || exit /b 1
)

rem Read single source of truth for version
set "VERSION_NAME="
if exist "version.properties" (
  for /f "usebackq tokens=1,2 delims==" %%a in ("version.properties") do (
    if "%%a"=="VERSION_NAME" set "VERSION_NAME=%%b"
  )
)
if not defined VERSION_NAME (
  echo Missing VERSION_NAME in version.properties.
  exit /b 1
)
echo Building RiSound v%VERSION_NAME%...

rem Signing works only under this JDK: under others (Oracle 21.0.5, 18) revanced-cli fails with "Invalid password for keystore
rem entry Arsound" although the password is right. So it is used even when JAVA_HOME already points somewhere else.
set "SIGN_JDK=C:\Program Files\Eclipse Adoptium\jdk-21.0.6.7-hotspot"
if not exist "%SIGN_JDK%\bin\java.exe" set "SIGN_JDK=%USERPROFILE%\.gradle\jdks\jetbrains_s_r_o_-21-amd64-windows.2"
if exist "%SIGN_JDK%\bin\java.exe" set "JAVA_HOME=%SIGN_JDK%"
if not defined JAVA_HOME set "JAVA_HOME=%SIGN_JDK%"
if not defined ANDROID_HOME set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
set "APK_IN=local\apk\phone-12.04\sc-2026.12.04-arm64-merged.apk"
set "APK_OUT=local\out\RiSound-v%VERSION_NAME%"
if "%ABI%"=="arm64" (
  set "APK_IN=local\apk\phone-12.04\sc-2026.12.04-arm64-merged.apk"
  set "APK_OUT=%APK_OUT%-arm64"
)
set "PACKAGE_ARGS=-e "Change package name" -O "Package name=com.risound.app""
if "%VARIANT%"=="china" (
  set "APK_OUT=%APK_OUT%-china"
  set "PACKAGE_ARGS=-e "Change package name" -O "Package name=com.kugou.viper""
)
set "MINSDK_ARGS="
if defined MINSDK (
  set "APK_OUT=%APK_OUT%-api%MINSDK%"
  set "MINSDK_ARGS=-e "Lower minimum Android version" -O "Min SDK=%MINSDK%""
)
set "APK_OUT=%APK_OUT%.apk"
set "KEYSTORE=local\secrets\release.keystore"
set "KEYSTORE_ALIAS=risound"
set "KEYSTORE_PASSWORD=risoundrelease"
if not exist "%KEYSTORE%" (
  set "KEYSTORE=local\secrets\risound.keystore"
  set "KEYSTORE_ALIAS=RiSound"
  set "KEYSTORE_PASSWORD=risound"
  if exist "local\secrets\risound.keystore.password" set /p KEYSTORE_PASSWORD=<"local\secrets\risound.keystore.password"
)
if not exist "%KEYSTORE%" set "KEYSTORE=local\risound.keystore"
if not exist "%KEYSTORE%" set "KEYSTORE=local\arsound.keystore"
if not exist "%KEYSTORE%" (
  echo Missing %KEYSTORE%.
  exit /b 1
)

if not exist "%APK_IN%" (
  echo Missing %APK_IN%.
  exit /b 1
)

rem Fail closed: the merged APK must be the supported build, and the source splits must carry the pinned SoundCloud signer.
powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\verify-soundcloud-apk.ps1" -MergedApk "%APK_IN%" -SplitDir "local\apk\phone-12.04" || exit /b 1

call gradlew.bat :patches:buildAndroid --console=plain || exit /b 1

set "RVP=patches\build\libs\patches-%VERSION_NAME%.rvp"
if not exist "%RVP%" (
  echo Missing %RVP%. Run :patches:buildAndroid first.
  exit /b 1
)

"%JAVA_HOME%\bin\java.exe" -Xmx2048m -jar local\tools\revanced-cli-6.0.0-all.jar patch ^
  -p "%RVP%" -b --exclusive ^
  -e "RiSound: основа" ^
  -e "RiSound: без лишнего" ^
  -e "RiSound: скачивание" ^
  -e "RiSound: своя музыка" ^
  -e "RiSound: мгновенные плейлисты" ^
  -e "RiSound: сеть и батарея" ^
  -e "RiSound: без дубликатов" ^
  -e "RiSound: плеер" ^
  %PACKAGE_ARGS% %MINSDK_ARGS% ^
  -t local\out\tmp ^
  -o "%APK_OUT%" "%APK_IN%" > local\out\patch.log 2>&1
set "PATCH_EXIT=%errorlevel%"
type local\out\patch.log
if not "%PATCH_EXIT%"=="0" exit /b 1
rem revanced-cli still saves the APK when some patches fail; such an APK must not be installed.
findstr /c:"SEVERE:" local\out\patch.log >nul && (
  echo Some patches failed, nothing is installed. See local\out\patch.log.
  exit /b 1
)

rem Zipalign and re-sign with apksigner if release.keystore exists (required for updating pre-installed releases)
set "ZIPALIGN="
set "APKSIGNER="
for /d %%b in ("%ANDROID_HOME%\build-tools\*") do (
  if exist "%%b\zipalign.exe" set "ZIPALIGN=%%b\zipalign.exe"
  if exist "%%b\apksigner.bat" set "APKSIGNER=%%b\apksigner.bat"
)
if defined ZIPALIGN (
  echo Running zipalign 4-byte page alignment...
  "%ZIPALIGN%" -p -f 4 "%APK_OUT%" "%APK_OUT%.aligned" && move /y "%APK_OUT%.aligned" "%APK_OUT%" >nul
)
if defined APKSIGNER if exist "local\secrets\release.keystore" (
  echo Re-signing APK with release.keystore via apksigner...
  call "%APKSIGNER%" sign --ks "local\secrets\release.keystore" --ks-pass pass:risoundrelease --ks-key-alias risound --key-pass pass:risoundrelease --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true "%APK_OUT%"
)

set "ADB=adb"
if exist "%ANDROID_HOME%\platform-tools\adb.exe" set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"

rem ---------------------------------------------------------------------------
rem Wi-Fi ADB auto-connect.
rem
rem Set RISOUND_WIFI_DEVICE to skip mDNS discovery and connect directly:
rem   set RISOUND_WIFI_DEVICE=192.168.0.110:5555
rem   set RISOUND_WIFI_DEVICE=adb-RZCY90T1GZN-NuCCPy._adb-tls-connect._tcp
rem
rem Without the variable the script tries mDNS (adb mdns services) first, then
rem falls back to the IP stored in RISOUND_WIFI_IP (default 192.168.0.110).
rem ---------------------------------------------------------------------------

rem 1. Disconnect stale offline sessions so they don't block the device loop.
for /f "skip=1 tokens=1,2" %%a in ('"%ADB%" devices') do (
    if "%%b"=="offline" (
        echo Disconnecting stale offline device: %%a
        "%ADB%" disconnect %%a >nul 2>&1
    )
)

rem 2. Connect by Wi-Fi ADB if no device is attached yet.
"%ADB%" devices | findstr "device$" >nul 2>&1
if errorlevel 1 (
  if not defined RISOUND_WIFI_DEVICE (
    set "MDNS_ENDPOINT="
    for /f "skip=1 tokens=1,2,3" %%i in ('"%ADB%" mdns services 2^>nul') do (
      if "%%j"=="_adb-tls-connect._tcp" (
        if not defined MDNS_ENDPOINT set "MDNS_ENDPOINT=%%k"
      )
    )
    if defined MDNS_ENDPOINT (
      echo Connecting via mDNS: !MDNS_ENDPOINT!
      "%ADB%" connect !MDNS_ENDPOINT! >nul 2>&1
    ) else (
      if not defined RISOUND_WIFI_IP set "RISOUND_WIFI_IP=192.168.0.110"
      if not defined RISOUND_WIFI_PORT set "RISOUND_WIFI_PORT=5555"
      echo Connecting via IP: %RISOUND_WIFI_IP%:%RISOUND_WIFI_PORT%
      "%ADB%" connect %RISOUND_WIFI_IP%:%RISOUND_WIFI_PORT% >nul 2>&1
    )
  ) else (
    echo Connecting to %RISOUND_WIFI_DEVICE%
    "%ADB%" connect "%RISOUND_WIFI_DEVICE%" >nul 2>&1
  )
  ping -n 2 127.0.0.1 >nul 2>&1
)

set "INSTALLED="
set "FAILED="
for /f "skip=1 tokens=1,2" %%a in ('"%ADB%" devices') do if "%%b"=="device" call :install %%a
if defined FAILED exit /b 1
if not defined INSTALLED (
  echo No connected device for this target. The APK is in %APK_OUT%.
  exit /b 1
)
exit /b 0

rem Installs the APK on one device, if it matches the target: "emu" is any emulator, "phone" is anything else.
:install
set "SERIAL=%~1"
if /i "%TARGET%"=="emu" if /i not "%SERIAL:~0,9%"=="emulator-" exit /b 0
if /i "%TARGET%"=="phone" if /i "%SERIAL:~0,9%"=="emulator-" exit /b 0
echo Installing on %SERIAL%
rem Install for the main user only, otherwise some firmwares also install a copy into a second profile.
"%ADB%" -s %SERIAL% install -r --user 0 "%APK_OUT%" || set "FAILED=1"
set "INSTALLED=1"
exit /b 0
