# ifs25023-p6-pbo2026-springboot-cashflow

Praktikum P6 PBO 2026 — **Integrasi AI (Spring Boot + Vaadin + OpenAI)**, studi kasus **Cashflow (Catatan Keuangan)**.
Spring Boot 4.1.2 · Vaadin 25.3.4 · JDBC PostgreSQL · Java 25 · Clean Architecture.

Package: `org.delcom.ifs25023springbootcashflow`

## Menjalankan

1. Buat database sebelum run:
   ```sql
   CREATE DATABASE pbo2026_cashflow;
   ```
2. Salin `.env.example` menjadi `.env`, sesuaikan `DB_USERNAME` / `DB_PASSWORD`.
3. Jalankan:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
   Buka `http://localhost:8080`. Login admin: `ROOT_USERNAME` / `ROOT_PASSWORD` dari `.env` (default `admin` / `admin`).
4. Build JAR (wajib profil production Vaadin):
   ```powershell
   .\mvnw.cmd clean package -Pproduction
   java -jar target\ifs25023-p6-pbo2026-springboot-cashflow-0.0.1-SNAPSHOT.jar
   ```
5. Test + Jacoco: `.\mvnw.cmd clean verify` (laporan: `target/site/jacoco/index.html`).

## Struktur Layer (dependency mengarah ke dalam)

```
domain      entity (Transaction, TransactionType, User, Role, SortOption, TransactionTypeFilter, AiGeneratedTransaction),
            exception, repository (port: IRepository, ITransactionRepository, IUserRepository, IFinanceAiService), PasswordHasher
usecase     AuthUseCase, FinanceUseCase, FinanceAiUseCase, UserUseCase   (tanpa I/O UI)
adapter     ai (OpenAiFinanceService, InMemoryFinanceAiService), presenter (FinancePresenter), repository (InMemory*, Jdbc*, SchemaInitializer), storage (FileStorage)
framework   auth (AuthSession), view (Login, Register, MainLayout, Finance, Profile, Users, UserTransactions, ...)
config      AppConfig  (composition root: bean JDBC, AI, use case, presenter, FileStorage, seed admin, /uploads/**)
```

## Konfigurasi AI

Isi di `.env` (atau environment server):

```
OPENAI_ENDPOINT=https://delcom.org/api/v1
OPENAI_KEY=isi-key-anda
OPENAI_MODEL=nama-model
```

`OpenAiFinanceService` memanggil `POST {OPENAI_ENDPOINT}/chat/completions` dan memetakan JSON array
`{description, amount, type}` menjadi `AiGeneratedTransaction`. Unit test memakai `InMemoryFinanceAiService`
dan server HTTP lokal, tidak pernah memanggil server AI sungguhan.

## Rute & Hak Akses

| Rute | View | Akses |
|---|---|---|
| `/login`, `/register` | LoginView, RegisterView | Publik; bila sudah login dialihkan ke `/` |
| `/uploads/**`, `/icons/**`, `styles.css` | statis | Publik |
| `/` | FinanceView | USER & ADMIN (wajib login) |
| `/profile` | ProfileView | USER & ADMIN (wajib login) |
| `/users` | UsersView | ADMIN saja; USER dialihkan ke `/` |
| `/user-transactions/{id}` | UserTransactionsView | ADMIN saja, read-only |

## ID elemen form login (otomasi)

`login-username`, `login-password`, `login-submit`.

## Fitur

- Register / login / logout; sesi tetap setelah refresh (cookie `cashflow_uid` + flag `LOGGED_OUT_KEY`); password SHA-256; admin di-seed dari `ROOT_*`.
- Tambah Pemasukan / Pengeluaran (+ bukti gambar opsional), ubah, hapus dengan konfirmasi.
- Kartu ringkasan: total transaksi, total pemasukan, total pengeluaran, saldo.
- Cari keterangan (case-insensitive), urutkan lewat pilihan `SortOption` (6 opsi) atau klik header kolom grid.
- Klik bukti → modal zoom (klik gambar toggle 1.0x ↔ 1.8x, tombol Perkecil / Perbesar / Tutup di kanan footer).
- Format uang `Rp 1,000,000.00` di kartu, grid, dan notifikasi.
- Validasi: keterangan kosong, jumlah non-numerik / ≤ 0, ID tidak valid; error ditampilkan lewat `Notification`.
- Filter tipe (Semua / Pemasukan / Pengeluaran) + urutan; default terbaru di atas (`SortOption.NEWEST_FIRST`).
- **Generate AI**: tombol Generate AI → tulis catatan keuangan bebas → Proses AI (ProgressBar, berjalan async) → preview transaksi → Tambahkan ke Catatan.
- Data persisten di PostgreSQL; unit test memakai InMemory, tes JDBC memakai H2.
