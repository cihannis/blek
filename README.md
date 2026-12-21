# Kıvrım

Bir çizgi çiz, parmağını kaldır: ışık aynı hareketi tekrarlayarak yoluna devam etsin.
Bütün fenerleri yak, dikenlerden uzak dur, duvarlardan sek.

Blek'in "çiz ve bırak" fikrinden esinlenen, Türkçe bir Android oyunu. İsim, görseller, sesler ve
bölümler bu projeye özgüdür. Android 8.0 ve üstünde çalışır; internet dahil hiçbir izin istemez.

## Derleme

- **Android Studio:** Klasörü aç, çalıştır. Komut satırında: `./gradlew assembleDebug`
- **Android Studio olmadan (Debian/Ubuntu):** `./build.sh`, sonuç `build/kivrim.apk`

`tools/debug.keystore` yalnızca deneme imzasıdır. Google Play'e yüklemeden önce kendi gizli
anahtarınla imzalamalısın.

## Yapı

| Dosya | Görevi |
|---|---|
| `Sim.java` | Oyun kuralları (Android'den bağımsız) |
| `Levels.java` | Bölümler; yeni bölüm eklemek için buraya bak |
| `GameView.java` | Çizim, menü, dokunma |
| `Sounds.java` | Ses efektleri |
| `tools/varlik_uret.py` | Sesleri ve simgeyi üretir |

## Test

`./gradlew testDebugUnitTest` kuralları ve uygulamayı test eder, ekran görüntülerini
`app/build/shots` içine yazar. `tools/emulator_test.py` üç bölümü emülatörde oynar;
GitHub Actions bunu her gönderimde yapar.
