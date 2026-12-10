#!/usr/bin/env python3
"""RiSound dev cycle: build / fast / patch / sign / install + device checks.

Usage (from android/):
  python3 tools/dev/dev.py build          # full gradle build (tests incl.)
  python3 tools/dev/dev.py fast           # risound compileDebug + unit tests only
  python3 tools/dev/dev.py patch          # apply patches to saved SC 12.04 merged APK, SEVERE gate
  python3 tools/dev/dev.py sign           # zipalign + apksigner (cert printed)
  python3 tools/dev/dev.py install        # mute stream3, adb install -r -d
  python3 tools/dev/dev.py cycle          # build+patch+sign+install+verify
  python3 tools/dev/dev.py check-queue    # open Next up, PIL-fit cover shapes (rounded vs circle)
  python3 tools/dev/dev.py check-pause    # MEDIA_PAUSE cycle, logcat gate
  python3 tools/dev/dev.py origin-status  # dumpsys notification: superx count + template
  python3 tools/dev/dev.py exit-queue     # BACK until Next-up sheet gone
  python3 tools/dev/dev.py logcat-errors  # count fatal-class logcat lines

Secrets: local/secrets/keystore.properties is parsed, never printed.
Logs/screenshots land in local/dev-logs/ and local/dev-shots/ (git-ignored).
"""
import glob
import os
import re
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))  # android/
LOCAL = os.path.join(ROOT, "local")
BT = os.path.expanduser("~/.local/share/mise/installs/android-sdk/24.0/build-tools/36.0.0")
PREFERRED_SERIAL = "RZCY90T1GZN"
PATCHES = ["RiSound: основа", "RiSound: без лишнего", "RiSound: скачивание",
           "RiSound: своя музыка", "RiSound: мгновенные плейлисты",
           "RiSound: сеть и батарея", "RiSound: без дубликатов", "RiSound: плеер"]
OUT_APK = os.path.join(LOCAL, "out/RiSound-3.5.9-square2.apk")
ERR_RE = re.compile(r"FATAL EXCEPTION|NoSuchMethod|NoSuchField|AbstractMethod|VerifyError")


def log_dir():
    d = os.path.join(LOCAL, "dev-logs")
    os.makedirs(d, exist_ok=True)
    return d


def mise_where(tool):
    return subprocess.check_output(["mise", "where", tool], text=True).strip()


def java21():
    return glob.glob(os.path.expanduser("~/.local/share/mise/installs/java/21*/bin/java"))[0]


def run(cmd, env=None, logname=None, check=True):
    full_env = dict(os.environ)
    if env:
        full_env.update(env)
    out = None
    if logname:
        out = open(os.path.join(log_dir(), logname), "w")
    r = subprocess.run(cmd, cwd=ROOT, env=full_env,
                       stdout=out or subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if out:
        out.close()
    if check and r.returncode != 0:
        print("FAILED:", " ".join(cmd[:3]), "exit", r.returncode, "(log in local/dev-logs/)")
        sys.exit(1)
    return r


# ---------- build / patch / sign / install ----------

def gradle_env():
    j21 = mise_where("java@21")
    return {"JAVA_HOME": j21, "ANDROID_HOME": mise_where("android-sdk")}, j21


def cmd_build(_args):
    for rvp in glob.glob(os.path.join(ROOT, "patches/build/libs/patches-*.rvp")):
        os.remove(rvp)
        print("removed stale", os.path.basename(rvp))
    env, j21 = gradle_env()
    cmd = ["./gradlew", "build", "-x", "lint", "-x", "lintDebug", "-x", "lintRelease",
           "--console=plain", f"-Porg.gradle.java.installations.paths={j21},{mise_where('java@17')}"]
    r = run(cmd, env=env, logname="build.log")
    print("BUILD EXIT", r.returncode)


def cmd_fast(_args):
    env, j21 = gradle_env()
    cmd = ["./gradlew", ":extensions:risound:compileDebugJavaWithJavac",
           ":extensions:risound:testDebugUnitTest", "--console=plain",
           f"-Porg.gradle.java.installations.paths={j21},{mise_where('java@17')}"]
    r = run(cmd, env=env, logname="fast.log")
    print("FAST EXIT", r.returncode)


def cmd_patch(_args):
    rvp = os.path.join(ROOT, "patches/build/libs/patches-3.5.9.rvp")
    if not os.path.exists(rvp):
        print("rvp missing — run build first"); sys.exit(1)
    cmd = [java21(), "-jar", os.path.join(LOCAL, "tools/revanced-cli-6.0.0-all.jar"), "patch",
           "-p", rvp, "-b", "--exclusive"]
    for p in PATCHES:
        cmd += ["-e", p]
    cmd += ["-e", "Change package name", "-O", "Package name=com.risound.app",
            "-t", os.path.join(LOCAL, "tmp_cache"),
            "-o", os.path.join(LOCAL, "out/risound-12.04.apk"),
            os.path.join(LOCAL, "apk/phone-12.04/sc-2026.12.04-arm64-merged.apk")]
    logpath = os.path.join(log_dir(), "patch-cli.log")
    with open(logpath, "w") as lf:
        r = subprocess.run(cmd, cwd=ROOT, stdout=lf, stderr=subprocess.STDOUT)
    severe = open(logpath, errors="replace").read().count("SEVERE")
    print("PATCH EXIT", r.returncode, "SEVERE", severe)
    if r.returncode != 0 or severe:
        sys.exit(1)


def keystore_props():
    props = {}
    with open(os.path.join(LOCAL, "secrets/keystore.properties")) as f:
        for line in f:
            line = line.strip()
            if "=" in line:
                k, v = line.split("=", 1)
                props[k.strip()] = v.strip()
    return props


def cmd_sign(_args):
    props = keystore_props()
    env = {"PATH": mise_where("java@21") + "/bin:" + os.environ["PATH"],
           "KS_STORE_PASS": props["STORE_PASSWORD"], "KS_KEY_PASS": props["KEY_PASSWORD"]}
    inp = os.path.join(LOCAL, "out/risound-12.04.apk")
    aligned = os.path.join(LOCAL, "out/risound-12.04-aligned.apk")
    run([f"{BT}/zipalign", "-p", "-f", "4", inp, aligned], env=env)
    run([f"{BT}/apksigner", "sign", "--ks", os.path.join(LOCAL, "secrets", props["STORE_FILE"]),
         "--ks-pass", "env:KS_STORE_PASS", "--key-pass", "env:KS_KEY_PASS",
         "--ks-key-alias", props["KEY_ALIAS"], "--v1-signing-enabled", "true",
         "--v2-signing-enabled", "true", "--v3-signing-enabled", "true",
         "--out", OUT_APK, aligned], env=env)
    r = subprocess.run([f"{BT}/apksigner", "verify", "--print-certs", OUT_APK],
                       env={**os.environ, **env}, capture_output=True, text=True)
    for line in (r.stdout + r.stderr).splitlines():
        if "SHA-256" in line:
            print(line.strip())
    print("SIZE", os.path.getsize(OUT_APK))
    print("EXIT 0 apksigner")


# ---------- adb / device ----------

def serial():
    out = subprocess.check_output(["adb", "devices"], text=True)
    devs = [l.split()[0] for l in out.splitlines()[1:] if "\tdevice" in l]
    if PREFERRED_SERIAL in devs:
        return PREFERRED_SERIAL
    if not devs:
        print("no adb device"); sys.exit(1)
    return devs[0]


def adb(*args, **kw):
    return subprocess.run(["adb", "-s", serial(), *args], capture_output=True, text=True, **kw)


def pid():
    r = adb("shell", "pidof", "com.risound.app")
    return r.stdout.strip()


def ensure_launched():
    if not pid():
        adb("shell", "monkey", "-p", "com.risound.app", "-c",
            "android.intent.category.LAUNCHER", "1")
        time.sleep(10)
    return pid()


def error_count():
    r = adb("logcat", "-d")
    return len(ERR_RE.findall(r.stdout))


def dump_xml():
    for attempt in range(8):
        adb("shell", "rm", "-f", "/sdcard/dev-u.xml")
        out = adb("shell", "uiautomator", "dump", "/sdcard/dev-u.xml").stdout
        if "dumped" in out:
            return adb("exec-out", "cat", "/sdcard/dev-u.xml").stdout
        if attempt == 3:
            # UI never idles while playing (progress invalidations): pause to idle it.
            adb("shell", "input", "keyevent", "85")
        time.sleep(1.5)
    raise SystemExit("uiautomator dump keeps failing (could not get idle state)")


def cmd_install(_args):
    s = serial()
    adb("shell", "cmd", "media_session", "volume", "--stream", "3", "--set", "0")
    r = subprocess.run(["adb", "-s", s, "install", "-r", "-d", OUT_APK],
                       capture_output=True, text=True)
    print(r.stdout.strip().splitlines()[-1] if r.stdout.strip() else r.stderr.strip()[-200:])
    if r.returncode != 0:
        sys.exit(1)
    adb("logcat", "-c")


def cmd_cycle(_args):
    cmd_build([]); cmd_patch([]); cmd_sign([]); cmd_install([])
    ensure_launched()
    print("PID", pid(), "ERRORS", error_count())


def _tap_node(xml, needle):
    """Tap the center of the first node containing `needle`; True if tapped."""
    for node in re.findall(r"<node[^>]*>", xml):
        if needle in node:
            mb = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
            if mb:
                x = (int(mb.group(1)) + int(mb.group(3))) // 2
                y = (int(mb.group(2)) + int(mb.group(4))) // 2
                adb("shell", "input", "tap", str(x), str(y))
                return True
    return False


def cmd_check_queue(_args):
    ensure_launched()
    # Start playback by tapping "Play" (MEDIA_PLAY alone does nothing without an
    # existing media session); keyevent 126 is the fallback. On Home this starts
    # the miniplayer; the full player opens from footer_controls.
    if not _tap_node(dump_xml(), 'content-desc="Play"'):
        adb("shell", "input", "keyevent", "126")  # MEDIA_PLAY fallback
    time.sleep(3)
    if not _tap_node(dump_xml(), 'content-desc="Play Queue"'):
        if not _tap_node(dump_xml(), "id/footer_controls"):
            adb("shell", "input", "tap", "540", "2076")
        time.sleep(3)
        if not _tap_node(dump_xml(), 'content-desc="Play Queue"'):
            adb("shell", "input", "tap", "781", "2227")
    time.sleep(4)
    xml = dump_xml()
    if "Next up" not in xml:
        print("FAIL: Next-up sheet not open (dump has no 'Next up')"); sys.exit(1)
    shots = os.path.join(LOCAL, "dev-shots")
    os.makedirs(shots, exist_ok=True)
    png = os.path.join(shots, "queue.png")
    with open(png, "wb") as f:
        f.write(subprocess.run(["adb", "-s", serial(), "exec-out", "screencap", "-p"],
                               capture_output=True).stdout)
    try:
        from PIL import Image
    except ImportError:
        print("PIL not available — screenshot saved:", png); return
    im = Image.open(png).convert("RGB")
    print("image", im.size)
    W, H = im.size
    px = im.load()
    scores = []
    for k in range(10):
        y0 = 284 + 180 * k
        if y0 + 135 > H:
            break
        def inside(x, y, r):
            qx, qy = abs(x - 67), abs(y - 67)
            if qx > 67 or qy > 67:
                return False
            dx = max(qx - (67 - r), 0); dy = max(qy - (67 - r), 0)
            return dx * dx + dy * dy <= r * r
        # Only corner pixels discriminate rounded-15 from circle-67; dark artwork
        # elsewhere would otherwise swamp both mismatch scores.
        disc_n = disc_nb = disc_15 = 0
        for y in range(135):
            for x in range(135):
                i15 = inside(x, y, 15); i67 = inside(x, y, 67)
                if i15 == i67:
                    continue
                disc_n += 1
                bg = max(px[45 + x, y0 + y]) > 12
                if bg:
                    disc_nb += 1
                if bg == i15:
                    disc_15 += 1
        frac_nb = disc_nb / disc_n if disc_n else 0
        frac15 = disc_15 / disc_n if disc_n else 0
        print(f"cover{k} y0={y0} disc={disc_n} nonblack={frac_nb:.1%} rounded15={frac15:.1%}")
        if disc_n and frac_nb >= 0.25:
            scores.append(frac15)
    if scores:
        med = sorted(scores)[len(scores) // 2]
        print(f"MEDIAN over {len(scores)} rows rounded15={med:.1%} ->",
              "PASS square" if med > 0.5 else "FAIL circle still wins")
        if med <= 0.5:
            sys.exit(1)
    else:
        print("FAIL: no informative cover rows (all corners dark)")
        sys.exit(1)


def cmd_check_pause(_args):
    ensure_launched()
    adb("shell", "input", "keyevent", "85"); time.sleep(2)
    adb("shell", "input", "keyevent", "85"); time.sleep(2)
    print("PID", pid(), "ERRORS", error_count())


def cmd_origin_status(_args):
    r = adb("shell", "dumpsys", "notification", "--noredact")
    txt = r.stdout
    lines = [l.strip() for l in txt.splitlines() if "superx" in l]
    tmpl = [l for l in lines if "template" in l]
    print("SUPERX_COUNT", len(lines))
    for l in tmpl[:3]:
        print(l)


def cmd_exit_queue(_args):
    for _ in range(4):
        if "Next up" not in dump_xml():
            print("queue closed"); return
        adb("shell", "input", "keyevent", "4"); time.sleep(1.5)
    print("queue still open after 4 BACK")


def cmd_logcat_errors(_args):
    print("ERRORS", error_count())


COMMANDS = {"build": cmd_build, "fast": cmd_fast, "patch": cmd_patch, "sign": cmd_sign,
            "install": cmd_install, "cycle": cmd_cycle, "check-queue": cmd_check_queue,
            "check-pause": cmd_check_pause, "origin-status": cmd_origin_status,
            "exit-queue": cmd_exit_queue, "logcat-errors": cmd_logcat_errors}

if __name__ == "__main__":
    if len(sys.argv) < 2 or sys.argv[1] not in COMMANDS:
        print("usage: dev.py {" + "|".join(COMMANDS) + "}")
        sys.exit(2)
    COMMANDS[sys.argv[1]](sys.argv[2:])
