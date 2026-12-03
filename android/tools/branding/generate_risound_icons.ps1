# RiSound Official Full Icon & Badge Generator
# Updates all assets from local/assets/custom_icon.png
Add-Type -AssemblyName System.Drawing

$root = "e:\StudioProjects\RiSound"
$srcPath = "$root\local\assets\custom_icon.png"
if (-not (Test-Path $srcPath)) {
    Write-Error "Source icon $srcPath not found!"
    exit 1
}

$branding = "$root\patches\src\main\resources\soundcloud\branding"
$drawable = "$branding\drawable"
$nodpi = "$branding\drawable-nodpi"
$anydpi = "$branding\mipmap-anydpi"

[System.IO.Directory]::CreateDirectory($drawable) | Out-Null
[System.IO.Directory]::CreateDirectory($nodpi) | Out-Null
[System.IO.Directory]::CreateDirectory($anydpi) | Out-Null

$src = [System.Drawing.Bitmap]::FromFile($srcPath)
Write-Host "Source image: $($src.Width)x$($src.Height), format: $($src.PixelFormat)"

# 1. Detect bounding box of glyph
$minX = $src.Width; $maxX = 0; $minY = $src.Height; $maxY = 0
for ($y = 0; $y -lt $src.Height; $y++) {
    for ($x = 0; $x -lt $src.Width; $x++) {
        $p = $src.GetPixel($x, $y)
        if ($p.A -gt 15) {
            if ($x -lt $minX) { $minX = $x }
            if ($x -gt $maxX) { $maxX = $x }
            if ($y -lt $minY) { $minY = $y }
            if ($y -gt $maxY) { $maxY = $y }
        }
    }
}

$glyphW = $maxX - $minX + 1
$glyphH = $maxY - $minY + 1
Write-Host "Detected glyph bbox: X=$minX..$maxX ($glyphW px), Y=$minY..$maxY ($glyphH px)"

$cropped = New-Object System.Drawing.Bitmap($glyphW, $glyphH, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$gCrop = [System.Drawing.Graphics]::FromImage($cropped)
$gCrop.DrawImage($src, 
    [System.Drawing.Rectangle]::new(0, 0, $glyphW, $glyphH), 
    [System.Drawing.Rectangle]::new($minX, $minY, $glyphW, $glyphH), 
    [System.Drawing.GraphicsUnit]::Pixel)
$gCrop.Dispose()
$src.Dispose()

# 2. Scale into 512x512 safe-zone (target ~240px max)
$targetMax = 240
$scale = [Math]::Min($targetMax / $glyphW, $targetMax / $glyphH)
$scaledW = [int][Math]::Round($glyphW * $scale)
$scaledH = [int][Math]::Round($glyphH * $scale)
$destX = [int][Math]::Round((512 - $scaledW) / 2)
$destY = [int][Math]::Round((512 - $scaledH) / 2)

Write-Host "Scaled glyph: ${scaledW}x${scaledH} at ($destX, $destY) on 512x512 canvas"

# Create white template (512x512)
$whiteTemplate = New-Object System.Drawing.Bitmap(512, 512, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$gWhite = [System.Drawing.Graphics]::FromImage($whiteTemplate)
$gWhite.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
$gWhite.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
$gWhite.DrawImage($cropped, [System.Drawing.Rectangle]::new($destX, $destY, $scaledW, $scaledH))
$gWhite.Dispose()

# Recolor white template: pure white with original alpha
for ($y = $destY - 2; $y -lt $destY + $scaledH + 4; $y++) {
    for ($x = $destX - 2; $x -lt $destX + $scaledW + 4; $x++) {
        if ($x -ge 0 -and $x -lt 512 -and $y -ge 0 -and $y -lt 512) {
            $p = $whiteTemplate.GetPixel($x, $y)
            if ($p.A -gt 0) {
                $whiteTemplate.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($p.A, 255, 255, 255))
            }
        }
    }
}

# Save white templates for splash and foreground
$whiteTemplate.Save("$nodpi\ic_launcher_foreground_white.png", [System.Drawing.Imaging.ImageFormat]::Png)
$whiteTemplate.Save("$nodpi\risound_splash_logo.png", [System.Drawing.Imaging.ImageFormat]::Png)

# Create black template (512x512)
$blackTemplate = New-Object System.Drawing.Bitmap(512, 512, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = $destY - 2; $y -lt $destY + $scaledH + 4; $y++) {
    for ($x = $destX - 2; $x -lt $destX + $scaledW + 4; $x++) {
        if ($x -ge 0 -and $x -lt 512 -and $y -ge 0 -and $y -lt 512) {
            $p = $whiteTemplate.GetPixel($x, $y)
            if ($p.A -gt 0) {
                $blackTemplate.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($p.A, 0, 0, 0))
            }
        }
    }
}
$blackTemplate.Save("$nodpi\ic_launcher_foreground.png", [System.Drawing.Imaging.ImageFormat]::Png)
$blackTemplate.Save("$nodpi\ic_launcher_foreground_black.png", [System.Drawing.Imaging.ImageFormat]::Png)

# 3. Palette variants for all 20 RiSound icons
function Build-AdaptiveIcon($bgName, $fgName, $monoName) {
    return @"
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/$bgName" />
    <foreground android:drawable="@drawable/$fgName" />
    <monochrome android:drawable="@drawable/$monoName" />
</adaptive-icon>
"@
}

function Build-Background($c1, $c2) {
    if ($c1.StartsWith("@")) {
        return @"
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="$c1"
        android:pathData="M0,0 h108 v108 h-108 Z" />
</vector>
"@
    }
    return @"
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0 h108 v108 h-108 Z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:startX="0"
                android:startY="0"
                android:endX="108"
                android:endY="108"
                android:type="linear">
                <item android:offset="0.0" android:color="$c1" />
                <item android:offset="1.0" android:color="$c2" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
"@
}

$variants = @(
    @("classic", "#FF5500", "#F24E00", "#000000"),
    @("monogram_rs", "#0B0F19", "#111827", "#00E5FF"),
    @("monogram_ri", "#09090B", "#18181B", "#A855F7"),
    @("waves_neon", "#0F051D", "#1C0A38", "#EC4899"),
    @("equalizer", "#111827", "#1F2937", "#84CC16"),
    @("vinyl", "#121214", "#1E1E24", "#E2E8F0"),
    @("resonance", "#030712", "#0F172A", "#38BDF8"),
    @("aurora_emerald", "#022C22", "#064E3B", "#34D399"),
    @("amber_fire", "#18181B", "#27272A", "#F59E0B"),
    @("cobalt_matrix", "#0A1128", "#1E293B", "#3B82F6"),
    @("crimson_bass", "#18080A", "#2E0D12", "#EF4444"),
    @("violet_pulse", "#1E1035", "#2E1065", "#8B5CF6"),
    @("monochrome_dark", "#18181B", "#27272A", "#F4F4F5"),
    @("monochrome_light", "#FFFFFF", "#F4F4F5", "#000000"),
    @("vaporwave", "#4A0E4E", "#831843", "#05DFD7"),
    @("gold_lux", "#141414", "#262626", "#EAB308"),
    @("glass_frost", "#0C2233", "#164E63", "#67E8F9"),
    @("underground", "#000000", "#121212", "#E2FF00"),
    @("monet_dynamic", "@android:color/system_neutral1_900", "@android:color/system_neutral1_800", "@android:color/system_accent1_200"),
    @("cyber_glitch", "#0A0A0C", "#18181B", "#00F0FF")
)

foreach ($v in $variants) {
    $id = $v[0]
    $bg1 = $v[1]
    $bg2 = $v[2]
    $fg = $v[3]

    $glyphColor = [System.Drawing.Color]::White
    if ($id -eq "classic" -or $id -eq "monochrome_light") {
        $glyphColor = [System.Drawing.Color]::FromArgb(0, 0, 0)
    } elseif ($fg.StartsWith("#")) {
        $fr = [Convert]::ToInt32($fg.Substring(1, 2), 16)
        $fg_ = [Convert]::ToInt32($fg.Substring(3, 2), 16)
        $fb = [Convert]::ToInt32($fg.Substring(5, 2), 16)
        $glyphColor = [System.Drawing.Color]::FromArgb($fr, $fg_, $fb)
    }

    $outBmp = New-Object System.Drawing.Bitmap(512, 512, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    for ($y = $destY - 2; $y -lt $destY + $scaledH + 4; $y++) {
        for ($x = $destX - 2; $x -lt $destX + $scaledW + 4; $x++) {
            if ($x -ge 0 -and $x -lt 512 -and $y -ge 0 -and $y -lt 512) {
                $p = $whiteTemplate.GetPixel($x, $y)
                if ($p.A -gt 0) {
                    $outBmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($p.A, $glyphColor.R, $glyphColor.G, $glyphColor.B))
                }
            }
        }
    }

    $fgPngPath = "$nodpi\risound_icon_fg_$id.png"
    $outBmp.Save($fgPngPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $outBmp.Dispose()

    $bgXml = Build-Background $bg1 $bg2
    $adaptiveXml = Build-AdaptiveIcon "risound_icon_bg_$id" "risound_icon_fg_$id" "risound_icon_mono"

    [System.IO.File]::WriteAllText("$drawable\risound_icon_bg_$id.xml", $bgXml, [System.Text.Encoding]::UTF8)
    [System.IO.File]::WriteAllText("$anydpi\risound_icon_$id.xml", $adaptiveXml, [System.Text.Encoding]::UTF8)
}

# 4. Generate composite badge and standalone icons at standard density sizes
# Densities: mdpi=48, hdpi=72, xhdpi=96, xxhdpi=144, xxxhdpi=192
$densities = @(
    @("mdpi", 48),
    @("hdpi", 72),
    @("xhdpi", 96),
    @("xxhdpi", 144),
    @("xxxhdpi", 192)
)

function Create-ClassicIcon($size, [bool]$isRound) {
    $bmp = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic

    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    if ($isRound) {
        $path.AddEllipse(0, 0, $size, $size)
    } else {
        # Squircle / rounded rect (radius ~ 22% of size)
        $r = [int][Math]::Round($size * 0.22)
        $d = $r * 2
        $path.AddArc(0, 0, $d, $d, 180, 90)
        $path.AddArc($size - $d, 0, $d, $d, 270, 90)
        $path.AddArc($size - $d, $size - $d, $d, $d, 0, 90)
        $path.AddArc(0, $size - $d, $d, $d, 90, 90)
        $path.CloseFigure()
    }

    $cTop = [System.Drawing.Color]::FromArgb(255, 85, 0)   # #FF5500
    $cBot = [System.Drawing.Color]::FromArgb(242, 78, 0)   # #F24E00
    $brush = New-Object System.Drawing.Drawing2D.LinearGradientBrush([System.Drawing.Point]::new(0, 0), [System.Drawing.Point]::new($size, $size), $cTop, $cBot)
    $g.FillPath($brush, $path)
    $brush.Dispose()
    $path.Dispose()

    # Draw centered black glyph
    # For standalone icon, glyph should take ~52% of the icon size
    $gTarget = [int][Math]::Round($size * 0.52)
    $gScale = [Math]::Min($gTarget / $glyphW, $gTarget / $glyphH)
    $gw = [int][Math]::Round($glyphW * $gScale)
    $gh = [int][Math]::Round($glyphH * $gScale)
    $gx = [int][Math]::Round(($size - $gw) / 2)
    $gy = [int][Math]::Round(($size - $gh) / 2)

    # Use blackTemplate cropped to scaled size
    $g.DrawImage($blackTemplate, 
        [System.Drawing.Rectangle]::new($gx, $gy, $gw, $gh),
        [System.Drawing.Rectangle]::new($destX, $destY, $scaledW, $scaledH),
        [System.Drawing.GraphicsUnit]::Pixel)

    $g.Dispose()
    return $bmp
}

# Generate 512x512 badge in drawable-nodpi
$badge512 = Create-ClassicIcon 512 $false
$badge512.Save("$nodpi\risound_icon_badge.png", [System.Drawing.Imaging.ImageFormat]::Png)
$badge512.Dispose()

# Generate density variants
foreach ($d in $densities) {
    $dName = $d[0]
    $dSize = $d[1]

    $drawDir = "$branding\drawable-$dName"
    $mipDir = "$branding\mipmap-$dName"
    [System.IO.Directory]::CreateDirectory($drawDir) | Out-Null
    [System.IO.Directory]::CreateDirectory($mipDir) | Out-Null

    # Badge and icon drawables
    $badge = Create-ClassicIcon $dSize $false
    $badge.Save("$drawDir\risound_icon_badge.png", [System.Drawing.Imaging.ImageFormat]::Png)
    $badge.Save("$drawDir\risound_icon.png", [System.Drawing.Imaging.ImageFormat]::Png)
    $badge.Save("$drawDir\arsound_icon.png", [System.Drawing.Imaging.ImageFormat]::Png)
    $badge.Save("$mipDir\risound_icon_classic.png", [System.Drawing.Imaging.ImageFormat]::Png)
    $badge.Save("$mipDir\ic_launcher.png", [System.Drawing.Imaging.ImageFormat]::Png)
    $badge.Dispose()

    # Round launcher
    $round = Create-ClassicIcon $dSize $true
    $round.Save("$mipDir\ic_launcher_round.png", [System.Drawing.Imaging.ImageFormat]::Png)
    $round.Dispose()
}

$cropped.Dispose()
$whiteTemplate.Dispose()
$blackTemplate.Dispose()

Write-Host "Successfully generated all icons, badges, and mipmaps from custom_icon.png!"
