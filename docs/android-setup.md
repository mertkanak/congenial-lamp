# Android cihazdan trafik yakalama

Emulator için bu sayfaya gerek yok: MyProxy'de **HTTPS & Android** ekranını açıp **Connect** de.

Bu adımlar MyProxy ile bir Android cihazın HTTP ve HTTPS trafiğini görmek içindir. Cihaz ile bilgisayar aynı Wi-Fi ağında olmalı.

## 1. Proxy'yi LAN'a aç

MyProxy yalnızca bu bilgisayardan gelen bağlantıları kabul eder. Fiziksel telefon için önce MyProxy'yi kapat, proxy'yi aşağıdaki komutla başlat, sonra MyProxy'yi aç; çalışan proxy'ye bağlanır. Aynı ağdaki herkes bu proxy'yi kullanabilir, bu yüzden yalnızca güvendiğin ağda çalıştır ve işin bitince durdur:

```bash
mitmdump -s bridge/bridge.py --listen-host 0.0.0.0 --listen-port 8080 --set block_global=false
```

Bilgisayarın yerel IP adresini öğren. macOS'ta `ipconfig getifaddr en0`, Windows'ta `ipconfig` kullan. Örnek adres: `192.168.1.20`.

## 2. Wi-Fi proxy ayarı

Android cihazda bağlı olduğun Wi-Fi ağını aç, proxy ayarını **Manual** yap:

- Proxy hostname: bilgisayarın IP adresi, örneğin `192.168.1.20`
- Proxy port: `8080`

Kaydet. Tarayıcıda `http://example.com` açıldığında istek MyProxy listesinde görünmeli. HTTP için sertifika gerekmez.

## 3. mitm.it üzerinden CA indir

HTTPS trafiği görmek için cihazın mitmproxy CA sertifikasına güvenmesi gerekir.

1. Proxy açıkken cihazın tarayıcısında [http://mitm.it](http://mitm.it) adresini aç.
2. **Android** sertifikasını indir.
3. İndirilen dosya genellikle `mitmproxy-ca-cert.cer` olur.

Sertifikayı bilgisayardaki `~/.mitmproxy` klasöründen de kopyalayabilirsin. Bu klasördeki private key dosyasını cihaza veya repoya koyma.

## 4. User CA kurulumu

Android sürümüne göre menü adı değişir. Genel yol:

1. **Settings → Security → Encryption & credentials → Install a certificate → CA certificate**
2. İndirdiğin mitmproxy sertifikasını seç.
3. Uyarıyı onayla.

Android 7 ve sonrasında uygulamalar, debug yapılandırması yoksa user CA'ya varsayılan olarak güvenmez. Tarayıcı sistem ayarına göre güvenir; kendi uygulaman ayrıca yapılandırma ister.

## 5. Yalnızca debug build için network security config

User CA'ya güveni debug build ile sınırla. Release build bu override'ı kullanmaz.

`app/src/debug/res/xml/network_security_config.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <debug-overrides>
        <trust-anchors>
            <certificates src="user" />
            <certificates src="system" />
        </trust-anchors>
    </debug-overrides>
</network-security-config>
```

Debug manifest veya debug kaynak birleşiminde application etiketine ekle:

```xml
<application
    android:networkSecurityConfig="@xml/network_security_config">
</application>
```

`debug-overrides` yalnızca `android:debuggable="true"` olan build'lerde uygulanır. Bu yüzden dosyayı `src/debug` altında tutmak, release uygulamanın user CA'ya güvenmesini engeller.

## 6. Certificate pinning neden çalışmaz

Certificate pinning, uygulamanın sunucu sertifikasını veya public key'i önceden bildiği bir değerle karşılaştırmasıdır. mitmproxy araya girdiğinde cihaza kendi ürettiği sertifikayı gösterir. Bu sertifika pin ile eşleşmez, uygulama bağlantıyı keser.

Bu durumda trafik MyProxy'de görünmez veya uygulama ağ hatası verir. Pinning'i kapatmak bu aracın v0.1 kapsamı dışındadır ve yalnızca sahibi olduğun debug build'de, uygulamanın kendi pinning kodunu debug için devre dışı bırakarak yapılabilir.

## Kontrol

Proxy'yi kapattıktan sonra Wi-Fi proxy ayarını **None** yap. Aksi halde cihaz, bilgisayar kapalıyken ağa çıkamaz.
