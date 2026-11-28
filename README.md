# Akıllı Çevirmen (Türkçe ⇄ Bulgarca)

Bas-konuş çeviri uygulaması. Beyaz ekran, ortada gri S kıvrımı, iki yuvarlak bayrak butonu.

- **Türk bayrağına basılı tut → Türkçe konuş → bırak:** konuşma Bulgarcaya çevrilir ve sesli okunur.
- **Bulgar bayrağına basılı tut → Bulgarca konuş → bırak:** Türkçeye çevrilir ve sesli okunur.
- Çeviri ve seslendirme sürerken S kıvrımı nefes alıp verir gibi kalınlaşıp incelir; konuşma bitince durur.
- Her iki tarafta küçük gri yazıyla söylenen ve çevrilen metin de görünür.
- Sağ alttaki dişli → Ayarlar: OpenAI API anahtarını yapıştırma alanı, geri butonu.

## APK'yı almak (GitHub derler, Android SDK kurmanız gerekmez)

1. github.com'da yeni, boş bir repo oluşturun (ör. `akilli-cevirmen`).
2. Bu klasörü repoya gönderin (gizli `.github` klasörü dahil):
   ```
   cd AkilliCevirmen
   git init -b main
   git add .
   git commit -m "ilk sürüm"
   git remote add origin https://github.com/KULLANICI_ADI/akilli-cevirmen.git
   git push -u origin main
   ```
3. Gönderim bitince derleme kendiliğinden başlar (*Actions* sekmesi, ~4–6 dk).
4. Repo sayfasında sağdaki **Releases › son-surum** bölümünden `AkilliCevirmen.apk` dosyasına telefondan dokunun, indirin ve kurun.
   Telefon "bilinmeyen kaynaklardan yükleme" izni isterse verin.

Her yeni yüklemede APK yeniden derlenir; aynı imza anahtarı kullanıldığı için eski sürümün üzerine güncelleme olarak kurulur.

## Android Studio ile

Klasörü Android Studio'da açın › *Build › Build APK(s)*.

## İlk kullanım

1. Uygulamayı açın, sağ alttaki dişliye dokunun.
2. OpenAI API anahtarınızı **Yapıştır** ile ekleyin, **Test et** ile doğrulayın, **Kaydet**.
3. İlk konuşmada mikrofon izni isteyecektir.

## Teknik

- Dil: Java, ek kütüphane yok. minSdk 26 (Android 8.0+).
- Ses → metin: `gpt-transcribe` · Çeviri: `gpt-6-luna` · Seslendirme: `gpt-audio-1.5` (ses: `marin`).
- OpenAI sesi kullanılamazsa telefonun kendi seslendirme motoruna geçer. Ayarlardan doğrudan "Telefonun kendi sesi" de seçilebilir.
- Model adları Ayarlar › Gelişmiş bölümünden değiştirilebilir (OpenAI model adlarını değiştirdiğinde uygulamayı yeniden derlemek gerekmez).
- API anahtarı yalnızca telefonda (uygulamanın özel ayar dosyasında) saklanır.
- `app/signing/cevirmen.jks` kişisel kullanım içindir. Play Store'a yüklenecekse yeni bir anahtar oluşturun.
