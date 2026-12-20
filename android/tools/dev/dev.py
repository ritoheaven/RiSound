#!/usr/bin/env python3
"""RiSound dev cycle: build / fast / patch / sign / install + device checks.

Usage (from android/):
  python3 tools/dev/dev.py build          # full gradle build (tests incl.)
  python3 tools/dev/dev.py fast           # risound compileDebug + unit tests only
  python3 tools/dev/dev.py patch          # apply patches to the saved SoundCloud merged APK, SEVERE gate
  python3 tools/dev/dev.py sign           # zipalign + apksigner (cert printed)
  python3 tools/dev/dev.py install        # mute stream3, adb install -r
  python3 tools/dev/dev.py cycle          # build+patch+sign+install+verify
  python3 tools/dev/dev.py check-queue    # open Next up, PIL-fit cover shapes (rounded vs circle)
  python3 tools/dev/dev.py check-pause    # MEDIA_PAUSE cycle, logcat gate
  python3 tools/dev/dev.py origin-status  # dumpsys notification: superx count + template
  python3 tools/dev/dev.py exit-queue     # BACK until Next-up sheet gone
  python3 tools/dev/dev.py logcat-errors  # count fatal-class logcat lines
  python3 tools/dev/dev.py doctor         # preflight: device, tools, inputs (no secrets printed)
  python3 tools/dev/dev.py check-drag     # DragReorder e2e on Library playlists (restores order)
  python3 tools/dev/dev.py check-downloads # open Library Downloads screen, injection log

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
TARGET_SOURCE = os.path.join(
    ROOT, "patches/src/main/kotlin/app/risound/patches/soundcloud/misc/SoundCloudTarget.kt")
ERR_RE = re.compile(r"FATAL EXCEPTION|NoSuchMethod|NoSuchField|AbstractMethod|VerifyError")


def read_version_name():
    with open(os.path.join(ROOT, "version.properties"), encoding="utf-8") as f:
        for line in f:
            key, sep, value = line.partition("=")
            if sep and key.strip() == "VERSION_NAME":
                return value.strip()
    raise SystemExit("VERSION_NAME missing in version.properties")


def read_soundcloud_version():
    with open(TARGET_SOURCE, encoding="utf-8") as f:
        m = re.search(r'SOUNDCLOUD_VERSION\s*=\s*"([^"]+)"', f.read())
    if not m:
        raise SystemExit("SOUNDCLOUD_VERSION missing in " + TARGET_SOURCE)
    return m.group(1)


VERSION_NAME = read_version_name()
SOUNDCLOUD_VERSION = read_soundcloud_version()            # from SoundCloudTarget.kt
SOUNDCLOUD_RELEASE = SOUNDCLOUD_VERSION.split("-", 1)[0]  # drop the "-release" suffix
SOUNDCLOUD_TAG = ".".join(SOUNDCLOUD_RELEASE.split(".")[-2:])  # month.day: split folder and output tag
SC_SPLIT_DIR = os.path.join(LOCAL, "apk", "phone-" + SOUNDCLOUD_TAG)
SC_APK = os.path.join(SC_SPLIT_DIR, f"sc-{SOUNDCLOUD_RELEASE}-arm64-merged.apk")
PATCHED_APK = os.path.join(LOCAL, "out", f"risound-{SOUNDCLOUD_TAG}.apk")
ALIGNED_APK = os.path.join(LOCAL, "out", f"risound-{SOUNDCLOUD_TAG}-aligned.apk")
OUT_APK = os.path.join(LOCAL, "out", f"RiSound-{VERSION_NAME}-square2.apk")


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
    rvp = os.path.join(ROOT, "patches/build/libs", f"patches-{VERSION_NAME}.rvp")
    if not os.path.isfile(rvp):
        print(f"rvp missing for v{VERSION_NAME}: {rvp} — run build first"); sys.exit(1)
    cmd = [java21(), "-jar", os.path.join(LOCAL, "tools/revanced-cli-6.0.0-all.jar"), "patch",
           "-p", rvp, "-b", "--exclusive"]
    for p in PATCHES:
        cmd += ["-e", p]
    cmd += ["-e", "Change package name", "-O", "Package name=com.risound.app",
            "-t", os.path.join(LOCAL, "tmp_cache"),
            "-o", PATCHED_APK,
            SC_APK]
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


CERT_SHA256_RE = re.compile(r"SHA-256 digest:\s*([0-9a-fA-F:]+)")


def certificate_sha256(apksigner_output):
    """Certificate SHA-256 digests from apksigner --print-certs output, normalized."""
    return [m.group(1).replace(":", "").lower() for m in CERT_SHA256_RE.finditer(apksigner_output)]


def cmd_sign(_args):
    props = keystore_props()
    env = {"PATH": mise_where("java@21") + "/bin:" + os.environ["PATH"],
           "KS_STORE_PASS": props["STORE_PASSWORD"], "KS_KEY_PASS": props["KEY_PASSWORD"]}
    inp = PATCHED_APK
    aligned = ALIGNED_APK
    run([f"{BT}/zipalign", "-p", "-f", "4", inp, aligned], env=env)
    run([f"{BT}/apksigner", "sign", "--ks", os.path.join(LOCAL, "secrets", props["STORE_FILE"]),
         "--ks-pass", "env:KS_STORE_PASS", "--key-pass", "env:KS_KEY_PASS",
         "--ks-key-alias", props["KEY_ALIAS"], "--v1-signing-enabled", "true",
         "--v2-signing-enabled", "true", "--v3-signing-enabled", "true",
         "--out", OUT_APK, aligned], env=env)
    r = subprocess.run([f"{BT}/apksigner", "verify", "--print-certs", OUT_APK],
                       env={**os.environ, **env}, capture_output=True, text=True)
    if r.returncode != 0:
        print("FAILED apksigner verify exit", r.returncode)
        sys.exit(1)
    digests = certificate_sha256((r.stdout or "") + (r.stderr or ""))
    if not digests:
        print("FAILED apksigner verify printed no certificate SHA-256 digest")
        sys.exit(1)
    for digest in digests:
        print("SHA-256", digest)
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
    if not os.path.isfile(OUT_APK):
        print("signed APK missing:", OUT_APK, "— run sign first")
        sys.exit(1)
    s = serial()
    adb("shell", "cmd", "media_session", "volume", "--stream", "3", "--set", "0")
    r = subprocess.run(["adb", "-s", s, "install", "-r", OUT_APK],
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


def _playlist_rows(xml):
    """Playlist title rows on the collection screen: (y_center, x_center, text)."""
    meta = ("Tracks", "Playlist", "·")
    out = []
    for n in re.findall(r"<node[^>]*>", xml):
        t = re.search(r'text="([^"]+)"', n)
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if t and b and not t.group(1).endswith(meta) and not t.group(1).startswith("Search") \
                and t.group(1) not in ("Home", "Playlists", "Create new", "Import"):
            x1, y1, x2, y2 = (int(b.group(i)) for i in (1, 2, 3, 4))
            out.append(((y1 + y2) // 2, (x1 + x2) // 2, t.group(1)))
    picked = []
    for y, x, t in sorted(out):
        if picked and y - picked[-1][0] < 150:
            continue
        picked.append((y, x, t))
    return picked


def _drag_row(x1, y1, x2, y2):
    # 8s draganddrop: the finger stays within touch slop past the long-press
    # timeout, so SC's ItemTouchHelper drag engages; a tap ends the wiggle mode.
    adb("shell", "input", "draganddrop", str(x1), str(y1), str(x2), str(y2), "8000")
    time.sleep(2)
    adb("shell", "input", "tap", str(x1), str(y1))
    time.sleep(1)
    adb("shell", "input", "keyevent", "85"); time.sleep(1)


def cmd_check_drag(_args):
    """DragReorder e2e: reorder playlists, verify, drag back to restore."""
    ensure_launched()
    adb("shell", "input", "tap", "540", "713")  # end any leftover wiggle mode
    time.sleep(1)
    adb("shell", "input", "keyevent", "85"); time.sleep(1)
    xml = dump_xml()
    if not ("Create new" in xml and "playlists" in xml):
        if not _tap_node(xml, 'content-desc="Library"'):
            _tap_node(xml, 'text="Library"')
        time.sleep(3)
        adb("shell", "input", "keyevent", "85"); time.sleep(1)
        xml = dump_xml()
        if not _tap_node(xml, 'text="Playlists"'):
            print("FAIL: Playlists entry not found on Library"); sys.exit(1)
        time.sleep(3)
        adb("shell", "input", "keyevent", "85"); time.sleep(1)
        xml = dump_xml()
    before = _playlist_rows(xml)
    print("BEFORE:", [(t, y) for y, x, t in before[:3]])
    if len(before) < 3:
        print("FAIL: fewer than 3 playlist rows (nav blocked?)"); sys.exit(1)
    (y1, x1, t1), (y2, x2, t2), (y3, x3, t3) = before[0], before[1], before[2]
    _drag_row(x1, y1, x3, y3)
    after = _playlist_rows(dump_xml())
    print("AFTER :", [(t, y) for y, x, t in after[:3]])
    moved = [t for y, x, t in after[:2]] != [t1, t2]
    print("ORDER CHANGED:", moved)
    restored = None
    pos = {t: (y, x) for y, x, t in after}
    if moved and t1 in pos and after:
        for _attempt in range(2):
            ya, xa = pos[t1]
            # Aim above the first slot center so the swap threshold is crossed decisively.
            _drag_row(xa, ya, after[0][1], max(after[0][0] - 120, 300))
            rows_now = _playlist_rows(dump_xml())
            restored = [t for y, x, t in rows_now[:2]]
            pos = {t: (y, x) for y, x, t in rows_now}
            if restored == [t1, t2] or t1 not in pos:
                break
        print("RESTORED:", restored)
    if not moved:
        print("FAIL: drag did not reorder (see README traps)"); sys.exit(1)
    print("PASS check-drag (order restored:", restored == [t1, t2], ") ERRORS", error_count())


def cmd_check_downloads(_args):
    # Fresh process: the injection step runs when the screen's data loads, once per process.
    adb("shell", "am", "force-stop", "com.risound.app"); time.sleep(2)
    ensure_launched()
    adb("logcat", "-c")  # so the injection line from THIS open is in the tail below
    cmd_exit_queue([])  # a modal Next-up sheet would block the Library tab
    adb("shell", "input", "keyevent", "85"); time.sleep(1)
    xml = dump_xml()
    if not _tap_node(xml, 'content-desc="Library"'):
        print("FAIL: no Library tab to tap"); sys.exit(1)
    time.sleep(3)
    adb("shell", "input", "keyevent", "85"); time.sleep(1)
    xml = dump_xml()
    if not _tap_node(xml, 'text="Downloads"'):
        print("FAIL: no Downloads row on Library page"); sys.exit(1)
    time.sleep(4)
    adb("shell", "input", "keyevent", "85"); time.sleep(1)
    xml = dump_xml()
    if "Search in downloads" not in xml:
        print("FAIL: Downloads screen not open (no 'Search in downloads')"); sys.exit(1)
    r = adb("logcat", "-d", "-t", "4000")
    hits = [l.split("Downloads screen:")[-1].strip() for l in r.stdout.splitlines()
            if "Downloads screen: added" in l]
    print("SCREEN open; empty-state:", "No downloads yet" in xml,
          "| injection:", hits[-1] if hits else "no log line yet")
    print("PASS check-downloads ERRORS", error_count())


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


def cmd_doctor(_args):
    """Preflight: device, build-tools, java, local inputs. Secrets never printed."""
    import shutil
    fails = 0

    def report(ok, label, detail="", hard=True):
        nonlocal fails
        tag = "PASS" if ok else ("FAIL" if hard else "WARN")
        if not ok and hard:
            fails += 1
        print(f"{tag} {label}" + (f" — {detail}" if detail else ""))

    # adb + device (serial auto-picked, RZCY90T1GZN preferred)
    report(shutil.which("adb") is not None, "adb in PATH")
    try:
        s = serial()
        report(True, "device serial", s)
        r = subprocess.run(["adb", "-s", s, "shell", "getprop", "sys.boot_completed"],
                           capture_output=True, text=True, timeout=10)
        report(r.stdout.strip() == "1", "boot_completed",
               r.stdout.strip() or r.stderr.strip()[:80], hard=False)
        pkgs = adb("shell", "pm", "list", "packages", "com.risound.app").stdout
        report("com.risound.app" in pkgs, "RiSound installed", hard=False)
    except Exception as e:
        report(False, "device serial", str(e)[:120])

    # build-tools from the explicit dir (the mise shim dexdump is broken)
    for tool in ("dexdump", "zipalign", "apksigner", "aapt2"):
        p = os.path.join(BT, tool)
        report(os.path.isfile(p) and os.access(p, os.X_OK), f"build-tools/{tool}", p)

    # java 21 + gradle wrapper + mise
    try:
        report(True, "java 21 (mise)", java21())
    except Exception:
        report(False, "java 21 (mise)", "no java/21* under mise installs")
    report(os.path.isfile(os.path.join(ROOT, "gradlew")), "gradle wrapper")
    report(shutil.which("mise") is not None, "mise in PATH", hard=False)

    # local inputs (contents of keystore.properties are never read here)
    report(os.path.isfile(os.path.join(LOCAL, "secrets/keystore.properties")),
           "keystore.properties exists")
    apk = SC_APK
    report(os.path.isfile(apk), f"merged SC {SOUNDCLOUD_TAG} APK", apk)
    aapt2 = os.path.join(BT, "aapt2")
    if os.path.isfile(aapt2) and os.path.isfile(apk):
        try:
            r = subprocess.run([aapt2, "dump", "badging", apk],
                               capture_output=True, text=True, timeout=60)
            m = re.search(r"versionName='([^']*)'", r.stdout)
            v = m.group(1) if m else "?"
            report(v.startswith(SOUNDCLOUD_RELEASE), "merged APK versionName", v, hard=False)
        except Exception as e:
            report(False, "merged APK versionName", str(e)[:80], hard=False)
    idx = os.path.join(LOCAL, "dexindex/classes.jsonl")
    n = 0
    if os.path.isfile(idx):
        with open(idx, errors="replace") as f:
            for _ in f:
                n += 1
    report(n > 0, "dex index classes.jsonl", f"{n} lines" if n else "missing/empty", hard=False)

    print("DOCTOR", "FAIL" if fails else "OK", f"({fails} hard failures)")
    if fails:
        sys.exit(1)


COMMANDS = {"build": cmd_build, "fast": cmd_fast, "patch": cmd_patch, "sign": cmd_sign,
            "install": cmd_install, "cycle": cmd_cycle, "check-queue": cmd_check_queue,
            "check-pause": cmd_check_pause, "origin-status": cmd_origin_status,
            "exit-queue": cmd_exit_queue, "logcat-errors": cmd_logcat_errors,
            "doctor": cmd_doctor, "check-drag": cmd_check_drag,
            "check-downloads": cmd_check_downloads}

if __name__ == "__main__":
    if len(sys.argv) < 2 or sys.argv[1] not in COMMANDS:
        print("usage: dev.py {" + "|".join(COMMANDS) + "}")
        sys.exit(2)
    COMMANDS[sys.argv[1]](sys.argv[2:])
