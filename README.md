# Campus Parking Reservation System

BİL/CSE343 dönem projesi. JavaFX istemci, TCP soket sunucusu, SQLite veritabanı.

## Çalıştırma

Gerekenler: JDK 17 veya üstü ve Maven. IntelliJ IDEA kullanıyorsanız Maven içinde hazır gelir, JDK'yı da `Project Structure > SDK` bölümünden indirebilir. JavaFX ve SQLite'ı Maven indirir; ilk açılışta internet gerekir.

**IntelliJ IDEA:** `File > Open` ile bu klasörü açın, Maven'ın kütüphaneleri indirmesini bekleyin, sonra sırayla şu sınıfları çalıştırın:

1. `server/ServerMain` (önce sunucu)
2. `client/ClientMain` (istemci). İkinci bir istemci açmak için Run Configuration'da **Allow multiple instances** seçeneğini işaretleyin.

**Terminal:**

```
mvn compile exec:java      # sunucu, port 5050
mvn javafx:run             # istemci, ayrı bir terminalde
mvn test                   # testler, yaklaşık yarım dakika sürer
```

Başka bir bilgisayardan bağlanmak için giriş ekranındaki **Server** alanına sunucunun IP adresini yazın, örneğin `192.168.1.20:5050`. İki bilgisayar aynı ağda olmalı ve güvenlik duvarı 5050 portuna izin vermeli.

| Demo hesabı | Parola | Yetki |
|---|---|---|
| `student` | `student123` | 1 aktif rezervasyon, en çok 8 saat |
| `staff` | `staff123` | 2 aktif rezervasyon, en çok 12 saat |
| `admin` | `admin123` | staff sınırları + yer kapatma, tüm rezervasyonlar |

Veriler çalışma klasöründeki `parking.db` dosyasındadır. Sıfırlamak için sunucuyu durdurup dosyayı silin.

## Sunumda gösterilebilecekler

1. İki istemciyi yan yana açın, birinde yer ayırın: diğerinin haritası kendiliğinden yenilenir.
2. `demo/ConcurrencyDemo` sınıfını çalıştırın: 10 istemci aynı yeri aynı anda ister, yalnızca biri alır.
3. Sunucuyu durdurun: istemci bunu fark edip giriş ekranına döner. Yeniden başlatın: veriler yerindedir.

## Kod nerede?

| Konu | Yer |
|---|---|
| Sınıflar, kalıtım, çok biçimlilik | `common/model` |
| Arayüzler | `Reservable`, `Repository`, `Screen` |
| Soyut sınıflar | `Entity`, `User`, `Vehicle`, `AbstractRepository`, `AbstractScreen` |
| Exception sınıfları, girdi denetimi | `common/exception`, `common/util/Validator` |
| Ağ protokolü | `common/net` |
| Sunucu, thread'ler | `server/ParkingServer`, `server/ClientHandler` |
| İş kuralları ve kilit | `server/ParkingService` |
| Veritabanı | `server/repository` |
| JavaFX ekranları | `client/screen`, `resources/style.css` |

## Sık yapılacak değişiklikler

- Otopark alanları ve yer sayıları: `Database.insertStartingData` (sonra `parking.db` dosyasını silin)
- Süre ve adet sınırları: `Student`, `Staff`, `Admin`
- Renkler: `style.css` dosyasının başı
- Yeni bir işlem eklemek: `RequestType` → `ParkingService` → `ClientHandler.execute` → `ServerConnection` → ilgili ekran

## 6 kişi için iş bölümü önerisi

Sunumda herkes kendi katkısını anlatacağı için parçalar birbirinden ayrı tutuldu.

| Kişi | Bölüm |
|---|---|
| 1 | `common/model`, UML |
| 2 | `server/repository`, veritabanı |
| 3 | `ParkingService`, iş kuralları, eşzamanlılık |
| 4 | `common/net`, `ParkingServer`, `ClientHandler`, `ServerConnection` |
| 5 | Giriş, kayıt ve harita ekranları, `style.css` |
| 6 | Diğer ekranlar, testler, doğrulama ve exception'lar |
