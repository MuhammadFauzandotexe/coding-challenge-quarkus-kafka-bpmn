# Coding Challenge: Quarkus Kafka BPMN Demo

## Soal 1 — Simple Kafka Processor

Service sederhana untuk memproses pembayaran premi menggunakan **Apache Kafka** dan **Quarkus**.

### Skema Alur Singkat

```
Kafka Input Topic (ifglife.premi.payments)
         │
         ▼
  Quarkus Payment Processor
     ├── Validasi & Masking
     ├── Hitung Fee
     ├── Simpan ke DB H2 [Log Transaksi]
     └── Kirim ke Topic Output
         ▼
Kafka Output Topic (ifglife.processed.payments)
```

### Konfigurasi Topik

| Jenis  | Nama Topic                 |
| ------ | -------------------------- |
| Input  | ifglife.premi.payments     |
| Output | ifglife.processed.payments |

### Fitur Utama

1. **Validasi Payload**
   Memastikan struktur data sesuai skema dasar sebelum diproses.

2. **PII Masking**
   Field `userId` diubah menjadi hash **SHA-256** untuk keamanan data.

3. **Fee Calculation**
   Menghitung biaya administrasi sebesar **2%** dari jumlah pembayaran dan menghasilkan nilai bersih (*net amount*).

4. **Idempotency**
   Mencegah pemrosesan ulang event jika `eventId` sudah pernah diproses.

5. **Audit Log**
   Menyimpan hasil pemrosesan ke **database H2** sebagai log transaksi.

6. **Metadata**
   Menambahkan kolom `processed_at` sebagai penanda waktu proses event.

### Konfigurasi Aplikasi (application.properties)

Contoh konfigurasi minimum agar sistem berjalan dengan Kafka lokal:

```properties
# Kafka Broker
kafka.bootstrap.servers=172.20.240.254:9092

# Incoming Topic
mp.messaging.incoming.premi-payments.connector=smallrye-kafka
mp.messaging.incoming.premi-payments.topic=ifglife.premi.payments
mp.messaging.incoming.premi-payments.value.deserializer=org.apache.kafka.common.serialization.StringDeserializer
mp.messaging.incoming.premi-payments.group.id=ifglife-payments-processor

# Outgoing Topic
mp.messaging.outgoing.processed-payments.connector=smallrye-kafka
mp.messaging.outgoing.processed-payments.topic=ifglife.processed.payments
mp.messaging.outgoing.processed-payments.value.serializer=org.apache.kafka.common.serialization.StringSerializer

# Database
quarkus.datasource.db-kind=h2
quarkus.datasource.jdbc.url=jdbc:h2:mem:ifglife
quarkus.datasource.username=ifglife
quarkus.datasource.password=ifglife

# Hibernate
quarkus.hibernate-orm.database.generation=drop-and-create
```

### Cara Menjalankan Aplikasi

Pastikan Kafka sudah aktif dan dapat diakses melalui alamat `172.20.240.254:9092`.
Lalu jalankan perintah berikut dari root proyek:

```bash
mvn quarkus:dev
```

Aplikasi akan berjalan di `http://localhost:8080` dan otomatis menghubungkan ke broker Kafka.

### Cara Mengirim Pesan ke Kafka (Producer)

Buka terminal, masuk ke direktori `kafka/bin`, lalu jalankan:

```bash
sh kafka-console-producer.sh --broker-list 172.20.240.254:9092 --topic ifglife.premi.payments
```

Kemudian tempel contoh data berikut di terminal dan tekan **Enter**:

```json
{"eventId":"660e8400-e29b-41d4-a716-446655440001","policyId":"POL-2024-001","userId":"USER-12345","amount":250000.0,"timestamp":"2024-01-15T09:15:00","paymentMethod":"BANK_TRANSFER","status":"COMPLETED"}
```
example :
![img_4.png](img_4.png)

### Cara Melihat Pesan yang Sudah Diproses (Consumer)

Buka terminal baru dan jalankan perintah berikut untuk membaca hasil pemrosesan:

```bash
sh kafka-console-consumer.sh --bootstrap-server 172.20.240.254:9092 --topic ifglife.processed.payments --from-beginning
```

Setelah event berhasil diproses, akan muncul pesan baru dengan tambahan:

* `userId` dalam bentuk hash (masking)
* `fee` sebesar 2%
* `netAmount` hasil pengurangan fee
* `processed_at` timestamp waktu proses

example:
![img_5.png](img_5.png)
---

## Soal 2 — BPMN Proses Checkout Marketplace

BPMN ini menggambarkan alur checkout dan pembayaran di sistem marketplace, melibatkan validasi pesanan, pembayaran, update stok, serta notifikasi ke pengguna.

### Ilustrasi Alur

![img.png](img.png)

### Alur Proses Utama

1. **User Checkout**
   Pengguna melakukan checkout atas produk yang ingin dibeli, lalu data dikirim ke *Checkout Service*.

2. **Checkout Service – Validasi dan Cek Stok**
   Memastikan stok tersedia di *Inventory Service*.
   Jika stok habis → proses berhenti dengan status *Out of Stock*.
   Jika tersedia → lanjut ke tahap perhitungan harga.

3. **Pricing Service – Hitung Total Harga**
   Menghitung total harga termasuk pajak, biaya layanan, dan diskon, lalu mengirimkan hasil ke *Payment Service*.

4. **Payment Service – Pembuatan Permintaan Pembayaran**
   Membuat permintaan pembayaran (misalnya ke QRIS atau virtual account) dan mengirim link pembayaran ke pengguna.

5. **Payment Gateway – Callback Transaksi**
   Setelah pembayaran dilakukan, gateway mengirim callback status:
   `SUCCESS`, `FAILED`, `CANCELED`, atau `EXPIRED`.

6. **Order Service – Update Status Order**
   Jika `SUCCESS` → update order menjadi `PAID`.
   Jika gagal atau dibatalkan → update status sesuai hasil callback.

7. **Notification Service – Kirim Notifikasi ke Pengguna**

   * Pembayaran sukses → kirim pesan “Pembayaran Berhasil”
   * Pembayaran gagal/dibatalkan → kirim pesan “Transaksi Gagal/Dibatalkan”
   * Barang siap dikirim → kirim pesan “Pesanan Siap Dikirim”

8. **Inventory Service – Update Stok Barang**
   Setelah pembayaran sukses, stok dikurangi sesuai jumlah pembelian.

9. **Expedition Service – Buat Data Pengiriman**
   Membuat data pengiriman dan memperbarui status pesanan menjadi `READY_TO_SHIP`.

10. **End Event**
    Proses berakhir setelah notifikasi terakhir dikirim ke pengguna, atau berhenti lebih awal jika stok habis atau pembayaran gagal.

### Service yang Terlibat

| Service              | Tugas                                                  |
| -------------------- | ------------------------------------------------------ |
| Checkout Service     | Memvalidasi keranjang dan ketersediaan stok.           |
| Pricing Service      | Menghitung total harga dan diskon.                     |
| Payment Service      | Membuat permintaan pembayaran dan menangani callback.  |
| Order Service        | Menyimpan serta memperbarui status order.              |
| Inventory Service    | Mengurangi stok produk setelah pembayaran sukses.      |
| Expedition Service   | Membuat data pengiriman dan memperbarui status order.  |
| Notification Service | Mengirimkan notifikasi sesuai status transaksi.        |
| Payment Gateway      | Sistem eksternal untuk proses pembayaran dan callback. |

### Catatan Teknis

Alur ini menggunakan pendekatan **synchronous REST API** antar service.
Namun, pada implementasi yang lebih besar, sebagian proses bisa diubah menjadi **event-driven (asynchronous)** menggunakan Kafka agar sistem lebih **resilient** dan **scalable**.
Contohnya, perubahan status order dapat diterbitkan sebagai event yang dikonsumsi oleh *Inventory Service* dan *Expedition Service* secara terpisah tanpa saling menunggu.

---
### Author
**Nama:** Muhammad Fauzan  
**Email:** mfauzan51087@gmail.com   
**LinkedIn: https://www.linkedin.com/in/muhammad-fauzan-7b685124b/**
---