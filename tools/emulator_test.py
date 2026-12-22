"""APK'leri bağlı emülatöre (1080x1920, çentiksiz) kurar ve bütün bölümleri dokunarak oynar.

Kullanım: python3 tools/emulator_test.py a.apk [b.apk ...]
"""
import os, re, subprocess, sys, time

PKG = "com.kivrim.oyun"
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
OUT = os.path.join(ROOT, "build", "emulator")
COUNT = 21
SCALE = 1920 / 2000  # alan ekran boyuna sığar
OFF_X, OFF_Y = (1080 - 1000 * SCALE) / 2, 0


def adb(*a, check=True, binary=False):
    r = subprocess.run(("adb",) + a, capture_output=True, timeout=180)
    if check and r.returncode:
        raise RuntimeError(f"adb {a}: {r.stdout[-500:]} {r.stderr[-500:]}")
    return r.stdout if binary else r.stdout.decode(errors="replace")


def shot(name):
    with open(os.path.join(OUT, name + ".png"), "wb") as f:
        f.write(adb("exec-out", "screencap", "-p", binary=True))


def completed():
    x = adb("shell", "cat", f"/data/data/{PKG}/shared_prefs/kivrim.xml", check=False)
    m = re.search(r'tamamlanan2" value="(\d+)"', x)
    return int(m.group(1)) if m else 0


def solutions():
    src = open(os.path.join(ROOT, "app/src/main/java/com/kivrim/oyun/Levels.java"), encoding="utf-8").read()
    for m in re.findall(r"new float\[\] \{([^{}]+)\}\)", src):
        v = [float(t) for t in m.split(",")]
        yield [(round(x * SCALE + OFF_X), round(y * SCALE + OFF_Y)) for x, y in zip(v[::2], v[1::2])]


def draw(points):
    cmds = [f"input motionevent {'MOVE' if i else 'DOWN'} {x} {y}" for i, (x, y) in enumerate(points)]
    adb("shell", ";".join(cmds + ["input motionevent UP %d %d" % points[-1]]))


def play(apk, tag):
    adb("uninstall", PKG, check=False)
    print(tag, adb("install", apk).strip())
    adb("logcat", "-c")
    print(adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity"))
    time.sleep(8)
    shot(tag + "-menu")
    adb("shell", "input tap 540 793")
    levels = list(solutions())
    assert len(levels) == COUNT, len(levels)
    for n, pts in enumerate(levels, 1):
        time.sleep(2)
        shot(f"{tag}-bolum{n}")
        draw(pts)
        shot(f"{tag}-bolum{n}-ucus")
        end = time.time() + 60
        while completed() < n and time.time() < end:
            time.sleep(1)
        time.sleep(6)
        shot(f"{tag}-bolum{n}-son")
        assert completed() == n, f"{tag}: bölüm {n} bitmedi"
        adb("shell", "input tap 540 1148")
    time.sleep(3)
    shot(tag + "-bitti")
    pid = adb("shell", "pidof", PKG).strip()
    log = adb("logcat", "-d")
    assert pid and "FATAL EXCEPTION" not in log, "çökme:\n" + log[-3000:]
    print(adb("shell", "dumpsys", "gfxinfo", PKG)[:1500])


os.makedirs(OUT, exist_ok=True)
adb("root")
adb("wait-for-device")
adb("shell", "settings put secure immersive_mode_confirmations confirmed")
for i, path in enumerate(sys.argv[1:], 1):
    try:
        play(path, f"apk{i}")
        print(f"::notice::{os.path.basename(path)}: bütün bölümler emülatörde tamamlandı")
    except Exception as e:
        shot(f"apk{i}-hata")
        print("::error::" + str(e).replace("\n", "%0A")[:3000])
        sys.exit(1)
