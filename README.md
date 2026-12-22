# Kıvrım

Bir çizgi çiz, parmağını kaldır: ışık aynı hareketi tekrarlayarak yoluna devam etsin.
Uyuyan bütün yıldızları uyandır, kara deliklerden uzak dur, uzayın kenarından sek.

Blek'in "çiz ve bırak" fikrinden esinlenen, Türkçe bir Android oyunu. İsim, görseller, sesler ve
bölümler bu projeye özgüdür. Android 8.0 ve üstünde çalışır; internet dahil hiçbir izin istemez.

## Etaplar

Güneş Sistemi'nin sekiz gezegeni, her birinde 50 bölüm (toplam 400). Bir gezegende 25 bölüm bitince
sıradaki açılır. Her etap yeni bir unsur getirir, öncekiler de karışmaya devam eder.

| Etap | Yeni unsur |
|---|---|
| Merkür | Yalnız yıldızlar; 11. bölümden sonra kara delikler |
| Venüs | Işığı sürükleyen rüzgâr |
| Dünya | Işığı yansıtan ay |
| Mars | Hareket eden yıldızlar |
| Jüpiter | Çekim alanları |
| Satürn | Işığı sektiren buz halkaları |
| Uranüs | Solucan delikleri |
| Neptün | Gezgin kara delikler ve önceki unsurların karışımı |

Bölümler `app/src/main/res/raw/bolumler.txt` dosyasındadır. İlk 16 bölüm ve Jüpiter'in beş bölümü elle
hazırlandı (`tools/uretec/elle.txt`), kalanını `tools/uretec/BolumUret.java` üretti: her adayın zorluğunu
rastgele çizimlerin başarı oranıyla, adilliğini titrek elle çizilen ipucunun başarısıyla ölçer.
`SimTest` ikisini de denetler.

    javac -encoding UTF-8 -d build/uret app/src/main/java/com/kivrim/oyun/{Sim,Level,Levels}.java tools/uretec/BolumUret.java
    java -cp build/uret com.kivrim.oyun.BolumUret tools/uretec/elle.txt build/bolumler.txt 20

## Derleme

- **Android Studio:** Klasörü aç, çalıştır. Komut satırında: `./gradlew assembleDebug`
- **Android Studio olmadan (Debian/Ubuntu):** `./build.sh`, sonuç `build/kivrim.apk`

`tools/debug.keystore` yalnızca deneme imzasıdır. Google Play'e yüklemeden önce kendi gizli
anahtarınla imzalamalısın.

## Tarayıcı sürümü

`python3 tools/web_uret.py` oyunu tek sayfa olarak `build/web/index.html` dosyasına yazar. Bölümler ve
sesler Android projesinden alınır. `node tools/web_test.js` bu sürümü dener (Playwright gerekir).

## Yapı

| Dosya | Görevi |
|---|---|
| `Sim.java` | Oyun kuralları (Android'den bağımsız) |
| `Levels.java` | Bölüm dosyasını okur, biçimini anlatır |
| `GameView.java` | Çizim, menü, dokunma |
| `Space.java` | Bulutsu ve galaksi görüntüleri |
| `Sounds.java` | Ses efektleri |
| `web/kivrim.html` | Tarayıcı sürümü (kurallar `Sim.java` ile aynı tutulmalı) |
| `tools/varlik_uret.py` | Sesleri ve simgeyi üretir |
| `tools/gezegen_uret.py` | Gezegen görsellerini üretir |

## Test

`./gradlew testDebugUnitTest` kuralları ve uygulamayı test eder, ekran görüntülerini
`app/build/shots` içine yazar. `tools/emulator_test.py` her gezegenden örnek bölümleri emülatörde oynar;
GitHub Actions bunu her gönderimde yapar.
