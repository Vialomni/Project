# Taş Devri: devam notu

## Proje
- Vintage Story'den ilham alan, kendi adı ve kodla çizilen dokuları olan mobil voxel hayatta kalma oyunu.
- Java + OpenGL ES 3.0, hazır motor ve kütüphane yok.
- Kullanıcıyla Türkçe konuşulur. Bilgisayarı yok; yalnızca telefon (Hiking A43).

## Derleme
- `main`'e push → GitHub Actions APK derler ve Releases'e koyar (`.github/workflows/apk.yml`).
- Yerelde Android SDK yok. `core/` saf Java'dır, `javac` ile denenebilir.
- `app/debug.keystore` değişmemeli, yoksa yeni sürüm eskisinin üstüne kurulamaz.
- Kayıt biçimi sürüm 3 (`SaveData`). Eşya kimlikleri değişirse göç kodu yazılmalı.

## Durum (v5)
- 16x16x16 chunk, greedy meshing, AO, frustum ve mağara elemesi.
- Yürüme, kırma/koyma, kayıt. Yerde taş ve çakmaktaşı, 8x8 yontma, aletler.
- 9 slot hotbar, sepet çantaları, lif/ip, birleştirme, ot sandık.
- v3'te 60 FPS (en düşük 58) doğrulandı. v4 ve v5 için kullanıcı geri bildirimi henüz yok.

## Kullanıcının istekleri
- Aşama aşama ilerlenecek, metal işleme şimdilik yok.
- Optimizasyona önem veriliyor.

## Sırada
- v5 envanter ekranının telefonda kontrolü (ekran görüntüsü istendi).
- Sonraki aşama henüz seçilmedi. İlk plandaki adaylar: açlık/can, gece-gündüz, kil şekillendirme, ocak, tarım, hayvanlar.
