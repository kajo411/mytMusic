# mytMusic

**mytMusic** adalah aplikasi pemutar musik Android open-source berbasis Kotlin dan Jetpack Compose. Proyek ini dikembangkan dari codebase komunitas pemutar YouTube Music dan mengadaptasi pengalaman pemutaran serta antarmuka untuk mytMusic.

> Status proyek: pengembangan aktif. Fitur yang sudah masuk kode belum tentu sudah lolos build atau pengujian perangkat.
<!-- BUILD_STATUS_START -->
## Build progress

![Build status](https://img.shields.io/github/actions/workflow/status/kajo411/mytMusic/innertune-bootstrap.yml?branch=feature%2Fvivi-player-customization-refresh-rate&label=latest%20build)

- **Latest CI run:** [Build #133](https://github.com/kajo411/mytMusic/actions/runs/51595544751) — **SUCCESS**.
- **Branch:** `feature/vivi-player-customization-refresh-rate`
- **Commit:** `7b96f87`
- **Build step:** `success` · **APK upload:** `success`
- **Emulator:** tidak dijalankan sesuai keputusan proyek.
- **Pengecekan real usage:** menunggu uji di perangkat.
- **APK:** APK berhasil dibuat dan diunggah sebagai artifact (retensi 1 hari).
- **Updated:** 2026-12-24T13:34:49.988Z

<sub>Hasil CI bukan bukti aplikasi sudah diuji di perangkat. Persentase workflow tidak mewakili kelengkapan fitur aplikasi.</sub>
<!-- BUILD_STATUS_END -->


## Fitur

- Pemutaran musik dan playback di latar belakang.
- Pencarian lagu, album, video, dan playlist.
- Antrean pemutaran, lirik tersinkronisasi, serta pengelolaan koleksi.
- Tema dinamis Material 3.
- Tampilan player dengan artwork sebagai latar visual dan efek blur.
- Mini player dengan nuansa warna artwork.
- Homepage **Daily Discover**.
- WEB_REMIX sebagai jalur sumber audio utama.
- TubeX sebagai resolver cadangan ketika WEB_REMIX tidak menyediakan URL audio langsung; resolver diminta mencari stream untuk video ID yang sama.

Ketersediaan dan perilaku fitur dapat berubah selama pengembangan. Integrasi audio dan tampilan baru tetap perlu diuji pada perangkat sebelum dianggap stabil.

## Build

Build debug APK dikerjakan melalui GitHub Actions.

- [Repository](https://github.com/kajo411/mytMusic)
- [GitHub Actions](https://github.com/kajo411/mytMusic/actions)
- [Releases](https://github.com/kajo411/mytMusic/releases)

## Credits & acknowledgements

mytMusic dibangun dengan memanfaatkan karya dan inspirasi dari proyek open-source berikut:

- [Metrolist](https://github.com/MetrolistGroup/Metrolist) — proyek dasar aplikasi dan referensi pengembangan pemutar musik Android.
- [InnerTune](https://github.com/z-huang/InnerTune) — fondasi dan implementasi komunitas yang menjadi bagian dari lineage codebase.
- [ViMusic](https://github.com/vfsfitvnm/ViMusic) — inspirasi implementasi pemutar musik menggunakan Jetpack Compose.
- [Vivi-Music](https://github.com/vivizzz007/vivi-music) — referensi visual untuk adaptasi player, artwork backdrop, dan homepage Daily Discover.
- [TubeX](https://github.com/ViviMusicGroup/tubex) — library resolver stream audio yang digunakan sebagai fallback.

Kredit, lisensi, dan pemberitahuan komponen pihak ketiga dicantumkan lebih lanjut di [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Seluruh hak cipta dan merek dagang tetap milik pemilik masing-masing.

## Lisensi

mytMusic didistribusikan di bawah **GNU General Public License v3.0 (GPL-3.0)**. Lihat [LICENSE](LICENSE) dan pemberitahuan pihak ketiga untuk ketentuan serta atribusi komponen yang digunakan.

## Disclaimer

mytMusic adalah proyek independen dan tidak berafiliasi dengan, didukung oleh, atau disponsori oleh YouTube, Google, maupun YouTube Music. Nama dan merek dagang pihak ketiga adalah milik pemiliknya masing-masing.
