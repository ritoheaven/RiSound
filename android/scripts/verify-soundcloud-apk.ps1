# Verifies the SoundCloud APK the patches are built for before any patching starts.
#
# -MergedApk: checks package, version name and version code. The merged APK's signature is not checked: merging the
# splits invalidates it by design.
# -SplitDir: authenticates the base and arm64 split APKs with apksigner against the pinned signer, then checks their
# package, version name and version code.
#
# Fails when an APK, a tool (apksigner, aapt/aapt2) or a value is missing or does not match.
[CmdletBinding()]
param(
    [string]$MergedApk,
    [string]$SplitDir
)

function Fail([string]$Message) {
    Write-Host "[Error] $Message" -ForegroundColor Red
    exit 1
}

# Identity of the supported SoundCloud build: one source of truth, SoundCloudTarget.kt.
$targetSource = Join-Path $PSScriptRoot "..\patches\src\main\kotlin\app\risound\patches\soundcloud\misc\SoundCloudTarget.kt"
if (-not (Test-Path -LiteralPath $targetSource)) {
    Fail "SoundCloud target source not found: $targetSource"
}
$targetText = Get-Content -LiteralPath $targetSource -Raw

function Read-TargetConstant([string]$Name) {
    $pattern = '(?m)^\s*(?:internal\s+)?const\s+val\s+' + [regex]::Escape($Name) + '\s*=\s*(?:"([^"]*)"|(\d+))\s*$'
    $found = [regex]::Matches($targetText, $pattern)
    if ($found.Count -ne 1) {
        Fail "Expected exactly one $Name in $targetSource, found $($found.Count)."
    }
    $value = if ($found[0].Groups[1].Success) { $found[0].Groups[1].Value } else { $found[0].Groups[2].Value }
    if (-not $value) { Fail "$Name is empty in $targetSource." }
    return $value
}

$expectedPackage = Read-TargetConstant "SOUNDCLOUD_PACKAGE"
$expectedVersionName = Read-TargetConstant "SOUNDCLOUD_VERSION"
$expectedVersionCode = Read-TargetConstant "SOUNDCLOUD_VERSION_CODE"
$expectedSignerSha256 = ((Read-TargetConstant "SOUNDCLOUD_SIGNER_SHA256") -replace ":", "").ToLowerInvariant()
if ($expectedSignerSha256 -notmatch "^[0-9a-f]{64}$") {
    Fail "SOUNDCLOUD_SIGNER_SHA256 is not a SHA-256 in $targetSource."
}

$androidHome = $env:ANDROID_HOME
if (-not $androidHome) { $androidHome = Join-Path $env:LOCALAPPDATA "Android\Sdk" }
if (-not (Test-Path -LiteralPath $androidHome)) {
    Fail "Android SDK not found (ANDROID_HOME='$androidHome')."
}

$buildToolsRoot = Join-Path $androidHome "build-tools"
if (-not (Test-Path -LiteralPath $buildToolsRoot)) {
    Fail "Android build-tools not found under '$buildToolsRoot'."
}

# Use the newest build-tools that provide both apksigner and aapt/aapt2.
$apksigner = $null
$aapt = $null
$buildToolDirs = Get-ChildItem -LiteralPath $buildToolsRoot -Directory | Sort-Object {
    try { [version]$_.Name } catch { [version]"0.0.0" }
} -Descending
foreach ($dir in $buildToolDirs) {
    $signerCandidate = Join-Path $dir.FullName "apksigner.bat"
    $aaptCandidate = Join-Path $dir.FullName "aapt2.exe"
    if (-not (Test-Path -LiteralPath $aaptCandidate)) {
        $aaptCandidate = Join-Path $dir.FullName "aapt.exe"
    }
    if ((Test-Path -LiteralPath $signerCandidate) -and (Test-Path -LiteralPath $aaptCandidate)) {
        $apksigner = $signerCandidate
        $aapt = $aaptCandidate
        break
    }
}
if (-not $apksigner) { Fail "apksigner not found in '$buildToolsRoot'." }
if (-not $aapt) { Fail "aapt or aapt2 not found in '$buildToolsRoot'." }

function Assert-ApkIdentity([string]$Apk, [switch]$AllowEmptyVersionName) {
    if (-not (Test-Path -LiteralPath $Apk)) { Fail "APK not found: $Apk" }

    $output = & $aapt dump badging $Apk 2>&1
    if ($LASTEXITCODE -ne 0) { Fail "aapt could not read $Apk." }

    $packageLine = $output | Where-Object { [string]$_ -match "^package:" } | Select-Object -First 1
    if (-not $packageLine) { Fail "No package information in $Apk." }

    $name = [regex]::Match([string]$packageLine, "name='([^']*)'").Groups[1].Value
    $versionName = [regex]::Match([string]$packageLine, "versionName='([^']*)'").Groups[1].Value
    $versionCode = [regex]::Match([string]$packageLine, "versionCode='([^']*)'").Groups[1].Value

    if ($name -ne $expectedPackage) {
        Fail "$Apk is package '$name', expected '$expectedPackage'."
    }
    # Split APK manifests may omit versionName; the base APK owns it and every
    # split must still match package and versionCode. Reject any non-empty mismatch.
    if ($versionName -ne $expectedVersionName -and -not ($AllowEmptyVersionName -and -not $versionName)) {
        Fail "$Apk is version '$versionName', expected '$expectedVersionName'."
    }
    if ($versionCode -ne $expectedVersionCode) {
        Fail "$Apk is version code '$versionCode', expected '$expectedVersionCode'."
    }

    Write-Host "[OK] $Apk -> $name $versionName ($versionCode)" -ForegroundColor Green
}

function Assert-ApkSigner([string]$Apk) {
    if (-not (Test-Path -LiteralPath $Apk)) { Fail "APK not found: $Apk" }

    $output = & $apksigner verify --print-certs $Apk 2>&1
    if ($LASTEXITCODE -ne 0) { Fail "apksigner rejected $Apk (unsigned or invalid signature)." }

    $digests = @()
    foreach ($line in $output) {
        $match = [regex]::Match([string]$line, "SHA-256 digest:\s*([0-9a-fA-F:]+)")
        if ($match.Success) {
            $digests += ($match.Groups[1].Value -replace ":", "").ToLowerInvariant()
        }
    }
    if ($digests.Count -eq 0) { Fail "apksigner printed no SHA-256 certificate digest for $Apk." }

    foreach ($digest in $digests) {
        if ($digest -ne $expectedSignerSha256) {
            Fail "$Apk is signed by $digest, expected $expectedSignerSha256."
        }
    }

    Write-Host "[OK] $Apk signer $expectedSignerSha256" -ForegroundColor Green
}

if ($SplitDir) {
    if (-not (Test-Path -LiteralPath $SplitDir)) { Fail "Split directory not found: $SplitDir" }

    $baseApk = Get-ChildItem -LiteralPath $SplitDir -Filter "base*.apk" -File | Select-Object -First 1
    # The merged APK sits in the same folder and also has "arm64" in its name: only the split config is a split.
    $arm64Apk = Get-ChildItem -LiteralPath $SplitDir -Filter "split_config*arm64*.apk" -File | Select-Object -First 1
    if (-not $baseApk) { Fail "No base APK found in $SplitDir." }
    if (-not $arm64Apk) { Fail "No arm64 split APK found in $SplitDir." }

    Assert-ApkSigner $baseApk.FullName
    Assert-ApkIdentity $baseApk.FullName

    Assert-ApkSigner $arm64Apk.FullName
    Assert-ApkIdentity $arm64Apk.FullName -AllowEmptyVersionName
}

if ($MergedApk) {
    Assert-ApkIdentity $MergedApk
}

if (-not $SplitDir -and -not $MergedApk) {
    Fail "Nothing to verify: pass -MergedApk and/or -SplitDir."
}

Write-Host "[RiSound] SoundCloud APK preflight passed." -ForegroundColor Green
