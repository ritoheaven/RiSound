[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [ValidateSet("major", "minor", "patch", "none")]
    [string]$Bump = "none",

    [Parameter()]
    [switch]$Publish
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location -Path $projectRoot

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "     RiSound Release & Update Pipeline    " -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan

# 1. Environment & Paths
$javaHome = "C:\Users\heavenrito\.gradle\jdks\jetbrains_s_r_o_-21-amd64-windows.2"
$androidHome = "$env:LOCALAPPDATA\Android\Sdk"
$buildToolsDir = "$androidHome\build-tools\36.0.0"
$zipalignBin = Join-Path $buildToolsDir "zipalign.exe"
$apksignerBin = Join-Path $buildToolsDir "apksigner.bat"
$ghBin = "C:\Program Files\GitHub CLI\gh.exe"

$env:JAVA_HOME = $javaHome
$env:ANDROID_HOME = $androidHome
$env:PATH = "$javaHome\bin;$androidHome\platform-tools;$buildToolsDir;$env:PATH"

$versionFile = "version.properties"
$gradlePropsFile = "gradle.properties"
$keystorePropsFile = "local\secrets\keystore.properties"
$outDir = "local\out"

if (-not (Test-Path $outDir)) { New-Item -ItemType Directory -Path $outDir -Force | Out-Null }

# 2. Read Secrets
if (-not (Test-Path $keystorePropsFile)) {
    Write-Error "[Error] Keystore configuration not found at $keystorePropsFile"
}

$secrets = @{}
Get-Content $keystorePropsFile | Where-Object { $_ -match '=' -and -not $_.StartsWith('#') } | ForEach-Object {
    $parts = $_.Split('=', 2)
    $secrets[$parts[0].Trim()] = $parts[1].Trim()
}

$storeFile = $secrets["STORE_FILE"]
$storePass = $secrets["STORE_PASSWORD"]
$keyAlias = $secrets["KEY_ALIAS"]
$keyPass = $secrets["KEY_PASSWORD"]

$keystorePath = Join-Path "local\secrets" $storeFile
if (-not (Test-Path $keystorePath)) { $keystorePath = $storeFile }
if (-not (Test-Path $keystorePath)) {
    Write-Error "[Error] Keystore binary not found at $keystorePath"
}

# 3. Read and Update SemVer
if (-not (Test-Path $versionFile)) {
    Write-Error "[Error] $versionFile not found."
}

$verData = @{}
Get-Content $versionFile | Where-Object { $_ -match '=' -and -not $_.StartsWith('#') } | ForEach-Object {
    $parts = $_.Split('=', 2)
    $verData[$parts[0].Trim()] = $parts[1].Trim()
}

$major = [int]$verData["MAJOR"]
$minor = [int]$verData["MINOR"]
$patch = [int]$verData["PATCH"]

switch ($Bump.ToLower()) {
    "major" {
        $major += 1
        $minor = 0
        $patch = 0
    }
    "minor" {
        $minor += 1
        $patch = 0
    }
    "patch" {
        $patch += 1
    }
    "none" {
        # Keep current
    }
}

$versionName = "$major.$minor.$patch"
$versionCode = ($major * 10000) + ($minor * 100) + $patch
$utf8NoBom = [System.Text.UTF8Encoding]::new($false)

# Synchronize android/patches.json release metadata through a JSON parse/stringify round trip (created_at preserved).
$patchesFile = Join-Path $projectRoot "patches.json"
if (Test-Path $patchesFile) {
    $patchData = (Get-Content $patchesFile -Raw) | ConvertFrom-Json
    $patchData.version = $versionName
    $patchData.description = "RiSound $versionName — мод SoundCloud 2026.12.04-release"
    [System.IO.File]::WriteAllText($patchesFile, ($patchData | ConvertTo-Json -Compress) + "`n", $utf8NoBom)
}

Write-Host "`n[SemVer] Target Version: v$versionName (Code: $versionCode, Action: $Bump)" -ForegroundColor Green

# Save updated version.properties (UTF-8 without BOM so java.util.Properties reads MAJOR cleanly)
$utf8NoBom = [System.Text.UTF8Encoding]::new($false)
$newVerContent = @"
MAJOR=$major
MINOR=$minor
PATCH=$patch
VERSION_NAME=$versionName
VERSION_CODE=$versionCode
"@
[System.IO.File]::WriteAllText((Resolve-Path $versionFile).Path, $newVerContent + "`n", $utf8NoBom)

# Update version in gradle.properties
if (Test-Path $gradlePropsFile) {
    $lines = Get-Content $gradlePropsFile
    $newLines = $lines | ForEach-Object {
        if ($_ -match '^\s*version\s*=') {
            "version = $versionName"
        } else {
            $_
        }
    }
    [System.IO.File]::WriteAllText((Resolve-Path $gradlePropsFile).Path, ($newLines -join "`n") + "`n", $utf8NoBom)
}

# 4. Check & Prepare SoundCloud Base APK
$targetApk = "local\apk\phone-12.04\sc-2026.12.04-arm64-merged.apk"
$splitDir = "local\apk\phone-12.04"
$apkEditorJar = "local\tools\APKEditor-1.4.9.jar"
$verifyApkScript = Join-Path $PSScriptRoot "verify-soundcloud-apk.ps1"

# Authenticate the source splits (pinned SoundCloud signer) before using them.
& powershell.exe -NoProfile -ExecutionPolicy Bypass -File $verifyApkScript -SplitDir $splitDir
if ($LASTEXITCODE -ne 0) { Write-Error "[Error] SoundCloud split APKs failed verification." }

if (-not (Test-Path $targetApk)) {
    if ((Test-Path $splitDir) -and (Test-Path $apkEditorJar)) {
        Write-Host "[RiSound] Merging split APKs from $splitDir..." -ForegroundColor Yellow
        & "$javaHome\bin\java.exe" -jar $apkEditorJar m -i $splitDir -o $targetApk
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path $targetApk)) {
            Write-Error "[Error] Failed to merge split APKs using APKEditor."
        }
    } else {
        Write-Error "[Error] Target base SoundCloud APK not found: $targetApk"
    }
}

# Merged APK: check package/version identity only; its signature is invalidated by the merge.
& powershell.exe -NoProfile -ExecutionPolicy Bypass -File $verifyApkScript -MergedApk $targetApk
if ($LASTEXITCODE -ne 0) { Write-Error "[Error] SoundCloud APK failed verification: $targetApk" }

# 5. Compile Patches & Extensions
Write-Host "`n[RiSound] 1/4 Compiling Patches and Extensions..." -ForegroundColor Cyan
& ".\gradlew.bat" :patches:buildAndroid --console=plain
if ($LASTEXITCODE -ne 0) {
    Write-Error "[Error] Gradle compilation failed."
}

$rvpFile = "patches\build\libs\patches-$versionName.rvp"
if (-not (Test-Path $rvpFile)) {
    Write-Error "[Error] Compiled .rvp patches bundle not found: $rvpFile"
}

Write-Host "[RiSound] Using patches: $rvpFile" -ForegroundColor Green

# 6. Patching via ReVanced CLI
Write-Host "`n[RiSound] 2/4 Patching base APK with ReVanced CLI..." -ForegroundColor Cyan
$unalignedApk = Join-Path $outDir "risound-unaligned.apk"
$cacheDir = "local\tmp_cache"
if (-not (Test-Path $cacheDir)) { New-Item -ItemType Directory -Path $cacheDir -Force | Out-Null }
if (Test-Path $unalignedApk) { Remove-Item $unalignedApk -Force }

$patchLog = Join-Path $outDir "patch-release.log"

& "$javaHome\bin\java.exe" -Xmx2048m -jar local\tools\revanced-cli-6.0.0-all.jar patch `
  -p $rvpFile -b --exclusive `
  -e "RiSound: основа" `
  -e "RiSound: без лишнего" `
  -e "RiSound: скачивание" `
  -e "RiSound: своя музыка" `
  -e "RiSound: мгновенные плейлисты" `
  -e "RiSound: сеть и батарея" `
  -e "RiSound: без дубликатов" `
  -e "RiSound: плеер" `
  -e "Change package name" -O "Package name=com.risound.app" `
  -e "Lower minimum Android version" -O "Min SDK=30" `
  -t $cacheDir `
  -o $unalignedApk $targetApk *>&1 | Tee-Object -FilePath $patchLog

if ($LASTEXITCODE -ne 0 -or -not (Test-Path $unalignedApk)) {
    Write-Error "[Error] Patching failed. Check $patchLog for details."
}

# 7. Zipalign and apksigner
Write-Host "`n[RiSound] 3/4 Aligning and signing Release APK..." -ForegroundColor Cyan
$releaseApk = Join-Path $outDir "RiSound-v$versionName-release.apk"
if (Test-Path $releaseApk) { Remove-Item $releaseApk -Force }

if (Test-Path $zipalignBin) {
    Write-Host "[RiSound] Running zipalign 4-byte page alignment..." -ForegroundColor Gray
    & $zipalignBin -p -f 4 $unalignedApk $releaseApk
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $releaseApk)) {
        Write-Error "[Error] zipalign failed."
    }
} else {
    Copy-Item $unalignedApk $releaseApk -Force
}

if (Test-Path $apksignerBin) {
    Write-Host "[RiSound] Signing with apksigner (v1, v2, v3 schemes)..." -ForegroundColor Gray
    & cmd.exe /c "$apksignerBin sign --ks `"$keystorePath`" --ks-pass pass:$storePass --ks-key-alias $keyAlias --key-pass pass:$keyPass --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true `"$releaseApk`""
    if ($LASTEXITCODE -ne 0) {
        Write-Error "[Error] apksigner failed to sign APK."
    }

    Write-Host "[RiSound] Verifying APK signature..." -ForegroundColor Gray
    & cmd.exe /c "$apksignerBin verify --verbose `"$releaseApk`""
} else {
    Write-Warning "[Warning] apksigner not found. APK was signed by ReVanced CLI."
}

$apkSizeMB = [math]::Round((Get-Item $releaseApk).Length / 1MB, 2)
Write-Host "`n[Success] Release APK built: $releaseApk ($apkSizeMB MB)" -ForegroundColor Green

# 8. GitHub Publication (if requested)
if ($Publish) {
    Write-Host "`n[RiSound] 4/4 Publishing Release to GitHub..." -ForegroundColor Cyan

    # Stage synchronized release metadata including the patches.json version
    git add $versionFile $gradlePropsFile $patchesFile
    $status = git status --porcelain
    if ($status) {
        git commit -m "chore(release): bump version to v$versionName"
    }

    # Tag
    $tag = "v$versionName"
    git tag -a $tag -m "RiSound $tag - Expressive Edition" -f

    # Push to origin
    Write-Host "[RiSound] Pushing commit and tags to origin..." -ForegroundColor Gray
    git push origin main --tags
    if ($LASTEXITCODE -ne 0) {
        Write-Warning "[Warning] Failed to push to origin. Ensure GitHub remote is properly set."
    }

    # Check GitHub CLI
    if (Test-Path $ghBin) {
        Write-Host "[RiSound] Creating GitHub Release $tag..." -ForegroundColor Gray
        $notes = @"
## RiSound $tag - Material 3 Expressive Edition

### What's New:
- **Material 3 Expressive UI**: Complete redesign with Monet dynamic colors, fluid animations, expressive corner radii (24-28dp), tonal containers, and tactile haptic feedback.
- **Built-in OTA Updater**: Direct in-app background update check and one-tap installation from GitHub Releases.
- **20 Custom Adaptive App Icons**: Full vector adaptive icon suite including classic, neon waves, vinyl, monochrome, and gradient themes.
- **HQ Streaming & Lossless Downloader**: Direct audio stream unlocking, ad blocking, and playlist offline sync.
- **Support & Feedback Hub**: In-app developer communication and FAQ center.

### Author & Attribution:
- **Developer / Artist**: Heaven Rito (@ritoheaven, https://t.me/ritoheaven)
- **Original Mod Architecture**: Allvoid (Arsound)
"@
        $notesFile = Join-Path $outDir "release-notes-$versionName.md"
        Set-Content -Path $notesFile -Value $notes -Encoding utf8

        & $ghBin release create $tag $releaseApk --title "RiSound $tag" --notes-file $notesFile
        if ($LASTEXITCODE -eq 0) {
            Write-Host "[Success] GitHub Release $tag published successfully!" -ForegroundColor Green
        } else {
            Write-Warning "[Warning] GitHub Release creation failed. Check gh auth status."
        }
    } else {
        Write-Warning "[Warning] GitHub CLI (gh) not found at $ghBin. Skipping release publish."
    }
}

Write-Host "`n==========================================" -ForegroundColor Cyan
Write-Host " Pipeline Finished for RiSound v$versionName" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
