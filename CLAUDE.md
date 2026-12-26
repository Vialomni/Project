# Taş Devri: devam notu

## Proje
- Vintage Story'den ilham alan, kendi adı ve kodla çizilen dokuları olan mobil voxel hayatta kalma oyunu.
- Java + OpenGL ES 3.0, hazır motor ve kütüphane yok.
- Kullanıcıyla Türkçe konuşulur. Bilgisayarı yok; yalnızca telefon (Hiking A43).

## Derleme
- `main`'e push → GitHub Actions APK derler ve Releases'e koyar (`.github/workflows/apk.yml`).
- Yerelde Android SDK yok. `core/` saf Java'dır, `javac` ile denenebilir.
- `app/debug.keystore` değişmemeli, yoksa yeni sürüm eskisinin üstüne kurulamaz.
- Kayıt biçimi sürüm 4 (`SaveData`, v4'te oyun zamanı eklendi). Eşya kimlikleri değişirse göç kodu yazılmalı.

## Durum (v5)
- 16x16x16 chunk, greedy meshing, AO, frustum ve mağara elemesi.
- Yürüme, kırma/koyma, kayıt. Yerde taş ve çakmaktaşı, 8x8 yontma, aletler.
- 9 slot hotbar, sepet çantaları, lif/ip, birleştirme, ot sandık.
- v3'te 60 FPS (en düşük 58) doğrulandı. v5 telefonda sorunsuz (kullanıcı onayı).

## Kullanıcının istekleri
- Aşama aşama ilerlenecek, metal işleme şimdilik yok.
- Optimizasyona önem veriliyor.

## v6: gece-gündüz
- 48 gerçek dakikalık gün (`core/DayCycle`), güneş, ay, gökyüzü ve ışık renkleri.
- `TimePanel.java` GEÇİCİ test paneli: kullanıcı yalnızca bu sürüm için istedi. Onaydan sonra
  dosyayı, `Hud` içindeki bağlantıları ve `Renderer.timeSpeed`'i sil.

## Sırada
- Kullanıcının v6 geri bildirimi, ardından zaman panelini kaldırmak.
- Sonraki aşama adayları: açlık/can, kil şekillendirme, ocak, tarım, hayvanlar.
