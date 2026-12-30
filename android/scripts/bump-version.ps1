[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [ValidateSet("major", "minor", "patch", "none")]
    [string]$Bump = "patch"
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location -Path $projectRoot

$versionFile = "version.properties"
$gradlePropsFile = "gradle.properties"

if (-not (Test-Path $versionFile)) {
    Write-Error "File $versionFile not found."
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
    }
}

$versionName = "$major.$minor.$patch"
$versionCode = ($major * 10000) + ($minor * 100) + $patch
$utf8NoBom = [System.Text.UTF8Encoding]::new($false)

# Release synchronization: rewrite android/patches.json release metadata through a
# JSON parse/stringify round trip so the original created_at and other fields survive.
$patchesFile = Join-Path $projectRoot "patches.json"
if (Test-Path $patchesFile) {
    $patchData = (Get-Content $patchesFile -Raw) | ConvertFrom-Json
    $patchData.version = $versionName
    $patchData.description = "RiSound $versionName — мод SoundCloud 2026.12.04-release"
    [System.IO.File]::WriteAllText((Resolve-Path $patchesFile).Path, ($patchData | ConvertTo-Json -Compress) + "`n", $utf8NoBom)
}

$newVerContent = @"
MAJOR=$major
MINOR=$minor
PATCH=$patch
VERSION_NAME=$versionName
VERSION_CODE=$versionCode
"@

[System.IO.File]::WriteAllText((Resolve-Path $versionFile).Path, $newVerContent + "`n", $utf8NoBom)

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

Write-Host "Updated version to v$versionName (code $versionCode, bump: $Bump)"
