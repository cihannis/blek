"""APK'leri bağlı emülatöre (1080x1920, çentiksiz) kurar ve her gezegenin 1., 2. ve 50. bölümünü dokunarak oynar.

Kullanım: python3 tools/emulator_test.py a.apk [b.apk ...]
"""
import os, re, subprocess, sys, time

PKG = "com.kivrim.oyun"
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
OUT = os.path.join(ROOT, "build", "emulator")
PREFS = f"/data/data/{PKG}/shared_prefs/kivrim.xml"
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


def completed(stage):
    x = adb("shell", "cat", PREFS, check=False)
    m = re.search(rf'"etap{stage}" value="(\d+)"', x)
    return int(m.group(1)) if m else 0


def jump(stage, done):
    """Kaydı değiştirip uygulamayı yeniden açar: büyük düğme istenen bölümü açar."""
    adb("shell", "am", "force-stop", PKG)
    rows = "".join(f'<int name="etap{i}" value="{50 if i < stage else done}" />' for i in range(stage + 1))
    xml = f'<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map>{rows}<int name="son" value="{stage}" /></map>'
    # Var olan dosyanın içine yazılır ki sahibi ve güvenlik etiketi değişmesin.
    adb("shell", f"echo '{xml}' > {PREFS}")
    adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")
    time.sleep(5)


def solutions():
    out = [[] for _ in range(8)]
    for row in open(os.path.join(ROOT, "app/src/main/res/raw/bolumler.txt"), encoding="utf-8"):
        if row.startswith("#"):
            continue
        f = row.split("|")
        v = [float(t) for t in f[7].split(",")]
        out[int(f[0])].append([(round(x * SCALE + OFF_X), round(y * SCALE + OFF_Y)) for x, y in zip(v[::2], v[1::2])])
    return out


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
    levels = solutions()
    assert [len(x) for x in levels] == [50] * 8
    for stage in range(8):
        for n in (1, 2, 50):
            if n == 50 or n == 1 and stage:
                jump(stage, n - 1)
            if n != 2:
                adb("shell", "input tap 540 668")
            time.sleep(2)
            name = f"{tag}-{stage + 1}-{n}"
            shot(name)
            draw(levels[stage][n - 1])
            shot(name + "-ucus")
            end = time.time() + 60
            while completed(stage) < n and time.time() < end:
                time.sleep(1)
            assert completed(stage) == n, f"{name} bitmedi"
            time.sleep(6)
            shot(name + "-son")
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
        print(f"::notice::{os.path.basename(path)}: sekiz gezegenin örnek bölümleri emülatörde tamamlandı")
    except Exception as e:
        shot(f"apk{i}-hata")
        print("::error::" + str(e).replace("\n", "%0A")[:3000])
        sys.exit(1)
