[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [ValidateSet("major", "minor", "patch", "none")]
    [string]$Bump = "none",

    [Parameter()]
    [switch]$Publish
)

$script = Join-Path $PSScriptRoot "scripts\update-and-release.ps1"
if ($Publish) {
    & $script $Bump -Publish
} else {
    & $script $Bump
}
