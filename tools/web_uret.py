"""Tarayıcı sürümünü üretir: python3 tools/web_uret.py  ->  build/web/index.html  (ffmpeg gerekir)

Bölümleri, sesleri ve gezegenleri res/raw klasöründen alır; böylece iki sürüm hep aynı kalır.
"""
import base64, glob, json, os, subprocess

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RAW = os.path.join(ROOT, "app/src/main/res/raw")
levels = open(os.path.join(RAW, "bolumler.txt"), encoding="utf-8").read()

sounds = {}
for f in sorted(glob.glob(os.path.join(RAW, "*.wav"))):
    mp3 = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", f, "-b:a", "64k", "-f", "mp3", "-"], capture_output=True, check=True).stdout
    sounds[os.path.basename(f)[:-4]] = base64.b64encode(mp3).decode()

page = open(os.path.join(ROOT, "web/kivrim.html"), encoding="utf-8").read()
planets = [base64.b64encode(open(os.path.join(RAW, f"gezegen{i}.webp"), "rb").read()).decode() for i in range(8)]
for mark, value in (("/*BOLUMLER*/''", levels), ("/*SESLER*/{}", sounds), ("/*GEZEGENLER*/[]", planets)):
    assert mark in page, mark
    page = page.replace(mark, json.dumps(value, ensure_ascii=False).replace("\\n", "\\n\\\n") if mark.startswith("/*B") else json.dumps(value))
out = os.path.join(ROOT, "build", "web")
os.makedirs(out, exist_ok=True)
open(os.path.join(out, "index.html"), "w", encoding="utf-8").write(page)
print(len(page) // 1024, "KB")
