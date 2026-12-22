"""Tarayıcı sürümünü üretir: python3 tools/web_uret.py  ->  build/web/index.html  (ffmpeg gerekir)

Bölümleri Levels.java'dan, sesleri res/raw'dan alır; böylece iki sürüm hep aynı kalır.
"""
import base64, glob, json, os, re, subprocess

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
src = open(os.path.join(ROOT, "app/src/main/java/com/kivrim/oyun/Levels.java"), encoding="utf-8").read()
nums = lambda s: [int(v) for v in s.split(",")] if s.strip() else []
groups = lambda s: [nums(g) for g in re.findall(r"\{([^{}]+)\}", s)]
levels = [dict(name=n, tip=t, stars=groups(a), holes=groups(b), solution=nums(c)) for n, t, a, b, c in re.findall(
    r'new Level\("([^"]*)", "([^"]*)",\s*new float\[\]\[\] \{(.*?)\},\n\s*new float\[\]\[\] \{(.*?)\},\n\s*new float\[\] \{([^}]*)\}', src)]
assert len(levels) == src.count("new Level("), len(levels)

sounds = {}
for f in sorted(glob.glob(os.path.join(ROOT, "app/src/main/res/raw/*.wav"))):
    mp3 = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", f, "-b:a", "64k", "-f", "mp3", "-"], capture_output=True, check=True).stdout
    sounds[os.path.basename(f)[:-4]] = base64.b64encode(mp3).decode()

page = open(os.path.join(ROOT, "web/kivrim.html"), encoding="utf-8").read()
rows = "[\n" + ",\n".join("  " + json.dumps(l, ensure_ascii=False) for l in levels) + "\n]"
page = page.replace("/*BOLUMLER*/[]", rows).replace("/*SESLER*/{}", json.dumps(sounds))
out = os.path.join(ROOT, "build", "web")
os.makedirs(out, exist_ok=True)
open(os.path.join(out, "index.html"), "w", encoding="utf-8").write(page)
print(len(levels), "bölüm,", len(page) // 1024, "KB")
