# Taş Devri: devam notu

## Proje
- Vintage Story'den ilham alan, kendi adı ve kodla çizilen dokuları olan mobil voxel hayatta kalma oyunu.
- Java + OpenGL ES 3.0, hazır motor ve kütüphane yok.
- Kullanıcıyla Türkçe konuşulur. Bilgisayarı yok; yalnızca telefon (Hiking A43).

## Kullanıcının istekleri
- Aşama aşama ilerlenecek, metal işleme şimdilik yok.
- Optimizasyona önem veriliyor (her sürümde FPS soruluyor).
- Mekanikler Vintage Story'ye benzesin; yontma ve çömlek menüden değil, yerde yapılsın.
- Zaman paneli ve hile menüsü şimdilik kalsın; kaldırmadan önce kullanıcıya sorulur.
- Meşale yapım yöntemi (ateşte 3 çubuk) ileride değişebilir.

## Çalışma düzeni
- `main`'e push → GitHub Actions APK derler ve Releases'e koyar (`.github/workflows/apk.yml`).
  Sürüm etiketi çalışma numarasıdır. Kod dışı commit'lerde `[skip ci]` kullanılır.
- Push sonrası: `gh api 'repos/Vialomni/Project/actions/runs?per_page=1'` ile derleme doğrulanır,
  kullanıcıya release bağlantısı verilir (`gh release` GraphQL kullandığı için çalışmaz).
- Yerelde Android SDK yok. `core/` saf Java'dır; `javac` ile küçük test sınıfları yazılıp denenir.
  GL ve ekran kodu yalnızca CI'da derlenir, telefonda kullanıcı dener.
- `app/debug.keystore` değişmemeli, yoksa yeni sürüm eskisinin üstüne kurulamaz.

## Kayıt ve kimlikler (dikkat)
- Kayıt biçimi sürüm 7 (`SaveData`). Eski kayıtlar okunabilmeli.
- Eşya kimlikleri blokların hemen ardından gelir (`Items.STICK = Blocks.COUNT`). Yeni blok eklemek
  tüm eşya kimliklerini kaydırır: kayıt sürümünü artır ve `SaveData.readStacks`'e göç satırı ekle.
  Ek doku katmanları (`Blocks.TEX_*`) da blok sayısının ardına taşınmalı.

## Kod haritası (`app/src/main/java/com/vialomni/voxel`)
- `Renderer`: oyun döngüsü ve etkileşimler. `World`: chunk yükleme, mesh, çizim. `Boxes`: hayvan,
  yontma ve kil için düz renkli kutular. `Hud`: dokunmatik kontroller. `InventoryView`: envanter,
  sandık, çömlek, birleştirme. `CheatView`, `TimePanel`: geçici test araçları.
- `core/`: `Blocks`, `Items`, `Rules`, `Recipes`, `Textures`, `WorldGen`, `Mesher`, `Light`,
  `Player`, `Vitals`, `DayCycle`, `Work` (yontma/kil), `Animal`, `SaveData`.

## Oyunda olanlar (v9)
- 16x16x16 chunk, greedy meshing, AO, frustum ve mağara elemesi.
- 48 gerçek dakikalık gece-gündüz, güneş ve ay.
- Can/tokluk 20, düşme ve boğulma hasarı; ölünce eşyalar kalır.
- Aletler, 9 slot hotbar, sepet çantaları, lif/ip, ot sandık, meyveli çalı.
- Kamp ateşi (4 kuru ot + 3 çubuk), ateş çubuğu (3 çubuk), meşale, blok ışığı.
- Yerde yontma (taş elde, "Yont") ve çömlek (4 kil, "Çömlek"); parçalara ekranda dokunulur.
  Ham çömlek + 4 kuru ot + 4 çubuk + 2 odun, ateşlenir, 12 dk sonra 8 slotluk çömlek.
- Tavşan ve domuz (kayda yazılmaz), KIR ile av, et kamp ateşinde pişer.

## Bilinen eksikler
- Güneş ışığı yok: mağaralar gündüz dışarısı kadar aydınlık.
- Kamp ateşi yakıt tüketmez ve yakmaz. Çömlek için çukur gerekmez.

## Performans geçmişi
- v8'e kadar kullanıcı onayı var; son bildirilen FPS (v6) 57-60, çoğunlukla 60.

## Sırada
- v9 telefonda henüz denenmedi: parçaya dokunma isabeti, hayvanların görünüşü ve FPS
  için geri bildirim beklenecek.
- Sonraki aşama adayları: karanlık mağaralar, tarım, ocak/yemek, daha çok çömlek kabı.
