import os
from pathlib import Path

ROOT = Path(r"e:\StudioProjects\RiSound")
BRANDING_DIR = ROOT / "patches/src/main/resources/soundcloud/branding"
DRAWABLE_DIR = BRANDING_DIR / "drawable"
MIPMAP_DIR = BRANDING_DIR / "mipmap-anydpi"

DRAWABLE_DIR.mkdir(parents=True, exist_ok=True)
MIPMAP_DIR.mkdir(parents=True, exist_ok=True)

ICONS = [
    ("classic", "RiSound Classic", "#0B0F15", "#16202E", "cyan"),
    ("monogram_rs", "RS Monogram", "#0A0E17", "#131C2E", "rs"),
    ("monogram_ri", "Ri Sonic", "#09090B", "#18181B", "ri"),
    ("waves_neon", "Neon Waves", "#0C081A", "#1A1033", "waves"),
    ("equalizer", "Cyber Equalizer", "#111318", "#1A1D24", "eq"),
    ("vinyl", "Vinyl Groove", "#101114", "#181A20", "vinyl"),
    ("resonance", "Resonance Orbit", "#06080F", "#0E1324", "resonance"),
    ("aurora_emerald", "Aurora Emerald", "#021A13", "#042B20", "aurora"),
    ("amber_fire", "Amber Flare", "#140803", "#261005", "amber"),
    ("cobalt_matrix", "Cobalt Matrix", "#050B1A", "#0A1733", "cobalt"),
    ("crimson_bass", "Crimson Bass", "#140406", "#26080C", "crimson"),
    ("violet_pulse", "Violet Pulse", "#0D051C", "#1B0B38", "violet"),
    ("monochrome_dark", "Stealth Dark", "#18181B", "#27272A", "mono_dark"),
    ("monochrome_light", "Pure White", "#F8FAFC", "#E2E8F0", "mono_light"),
    ("vaporwave", "Vaporwave", "#2E0854", "#631046", "vaporwave"),
    ("gold_lux", "Champagne Gold", "#141414", "#242424", "gold"),
    ("glass_frost", "Frosted Glass", "#091824", "#112D42", "glass"),
    ("underground", "Underground Acid", "#000000", "#121212", "acid"),
    ("monet_dynamic", "Dynamic Monet", "@android:color/system_neutral1_900", "@android:color/system_neutral1_800", "monet"),
    ("cyber_glitch", "Cyber Glitch", "#0A0D14", "#151B2B", "glitch"),
]

def make_bg(icon_id, color1, color2):
    if color1.startswith("@"):
        return f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="{color1}"
        android:pathData="M0,0 h108 v108 h-108 Z" />
</vector>"""
    return f"""<?xml version="1.0" encoding="utf-8"?>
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
                <item android:offset="0.0" android:color="{color1}" />
                <item android:offset="1.0" android:color="{color2}" />
            </gradient>
        </aapt:attr>
    </path>
</vector>"""

def make_fg(icon_id, style):
    if style == "cyan":
        # Classic RiSound: Central glowing core + 3 concentric acoustic arc pairs
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Center Audio Core -->
    <path
        android:fillColor="#00E5FF"
        android:pathData="M54,48 A6,6 0 1,0 54,60 A6,6 0 1,0 54,48 Z" />
    <!-- Inner Sonic Arcs -->
    <path
        android:strokeColor="#00E5FF"
        android:strokeWidth="4"
        android:strokeLineCap="round"
        android:pathData="M43,43 A16,16 0 0,0 43,65 M65,43 A16,16 0 0,1 65,65" />
    <!-- Mid Sonic Arcs -->
    <path
        android:strokeColor="#38BDF8"
        android:strokeWidth="4"
        android:strokeLineCap="round"
        android:pathData="M34,35 A28,28 0 0,0 34,73 M74,35 A28,28 0 0,1 74,73" />
    <!-- Outer Sonic Arcs -->
    <path
        android:strokeColor="#0284C7"
        android:strokeWidth="3.5"
        android:strokeLineCap="round"
        android:pathData="M26,28 A40,40 0 0,0 26,80 M82,28 A40,40 0 0,1 82,80" />
</vector>"""

    elif style == "rs":
        # Geometric RS Monogram
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Letter R -->
    <path
        android:strokeColor="#38BDF8"
        android:strokeWidth="5"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:pathData="M32,76 L32,32 L46,32 C54,32 54,48 46,48 L32,48 M44,48 L54,76" />
    <!-- Letter S -->
    <path
        android:strokeColor="#818CF8"
        android:strokeWidth="5"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:pathData="M76,36 C72,32 62,32 60,38 C58,44 76,46 76,58 C76,70 64,74 58,70" />
</vector>"""

    elif style == "ri":
        # Bold 'Ri' Sonic Typography
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- R -->
    <path
        android:strokeColor="#00E5FF"
        android:strokeWidth="5.5"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:pathData="M32,76 L32,32 L46,32 C54,32 54,48 46,48 L32,48 M44,48 L54,76" />
    <!-- i stem -->
    <path
        android:strokeColor="#00E5FF"
        android:strokeWidth="5.5"
        android:strokeLineCap="round"
        android:pathData="M70,48 L70,76" />
    <!-- i dot -->
    <path
        android:fillColor="#EC4899"
        android:pathData="M70,32 A4.5,4.5 0 1,0 70,41 A4.5,4.5 0 1,0 70,32 Z" />
</vector>"""

    elif style == "waves":
        # Dual Interlaced Neon Sine Waves
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#00F0FF"
        android:strokeWidth="5"
        android:strokeLineCap="round"
        android:pathData="M24,54 C34,30 44,30 54,54 C64,78 74,78 84,54" />
    <path
        android:strokeColor="#FF007F"
        android:strokeWidth="5"
        android:strokeLineCap="round"
        android:pathData="M24,54 C34,78 44,78 54,54 C64,30 74,30 84,54" />
    <!-- Center Resonance Nodes -->
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M54,51 A3,3 0 1,0 54,57 A3,3 0 1,0 54,51 Z" />
</vector>"""

    elif style == "eq":
        # Cyber Spectrum Equalizer Bars
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:fillColor="#10B981" android:pathData="M27,48 C27,45.8 28.8,44 31,44 C33.2,44 35,45.8 35,48 L35,60 C35,62.2 33.2,64 31,64 C28.8,64 27,62.2 27,60 Z" />
    <path android:fillColor="#14B8A6" android:pathData="M39,38 C39,35.8 40.8,34 43,34 C45.2,34 47,35.8 47,38 L47,70 C47,72.2 45.2,74 43,74 C40.8,74 39,72.2 39,70 Z" />
    <path android:fillColor="#06B6D4" android:pathData="M51,28 C51,25.8 52.8,24 55,24 C57.2,24 59,25.8 59,28 L59,80 C59,82.2 57.2,84 55,84 C52.8,84 51,82.2 51,80 Z" />
    <path android:fillColor="#3B82F6" android:pathData="M63,38 C63,35.8 64.8,34 67,34 C69.2,34 71,35.8 71,38 L71,70 C71,72.2 69.2,74 67,74 C64.8,74 63,72.2 63,70 Z" />
    <path android:fillColor="#8B5CF6" android:pathData="M75,48 C75,45.8 76.8,44 79,44 C81.2,44 83,45.8 83,48 L83,60 C83,62.2 81.2,64 79,64 C76.8,64 75,62.2 75,60 Z" />
</vector>"""

    elif style == "vinyl":
        # Vinyl Record Disc
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Vinyl Disc -->
    <path
        android:fillColor="#1C1D22"
        android:strokeColor="#2E3038"
        android:strokeWidth="1.5"
        android:pathData="M54,24 A30,30 0 1,0 54,84 A30,30 0 1,0 54,24 Z" />
    <!-- Grooves -->
    <path
        android:strokeColor="#2D2F38"
        android:strokeWidth="1"
        android:pathData="M54,29 A25,25 0 1,0 54,79 A25,25 0 1,0 54,29 Z" />
    <path
        android:strokeColor="#2D2F38"
        android:strokeWidth="1"
        android:pathData="M54,35 A19,19 0 1,0 54,73 A19,19 0 1,0 54,35 Z" />
    <!-- Label -->
    <path
        android:fillColor="#F59E0B"
        android:pathData="M54,42 A12,12 0 1,0 54,66 A12,12 0 1,0 54,42 Z" />
    <!-- Spindle Hole -->
    <path
        android:fillColor="#0B0F15"
        android:pathData="M54,51 A3,3 0 1,0 54,57 A3,3 0 1,0 54,51 Z" />
</vector>"""

    elif style == "resonance":
        # Concentric Acoustic Rings
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#0284C7"
        android:strokeWidth="2.5"
        android:pathData="M54,24 A30,30 0 1,0 54,84 A30,30 0 1,0 54,24 Z" />
    <path
        android:strokeColor="#0EA5E9"
        android:strokeWidth="3"
        android:pathData="M54,34 A20,20 0 1,0 54,74 A20,20 0 1,0 54,34 Z" />
    <path
        android:strokeColor="#38BDF8"
        android:strokeWidth="3.5"
        android:pathData="M54,44 A10,10 0 1,0 54,64 A10,10 0 1,0 54,44 Z" />
    <path
        android:fillColor="#E0F2FE"
        android:pathData="M54,50 A4,4 0 1,0 54,58 A4,4 0 1,0 54,50 Z" />
</vector>"""

    elif style == "aurora":
        # Aurora Emerald Wave
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#10B981"
        android:strokeWidth="5"
        android:strokeLineCap="round"
        android:pathData="M26,50 C38,28 44,76 54,52 C64,28 70,76 82,50" />
    <path
        android:strokeColor="#34D399"
        android:strokeWidth="3"
        android:strokeLineCap="round"
        android:pathData="M30,58 C40,42 46,68 54,56 C62,44 68,68 78,58" />
    <path
        android:fillColor="#6EE7B7"
        android:pathData="M54,51 A3,3 0 1,0 54,57 A3,3 0 1,0 54,51 Z" />
</vector>"""

    elif style == "amber":
        # Molten Amber Flare
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#F97316"
        android:strokeWidth="4.5"
        android:strokeLineCap="round"
        android:pathData="M26,54 C34,36 44,36 54,54 C64,72 74,72 82,54" />
    <path
        android:strokeColor="#FBBF24"
        android:strokeWidth="3.5"
        android:strokeLineCap="round"
        android:pathData="M32,54 C40,42 46,42 54,54 C62,66 68,66 76,54" />
    <path
        android:fillColor="#FEF08A"
        android:pathData="M54,49 A5,5 0 1,0 54,59 A5,5 0 1,0 54,49 Z" />
</vector>"""

    elif style == "cobalt":
        # Cobalt Matrix Grid
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#2563EB"
        android:strokeWidth="4"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:pathData="M26,54 L36,54 L44,32 L54,76 L64,40 L72,54 L82,54" />
    <path
        android:fillColor="#60A5FA"
        android:pathData="M44,32 A3,3 0 1,0 44,38 A3,3 0 1,0 44,32 Z M54,70 A3,3 0 1,0 54,76 A3,3 0 1,0 54,70 Z M64,40 A3,3 0 1,0 64,46 A3,3 0 1,0 64,40 Z" />
</vector>"""

    elif style == "crimson":
        # Crimson Heavy Bass
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#EF4444"
        android:strokeWidth="5"
        android:strokeLineCap="round"
        android:pathData="M28,54 C34,26 44,26 50,54 C56,82 66,82 72,54 M72,54 C76,40 80,40 84,54" />
    <path
        android:fillColor="#F87171"
        android:pathData="M50,49 A5,5 0 1,0 50,59 A5,5 0 1,0 50,49 Z" />
</vector>"""

    elif style == "violet":
        # Synthwave Violet Pulse
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#A855F7"
        android:strokeWidth="4.5"
        android:strokeLineCap="round"
        android:pathData="M26,54 L38,54 L44,34 L52,74 L60,42 L66,54 L82,54" />
    <path
        android:strokeColor="#E879F9"
        android:strokeWidth="2"
        android:strokeLineCap="round"
        android:pathData="M26,54 L38,54 L44,34 L52,74 L60,42 L66,54 L82,54" />
</vector>"""

    elif style == "mono_dark":
        # Minimalist Dark (White glyph)
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#F4F4F5"
        android:pathData="M32,44 C32,41.8 33.8,40 36,40 C38.2,40 40,41.8 40,44 L40,64 C40,66.2 38.2,68 36,68 C33.8,68 32,66.2 32,64 Z M44,34 C44,31.8 45.8,30 48,30 C50.2,30 52,31.8 52,34 L52,74 C52,76.2 50.2,78 48,78 C45.8,78 44,76.2 44,74 Z M56,26 C56,23.8 57.8,22 60,22 C62.2,22 64,23.8 64,26 L64,82 C64,84.2 62.2,86 60,86 C57.8,86 56,84.2 56,82 Z M68,38 C68,35.8 69.8,34 72,34 C74.2,34 76,35.8 76,38 L76,70 C76,72.2 74.2,74 72,74 C69.8,74 68,72.2 68,70 Z" />
</vector>"""

    elif style == "mono_light":
        # Minimalist Light (Ink black glyph)
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#0F172A"
        android:pathData="M32,44 C32,41.8 33.8,40 36,40 C38.2,40 40,41.8 40,44 L40,64 C40,66.2 38.2,68 36,68 C33.8,68 32,66.2 32,64 Z M44,34 C44,31.8 45.8,30 48,30 C50.2,30 52,31.8 52,34 L52,74 C52,76.2 50.2,78 48,78 C45.8,78 44,76.2 44,74 Z M56,26 C56,23.8 57.8,22 60,22 C62.2,22 64,23.8 64,26 L64,82 C64,84.2 62.2,86 60,86 C57.8,86 56,84.2 56,82 Z M68,38 C68,35.8 69.8,34 72,34 C74.2,34 76,35.8 76,38 L76,70 C76,72.2 74.2,74 72,74 C69.8,74 68,72.2 68,70 Z" />
</vector>"""

    elif style == "vaporwave":
        # Vaporwave Sunset Grid & Waves
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#F472B6"
        android:pathData="M54,26 A18,18 0 0,0 36,44 L72,44 A18,18 0 0,0 54,26 Z" />
    <path
        android:strokeColor="#22D3EE"
        android:strokeWidth="4"
        android:strokeLineCap="round"
        android:pathData="M24,56 C34,44 44,44 54,56 C64,68 74,68 84,56 M24,68 C34,56 44,56 54,68 C64,80 74,80 84,68" />
</vector>"""

    elif style == "gold":
        # Luxury Champagne Gold Crest
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#D97706"
        android:strokeWidth="3.5"
        android:pathData="M54,26 A28,28 0 1,0 54,82 A28,28 0 1,0 54,26 Z" />
    <path
        android:strokeColor="#FCD34D"
        android:strokeWidth="3"
        android:strokeLineCap="round"
        android:pathData="M42,42 A17,17 0 0,0 42,66 M66,42 A17,17 0 0,1 66,66" />
    <path
        android:fillColor="#FEF08A"
        android:pathData="M54,49 A5,5 0 1,0 54,59 A5,5 0 1,0 54,49 Z" />
</vector>"""

    elif style == "glass":
        # Frosted Glass Prism
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#7DD3FC"
        android:strokeWidth="4"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:pathData="M54,26 L80,72 L28,72 Z" />
    <path
        android:strokeColor="#E0F2FE"
        android:strokeWidth="3"
        android:strokeLineCap="round"
        android:pathData="M54,26 L54,72" />
    <path
        android:fillColor="#38BDF8"
        android:pathData="M54,48 A4,4 0 1,0 54,56 A4,4 0 1,0 54,48 Z" />
</vector>"""

    elif style == "acid":
        # Underground Acid Rave
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#22C55E"
        android:strokeWidth="5"
        android:strokeLineCap="round"
        android:pathData="M26,54 C34,28 44,80 54,54 C64,28 74,80 82,54" />
    <path
        android:fillColor="#A3E635"
        android:pathData="M54,48 A6,6 0 1,0 54,60 A6,6 0 1,0 54,48 Z" />
</vector>"""

    elif style == "monet":
        # Material You System Monet
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="@android:color/system_accent1_200"
        android:pathData="M32,44 C32,41.8 33.8,40 36,40 C38.2,40 40,41.8 40,44 L40,64 C40,66.2 38.2,68 36,68 C33.8,68 32,66.2 32,64 Z M44,34 C44,31.8 45.8,30 48,30 C50.2,30 52,31.8 52,34 L52,74 C52,76.2 50.2,78 48,78 C45.8,78 44,76.2 44,74 Z M56,26 C56,23.8 57.8,22 60,22 C62.2,22 64,23.8 64,26 L64,82 C64,84.2 62.2,86 60,86 C57.8,86 56,84.2 56,82 Z M68,38 C68,35.8 69.8,34 72,34 C74.2,34 76,35.8 76,38 L76,70 C76,72.2 74.2,74 72,74 C69.8,74 68,72.2 68,70 Z" />
</vector>"""

    elif style == "glitch":
        # Cyberpunk Glitch Wave
        return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Red offset -->
    <path
        android:strokeColor="#FF0055"
        android:strokeWidth="4"
        android:strokeLineCap="round"
        android:pathData="M24,52 C34,28 44,28 54,52 C64,76 74,76 84,52" />
    <!-- Cyan offset -->
    <path
        android:strokeColor="#00FFFF"
        android:strokeWidth="4"
        android:strokeLineCap="round"
        android:pathData="M28,56 C38,32 48,32 58,56 C68,80 78,80 88,56" />
</vector>"""

    return ""

def make_mono():
    return """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="M32,44 C32,41.79 33.79,40 36,40 C38.21,40 40,41.79 40,44 L40,64 C40,66.21 38.21,68 36,68 C33.79,68 32,66.21 32,64 Z M44,34 C44,31.79 45.79,30 48,30 C50.21,30 52,31.79 52,34 L52,74 C52,76.21 50.21,78 48,78 C45.79,78 44,76.21 44,74 Z M56,26 C56,23.79 57.79,22 60,22 C62.21,22 64,23.79 64,26 L64,82 C64,84.21 62.21,86 60,86 C57.79,86 56,84.21 56,82 Z M68,38 C68,35.79 69.79,34 72,34 C74.21,34 76,35.79 76,38 L76,70 C76,72.21 74.21,74 72,74 C69.79,74 68,72.21 68,70 Z" />
</vector>"""

def make_adaptive(icon_id):
    return f"""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/risound_icon_bg_{icon_id}" />
    <foreground android:drawable="@drawable/risound_icon_fg_{icon_id}" />
    <monochrome android:drawable="@drawable/risound_icon_mono" />
</adaptive-icon>"""

# Write monochrome
(DRAWABLE_DIR / "risound_icon_mono.xml").write_text(make_mono(), encoding="utf-8")
(DRAWABLE_DIR / "risound_launcher_foreground.xml").write_text(make_mono(), encoding="utf-8")

# Write each icon
for icon_id, name, c1, c2, style in ICONS:
    bg_xml = make_bg(icon_id, c1, c2)
    fg_xml = make_fg(icon_id, style)
    adapt_xml = make_adaptive(icon_id)
    (DRAWABLE_DIR / f"risound_icon_bg_{icon_id}.xml").write_text(bg_xml, encoding="utf-8")
    (DRAWABLE_DIR / f"risound_icon_fg_{icon_id}.xml").write_text(fg_xml, encoding="utf-8")
    (MIPMAP_DIR / f"risound_icon_{icon_id}.xml").write_text(adapt_xml, encoding="utf-8")

print(f"Successfully generated {len(ICONS)} RiSound vector adaptive icons!")
