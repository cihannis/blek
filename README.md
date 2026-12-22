# Kıvrım

Bir çizgi çiz, parmağını kaldır: ışık aynı hareketi tekrarlayarak yoluna devam etsin.
Uyuyan bütün yıldızları uyandır, kara deliklerden uzak dur, uzayın kenarından sek.

Blek'in "çiz ve bırak" fikrinden esinlenen, Türkçe bir Android oyunu. İsim, görseller, sesler ve
bölümler bu projeye özgüdür. Android 8.0 ve üstünde çalışır; internet dahil hiçbir izin istemez.

## Bölümler

30 bölüm vardır. İlk 10 bölümde engel yoktur, kara delikler 11., çekim alanları (ışığın yolunu büker)
21. bölümde başlar. İpucu düğmesi üç başarısız denemeden sonra çıkar.

Bölümler `tools/uretec/BolumUret.java` ile tasarlandı: her biri bir çizim fikrine dayanır, düz çizgiyle
kolayca geçilemez ve kara delikler en kolay kestirmeleri kapatacak yerlere konur. `SimTest` zorluğun
arttığını, deliklerin işe yaradığını ve ipucunun titrek elle de çizilebildiğini denetler.

## Derleme

- **Android Studio:** Klasörü aç, çalıştır. Komut satırında: `./gradlew assembleDebug`
- **Android Studio olmadan (Debian/Ubuntu):** `./build.sh`, sonuç `build/kivrim.apk`

`tools/debug.keystore` yalnızca deneme imzasıdır. Google Play'e yüklemeden önce kendi gizli
anahtarınla imzalamalısın.

## Tarayıcı sürümü

`python3 tools/web_uret.py` oyunu tek sayfa olarak `build/web/index.html` dosyasına yazar. Bölümler ve
sesler Android projesinden alınır. `node tools/web_test.js` bu sürümü baştan sona oynar (Playwright gerekir).

## Yapı

| Dosya | Görevi |
|---|---|
| `Sim.java` | Oyun kuralları (Android'den bağımsız) |
| `Levels.java` | Bölümler; yeni bölüm eklemek için buraya bak |
| `GameView.java` | Çizim, menü, dokunma |
| `Space.java` | Bulutsu ve galaksi görüntüleri |
| `Sounds.java` | Ses efektleri |
| `web/kivrim.html` | Tarayıcı sürümü (kurallar `Sim.java` ile aynı tutulmalı) |
| `tools/varlik_uret.py` | Sesleri ve simgeyi üretir |

## Test

`./gradlew testDebugUnitTest` kuralları ve uygulamayı test eder, ekran görüntülerini
`app/build/shots` içine yazar. `tools/emulator_test.py` bütün bölümleri emülatörde oynar;
GitHub Actions bunu her gönderimde yapar.
