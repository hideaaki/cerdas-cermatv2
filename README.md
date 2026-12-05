# Cerdas Cermat (Fabric 1.21.11)

Mod kuis cerdas cermat multiplayer. Semua lewat menu (bukan chat).

## Membangun
- **Online (tanpa install):** upload isi folder ini ke repo GitHub. Tab Actions -> "Build mod" -> unduh artifact `cerdascermat-jar`
  (pakai jar yang TIDAK berakhiran `-sources`).
- **Di komputer:** JDK 21 + Gradle 9.5.1, lalu `gradle build`. Jar ada di `build/libs/`.

Mod dan Fabric API harus terpasang di **server dan semua pemain**.

## Cara pakai
- **F7** membuka menu (bisa diganti di Options > Controls > Key Binds > Cerdas Cermat).
- **Menunjuk host:** OP server menunjuk host lewat menu F7. Kalau tidak ada OP yang online (misalnya LAN),
  siapa saja boleh menunjuk host pertama. Host bisa menyerahkan perannya ke pemain lain saat persiapan.
- **Peserta:** host (atau OP) menandai pemain sebagai peserta di menu F7.
- **Panel Host:** pilih **Jenis** soal, ketik pertanyaan, isi waktu (detik), lalu *Mulai Pertanyaan*.
  Peserta otomatis dibukakan layar jawaban.
  - **Biasa:** peserta mengetik jawaban (Enter atau *Kirim Jawaban*); host menilai Benar / Salah.
  - **Pilihan Ganda:** host mengisi pilihan A sampai D dan menekan *Kunci* untuk memilih jawaban benar
    (pilihan yang dikosongkan dibuang, minimal 2). Peserta menekan tombol pilihan. Dinilai otomatis; soal langsung
    selesai kalau semua sudah memilih. Benar dapat poin, salah dilempari tomat.
  - **Rebutan:** peserta menekan tombol di **Meja Rebutan** (klik kanan) atau tombol *REBUT!* di layar.
    Yang menekan pertama punya 15 detik untuk menjawab; host menilai. Benar = poin dan soal selesai.
    Salah = terkunci di soal itu, tombol terbuka lagi untuk yang lain.
- **Kursi dan Meja Rebutan:** ada di tab Creative *Functional Blocks*, atau bisa di-craft (lihat di bawah).
  Klik kanan Kursi untuk duduk, Shift untuk berdiri. Tombol di Meja Rebutan menyala hijau sebentar saat ditekan.
- **Papan skor di atas layar:** sejak pertanyaan pertama dimulai, strip papan skor muncul di tengah-atas layar semua
  peserta dan host: kepala tiap pemain, nama, dan skor, urut dari tertinggi (tiga teratas berbingkai emas, perak,
  perunggu; namamu berwarna hijau). Tetap tampil antar ronde, dan hilang saat kuis diakhiri atau host keluar.
- **Penilaian:** benar = konfeti + suara, salah = pemain itu dilempari tomat. Daftar peserta di panel host berhalaman.
- **Ronde Berikutnya** kembali ke persiapan. **Akhiri Kuis** (host atau OP) membuka papan skor dengan peringkat;
  host bisa memilih **Kuis Baru** (skor direset, peserta tetap).

## Struktur
- `src/main`   : QuizSession (logika, tanpa kelas Minecraft), paket, jaringan server, ModSounds
- `src/client` : keybinding, layar (screen/), papan skor (hud/), efek (fx/), suara (assets/cerdascermat)

## Resep crafting
- **Kursi:** `P` di baris tengah (3 papan), `P` di kiri atas, dan 2 stik di sudut bawah
  (`P__ / PPP / S_S`; P = papan kayu apa saja, S = stik).
- **Meja Rebutan:** tombol batu di tengah atas, 3 papan di tengah, 2 stik di sudut bawah
  (`_B_ / PPP / S_S`).
