#!/usr/bin/env python3
"""Persistent dex+resource index of the SoundCloud merged APK.

Build:  python3 tools/dev/dex_index.py build
Query:  python3 tools/dev/dex_index.py query <substring>   # classes/methods
        python3 tools/dev/dex_index.py strings <substring> # dex string literals
        python3 tools/dev/dex_index.py res <substring>     # resource names/values
        python3 tools/dev/dex_index.py shape <type-sig>    # classes with method type, any name
        python3 tools/dev/dex_index.py similar <descriptor> # rename candidates by method-shape overlap

Outputs (all under git-ignored local/dexindex/):
  dex/            unpacked classes*.dex
  *.dis           dexdump disassembly (large; stream-parsed, never loaded whole)
  classes.jsonl   {dex, class, super, methods:[{name,type}]}
  strings.jsonl   {dex, string}  (printable ASCII runs >= 4 from dex bytes)
  resources.jsonl {name, value}  (aapt2 dump resources)

dexdump comes from the explicit build-tools dir (the mise shim is broken).
"""
import glob
import json
import os
import re
import subprocess
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
LOCAL = os.path.join(ROOT, "local")
IDX = os.path.join(LOCAL, "dexindex")
BT = os.path.expanduser("~/.local/share/mise/installs/android-sdk/24.0/build-tools/36.0.0")


def soundcloud_apk():
    """The merged SoundCloud APK; its path and target version are derived once in dev.py."""
    if HERE not in sys.path:
        sys.path.insert(0, HERE)
    import dev
    return dev.SC_APK

CLASS_RE = re.compile(r"^\s*Class descriptor\s+:\s*'([^']+)'")
SUPER_RE = re.compile(r"^\s*Superclass\s+:\s*'([^']*)'")
NAME_RE = re.compile(r"^\s+name\s+: '([^']*)'")
TYPE_RE = re.compile(r"^\s+type\s+: '([^']*)'")
RES_RE = re.compile(r"resource 0x[0-9a-f]+ (\w+)/(\S+)")
VAL_RE = re.compile(r"value=\(([^)]*)\)\s*(.*)")
STR_RE = re.compile(rb"[\x20-\x7e]{4,}")


def build():
    apk = soundcloud_apk()
    if not os.path.isfile(apk):
        raise SystemExit("merged SoundCloud APK not found: " + apk)
    os.makedirs(os.path.join(IDX, "dex"), exist_ok=True)
    with zipfile.ZipFile(apk) as z:
        dexes = [n for n in z.namelist() if re.fullmatch(r"classes\d*\.dex", n)]
        for n in dexes:
            z.extract(n, os.path.join(IDX, "dex"))
    print("dex files:", sorted(os.path.basename(d) for d in dexes))

    classes_path = os.path.join(IDX, "classes.jsonl")
    with open(classes_path, "w") as out:
        for dex in sorted(glob.glob(os.path.join(IDX, "dex", "classes*.dex"))):
            dis = os.path.join(IDX, os.path.basename(dex) + ".dis")
            if not os.path.exists(dis):
                print("dexdump", os.path.basename(dex), "...")
                with open(dis, "w") as lf:
                    subprocess.run([f"{BT}/dexdump", "-d", dex], stdout=lf, check=True)
            cur = None
            pending_name = None
            in_methods = False

            def flush():
                nonlocal cur
                if cur:
                    out.write(json.dumps(cur) + "\n")
                cur = None

            with open(dis, errors="replace") as f:
                for line in f:
                    m = CLASS_RE.match(line)
                    if m:
                        flush()
                        cur = {"dex": os.path.basename(dex), "class": m.group(1),
                               "super": "", "methods": []}
                        pending_name = None
                        continue
                    if cur is None:
                        continue
                    m = SUPER_RE.match(line)
                    if m:
                        cur["super"] = m.group(1)
                        continue
                    stripped = line.lstrip()
                    if stripped.startswith("Direct methods") or stripped.startswith("Virtual methods"):
                        in_methods = True
                        continue
                    if stripped.startswith("Static fields") or stripped.startswith("Instance fields"):
                        in_methods = False
                        continue
                    m = NAME_RE.match(line)
                    if m:
                        if in_methods:
                            pending_name = m.group(1)
                        continue
                    m = TYPE_RE.match(line)
                    if m and pending_name is not None and in_methods:
                        cur["methods"].append({"name": pending_name, "type": m.group(1)})
                        pending_name = None
            flush()
            print("parsed", os.path.basename(dis))
    print("classes.jsonl done")

    strings_path = os.path.join(IDX, "strings.jsonl")
    with open(strings_path, "w") as out:
        for dex in sorted(glob.glob(os.path.join(IDX, "dex", "classes*.dex"))):
            seen = set()
            with open(dex, "rb") as f:
                data = f.read()
            for m in STR_RE.finditer(data):
                s = m.group().decode("ascii", "replace")
                if s not in seen:
                    seen.add(s)
                    out.write(json.dumps({"dex": os.path.basename(dex), "string": s}) + "\n")
            print("strings", os.path.basename(dex), len(seen))
    print("strings.jsonl done")

    res_path = os.path.join(IDX, "resources.jsonl")
    r = subprocess.run([f"{BT}/aapt2", "dump", "resources", apk],
                       capture_output=True, text=True)
    cur_name = None
    pending = ""
    with open(res_path, "w") as out:
        def emit():
            if cur_name:
                out.write(json.dumps({"name": cur_name, "value": pending}) + "\n")
        for line in r.stdout.splitlines():
            m = RES_RE.search(line)
            if m:
                emit()
                cur_name = f"{m.group(1)}/{m.group(2)}"
                pending = ""
                continue
            if cur_name and not pending:
                mv = VAL_RE.search(line)
                if mv:
                    pending = (mv.group(1) + " " + mv.group(2)).strip()
                else:
                    s = line.strip()
                    if s.startswith("(") and ") " in s:
                        pending = s.split(") ", 1)[1].strip()
        emit()
    print("resources.jsonl done, aapt2 exit", r.returncode)


def query_shape(sig_type, limit=50):
    """Classes containing a method with exactly this type signature, any name.
    Rename-assist: a renamed method keeps its type; find its new home."""
    n = 0
    with open(os.path.join(IDX, "classes.jsonl")) as f:
        for line in f:
            e = json.loads(line)
            hits = sorted({m["name"] for m in e["methods"] if m["type"] == sig_type})
            if hits:
                print(e["class"], "->", ", ".join(hits))
                n += 1
                if n >= limit:
                    print("... truncated at", limit)
                    break
    print("matches:", n)


def query_similar(descriptor, limit=15):
    """Rename candidates for a class: Jaccard overlap of method type multisets
    (+0.05 when superclass matches), name-agnostic. Two streaming passes."""
    from collections import Counter
    path = os.path.join(IDX, "classes.jsonl")
    target = None
    with open(path) as f:
        for line in f:
            e = json.loads(line)
            if e["class"] == descriptor:
                target = e
                break
    if target is None:
        print("class not in index:", descriptor)
        return
    tt = Counter(m["type"] for m in target["methods"])
    scored = []
    with open(path) as f:
        for line in f:
            e = json.loads(line)
            if e["class"] == descriptor:
                continue
            ct = Counter(m["type"] for m in e["methods"])
            inter = sum((tt & ct).values())
            if not inter:
                continue
            union = sum((tt | ct).values())
            score = inter / union if union else 0.0
            if target["super"] and e["super"] == target["super"]:
                score += 0.05
            scored.append((round(score, 4), inter, e["class"], e["super"]))
    scored.sort(reverse=True)
    print("target:", descriptor, "super:", target["super"] or "-",
          "methods:", len(target["methods"]))
    for score, inter, cls, sup in scored[:limit]:
        print(f"{score:.3f} shared={inter} {cls} -> {sup or '-'}")
    print("candidates:", min(limit, len(scored)), "of", len(scored))


def query_classes(substr, limit=200):
    n = 0
    with open(os.path.join(IDX, "classes.jsonl")) as f:
        for line in f:
            e = json.loads(line)
            hit = substr in e["class"]
            ms = [m for m in e["methods"] if substr in m["name"]] if not hit else []
            if hit or ms:
                sig = e["class"] + (" -> " + e["super"] if e["super"] else "")
                if ms:
                    sig += "  [" + ", ".join(f"{m['name']}{m['type']}" for m in ms[:8]) + "]"
                print(sig)
                n += 1
                if n >= limit:
                    print("... truncated at", limit)
                    break
    print("matches:", n)


def query_jsonl(fname, key, substr, limit=200):
    n = 0
    with open(os.path.join(IDX, fname)) as f:
        for line in f:
            e = json.loads(line)
            if substr in e.get(key, ""):
                print(e)
                n += 1
                if n >= limit:
                    print("... truncated at", limit)
                    break
    print("matches:", n)


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(2)
    cmd = sys.argv[1]
    if cmd == "build":
        build()
    elif cmd == "query" and len(sys.argv) > 2:
        query_classes(sys.argv[2])
    elif cmd == "strings" and len(sys.argv) > 2:
        query_jsonl("strings.jsonl", "string", sys.argv[2])
    elif cmd == "res" and len(sys.argv) > 2:
        query_jsonl("resources.jsonl", "name", sys.argv[2])
    elif cmd == "shape" and len(sys.argv) > 2:
        query_shape(sys.argv[2])
    elif cmd == "similar" and len(sys.argv) > 2:
        query_similar(sys.argv[2])
    else:
        print(__doc__)
        sys.exit(2)
