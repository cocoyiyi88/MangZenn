(function () {
  const RELEASES_API = "https://api.github.com/repos/cocoyiyi88/MangZenn/releases?per_page=5";
  const FALLBACK_RELEASES = "https://github.com/cocoyiyi88/MangZenn/releases/latest";
  const PKG_ID = "com.cocoyiyi88.mangzenn";

  const I18N = {
    id: {
      skip_link: "Lewati ke konten utama",
      nav_overview: "Ringkasan",
      nav_demo: "Demo Interaktif",
      nav_features: "Fitur",
      nav_download: "Unduh APK",
      nav_faq: "FAQ",
      nav_source: "Kode Sumber di GitHub",
      theme_dark: "Gelap",
      theme_light: "Terang",
      hero_title: "Baca manga dan webtoon tanpa batas, langsung dari Android.",
      hero_subtitle: "MangZenn v2.5.1 adalah pembaca open-source berlisensi GPL-3.0 dengan lebih dari 900 sumber bawaan tanpa perlu ekstensi terpisah. Kini dilengkapi Auto-Failover Mirror pintar di reader (termasuk failover penuh saat detail sumber gagal), pembaruan parser ShiroDoujin, pencarian multisumber lebih bersih, Cloud Auto-Sync Google Drive & WebDAV, Reading Streak, dan Snapshot 1 Ketuk.",
      hero_try_demo: "Coba Simulator Aplikasi",
      hero_source: "Repositori GitHub",
      spec_version: "Versi Rilis",
      spec_size: "Ukuran APK",
      spec_date: "Tanggal Rilis",
      spec_android: "Kompatibilitas",
      btn_copy: "Salin",
      btn_copied: "Tersalin",
      sim_heading: "Pratinjau Interaktif Aplikasi",
      sim_hint: "Klik tab dan kontrol di bawah untuk mencoba alur kerja MangZenn secara langsung.",
      tab_reader: "Reader",
      tab_explore: "Explore",
      tab_feed: "Feed",
      tab_sources: "Sumber",
      reader_cap_webtoon: "Gulir vertikal penuh, jarak antar halaman rapat",
      reader_cap_rtl: "Arah baca manga Jepang dari kanan ke kiri",
      reader_cap_eink: "Kontras tinggi monokrom khusus layar E-Ink",
      erase_ad_title: "Banner Iklan Scanlator",
      erase_ad_desc: "Ketuk untuk simulasi Erase Gesture",
      btn_erase: "Hapus Gambar Ini",
      erase_done_msg: "Disembunyikan di semua chapter",
      btn_undo: "Kembalikan",
      genre_all: "Semua",
      alias_all: "Menampilkan campuran rekomendasi lintas sumber aktif.",
      alias_yuri: "Filter Yuri / GL otomatis mencocokkan tag Yuri, GL, Girls' Love, dan Shoujo Ai.",
      alias_yaoi: "Filter Yaoi / BL otomatis mencocokkan tag Yaoi, BL, Boys' Love, dan Shounen Ai.",
      alias_romance: "Filter Romance mencocokkan tag Romance dan Rom-Com.",
      alias_action: "Filter Action menampilkan seri aksi populer dari sumber aktif.",
      feed_ready_title: "Siap cek otomatis saat dibuka",
      feed_ready_desc: "Saat MangZenn dibuka, Feed memeriksa chapter baru tanpa perlu klik manual (jeda 30 menit).",
      feed_checking_title: "Memeriksa chapter baru otomatis...",
      feed_checking_desc: "Berjalan aman di latar belakang memakai aturan jaringan Anda.",
      feed_done_title: "Selesai diperbarui otomatis",
      feed_done_desc: "Jeda cooldown 30 menit aktif agar hemat baterai dan tidak membebani situs sumber.",
      btn_sim_open: "Simulasi Buka Aplikasi",
      btn_reset_cd: "Reset Jeda",
      search_sources_label: "Cari sumber komik",
      search_sources_ph: "Cari sumber (mis. KomikBL, YuriLab, Kiryuu)...",
      src_cat_all: "Semua",
      src_empty: "Tidak ada sumber contoh yang cocok dengan kata kunci tersebut. Coba hapus filter atau cari nama lain.",
      ov_title: "Satu aplikasi untuk membaca, melacak, dan mengelola pustaka komik.",
      ov_p1: "MangZenn dirancang untuk pembaca manga dan webtoon di Android yang menginginkan kontrol penuh atas sumber bacaan, tata letak reader, dan cadangan pustaka tanpa iklan maupun pelacakan tersembunyi.",
      ov_p2: "Semua katalog sumber sudah terpasang langsung di dalam APK dan diperbarui otomatis melalui mekanisme OTA parser, sehingga Anda cukup memasang satu file tanpa repot mencari repositori ekstensi pihak ketiga.",
      ov_fact1_k: "Sumber Bawaan Lengkap:",
      ov_fact1_v: "900+ katalog Indonesia, Inggris, dan multilingual siap pakai.",
      ov_fact2_k: "Open-Source & Bersih:",
      ov_fact2_v: "Kode sumber terbuka GPL-3.0, tanpa iklan dan tanpa modul pelacakan komersial.",
      ov_fact3_k: "Arsip Lokal CBZ:",
      ov_fact3_v: "Buka file komik lokal serta kelola unduhan chapter langsung untuk baca offline.",
      why_title: "Masalah Umum & Solusi di MangZenn",
      prob_1_q: "Situs komik atau host gambar diblokir ISP",
      prob_1_a: "Cloudflare DoH aktif default dengan fallback AdGuard/Google DNS, ditambah pemulihan gambar otomatis lewat proxy wsrv.nl saat host utama gagal memuat.",
      prob_2_q: "Harus menekan tombol Update setiap ingin cek Feed",
      prob_2_a: "Mulai v2.3.0, Feed mengecek chapter baru secara otomatis setiap kali MangZenn dibuka dengan jeda cerdas 30 menit agar hemat baterai dan aman dari batas rate limit.",
      prob_3_q: "Banner iklan berulang di dalam halaman chapter",
      prob_3_a: "Cukup gosok ke kiri/kanan pada gambar banner dengan Erase Gesture agar gambar identik disembunyikan di seluruh chapter.",
      prob_4_q: "Sulit mencari katalog Yuri/GL dan Yaoi/BL khusus",
      prob_4_a: "Tersedia filter Yuri, GL, Yaoi, dan BL di Explore lengkap dengan pencocokan alias lintas sumber, sumber bawaan KomikBL, serta preset ID dan EN otomatis.",
      feat_title: "Jelajahi Fitur Utama MangZenn",
      feat_subtitle: "Pilih kategori di bawah untuk melihat kemampuan detail tiap modul aplikasi.",
      fcat_reader: "Reader & Format",
      fcat_sources: "Sumber & Genre",
      fcat_feed: "Feed & Tracking",
      fcat_network: "Jaringan & Privasi",
      dl_title: "Pusat Unduhan & Riwayat Rilis",
      dl_subtitle: "Semua APK ditandatangani resmi lewat GitHub Actions dengan Package ID com.cocoyiyi88.mangzenn sehingga dapat diperbarui langsung tanpa hapus data.",
      dl_pick: "Pilih Versi Rilis:",
      btn_dl_selected: "Unduh APK",
      dl_view_gh: "Buka Halaman Rilis di GitHub",
      inst_title: "Cara Memasang & Memperbarui APK",
      inst_1_t: "Unduh APK Resmi",
      inst_1_d: "Pilih versi terbaru di samping (atau dari GitHub Releases) lalu tunggu unduhan selesai di Android Anda.",
      inst_2_t: "Izinkan Pemasangan Aplikasi",
      inst_2_d: "Saat membuka file .apk, aktifkan izin \"Install unknown apps\" untuk browser atau file manager Anda.",
      inst_3_t: "Timpa Langsung Saat Update",
      inst_3_d: "Jika sudah memasang versi v2.x sebelumnya, cukup instal langsung untuk memperbarui tanpa menghapus favorit maupun riwayat baca.",
      inst_4_t: "Aktifkan Sumber & Preset",
      inst_4_d: "Buka MangZenn, jelajahi tab Source atau pilih preset Yuri / GL dan Yaoi / BL yang sudah disiapkan otomatis.",
      faq_title: "Pertanyaan yang Sering Diajukan",
      faq_subtitle: "Informasi teknis singkat seputar pemasangan, sumber komik, Feed otomatis, dan keamanan.",
      faq_1_q: "Apakah MangZenn memerlukan repositori ekstensi tambahan?",
      faq_1_a: "Tidak. Lebih dari 900 sumber (termasuk KomikBL, YuriLab, Kiryuu, KomikIndo.ch, BacaKomik, MangaDex, DynastyScans, dan Mangago) sudah terpasang di dalam satu APK dan mendapat perbaikan otomatis melalui OTA parser.",
      faq_2_q: "Bagaimana cara kerja auto-update Feed saat membuka aplikasi?",
      faq_2_a: "Setiap kali MangZenn dibuka atau kembali ke layar depan, sistem memeriksa apakah jeda 30 menit sudah terlewati dan jaringan tersedia. Jika memenuhi syarat, tracker langsung berjalan di latar belakang tanpa perlu menekan tombol Update. Anda dapat mematikannya kapan saja di Settings, New chapters.",
      faq_3_q: "Kenapa gambar atau situs tertentu di HP saya sulit terbuka, dan bagaimana MangZenn mengatasinya?",
      faq_3_a: "Beberapa operator memblokir DNS atau host gambar tertentu. MangZenn mengaktifkan Cloudflare DoH secara default dengan fallback ke AdGuard dan Google DNS, serta otomatis mencoba memuat ulang cover atau halaman chapter lewat proxy wsrv.nl ketika host langsung gagal.",
      faq_4_q: "Di mana sumber dan genre Yuri/GL maupun Yaoi/BL berada?",
      faq_4_a: "Filter genre Yuri, GL, Yaoi, dan BL tersedia langsung di menu Explore (dengan pencocokan alias seperti Girls' Love, Shoujo Ai, Boys' Love, dan Shounen Ai). Selain itu, preset Yuri / GL (ID & EN) dan Yaoi / BL (ID & EN) beserta sumber seperti KomikBL dan YuriLab otomatis disiapkan saat pertama kali dijalankan.",
      faq_5_q: "Bisakah membaca file komik lokal seperti CBZ di MangZenn?",
      faq_5_a: "Ya. MangZenn mendukung membaca dan mengunduh arsip lokal CBZ/ZIP serta format gambar JPEG XL (.jxl), WebP, AVIF, PNG, dan JPEG secara penuh bahkan tanpa koneksi internet.",
      faq_6_q: "Apakah APK MangZenn aman dan open-source?",
      faq_6_a: "Ya. Seluruh kode sumber MangZenn tersedia secara publik di GitHub cocoyiyi88/MangZenn di bawah lisensi GPL-3.0, dikompilasi otomatis oleh GitHub Actions, bebas iklan, dan mendukung backup/restore lokal maupun Telegram secara privat.",
      footer_maintained: "Dikelola oleh",
      footer_releases: "Rilis APK",
      btn_share: "Salin Link Website",
    },
    en: {
      skip_link: "Skip to main content",
      nav_overview: "Overview",
      nav_demo: "Interactive Demo",
      nav_features: "Features",
      nav_download: "Download APK",
      nav_faq: "FAQ",
      nav_source: "Source Code on GitHub",
      theme_dark: "Dark",
      theme_light: "Light",
      hero_title: "Read manga and webtoon without limits on Android.",
      hero_subtitle: "MangZenn v2.5.1 is an open-source GPL-3.0 manga and webtoon reader with 900+ built-in sources and zero external extensions required. Now featuring Smart Reader Auto-Failover Mirrors (including full details-level failover), updated ShiroDoujin parser support, cleaner multi-source search results, Google Drive & WebDAV Cloud Auto-Sync, Reading Streak, and 1-tap Snapshots.",
      hero_try_demo: "Try App Simulator",
      hero_source: "GitHub Repository",
      spec_version: "Latest Version",
      spec_size: "APK Size",
      spec_date: "Published",
      spec_android: "Compatibility",
      btn_copy: "Copy",
      btn_copied: "Copied",
      sim_heading: "Interactive App Preview",
      sim_hint: "Click the tabs and controls below to test MangZenn workflows directly.",
      tab_reader: "Reader",
      tab_explore: "Explore",
      tab_feed: "Feed",
      tab_sources: "Sources",
      reader_cap_webtoon: "Continuous vertical scroll with compact page spacing",
      reader_cap_rtl: "Classic right-to-left paged manga layout",
      reader_cap_eink: "High-contrast monochrome mode tuned for E-Ink displays",
      erase_ad_title: "Scanlator Promo Banner",
      erase_ad_desc: "Tap to simulate Erase Gesture",
      btn_erase: "Hide This Image",
      erase_done_msg: "Hidden across all chapters",
      btn_undo: "Undo",
      genre_all: "All",
      alias_all: "Showing a mixed chart across enabled sources.",
      alias_yuri: "Yuri / GL matches Yuri, GL, Girls' Love, and Shoujo Ai tags automatically.",
      alias_yaoi: "Yaoi / BL matches Yaoi, BL, Boys' Love, and Shounen Ai tags automatically.",
      alias_romance: "Romance matches Romance and Rom-Com across catalogs.",
      alias_action: "Action filters popular action titles across active sources.",
      feed_ready_title: "Ready to auto-check on launch",
      feed_ready_desc: "When MangZenn opens, Feed checks for new chapters automatically (30-minute cooldown).",
      feed_checking_title: "Checking tracked titles...",
      feed_checking_desc: "Running quietly with your Wi-Fi and tracker rules.",
      feed_done_title: "Feed updated automatically",
      feed_done_desc: "30-minute cooldown active to preserve battery and respect source rate limits.",
      btn_sim_open: "Simulate App Launch",
      btn_reset_cd: "Reset Cooldown",
      search_sources_label: "Search manga sources",
      search_sources_ph: "Search sources (e.g. KomikBL, YuriLab, MangaDex)...",
      src_cat_all: "All",
      src_empty: "No sample sources match that query. Clear the search box or try another filter.",
      ov_title: "One clean Android hub to read, track, and organize your library.",
      ov_p1: "MangZenn is built for Android readers who want direct control over sources, reader layouts, and local backups without ads or tracking.",
      ov_p2: "All catalogs ship inside one signed APK and receive automatic OTA parser updates, so you never have to hunt for third-party extension repos.",
      ov_fact1_k: "Built-In Catalogs:",
      ov_fact1_v: "900+ Indonesian, English, and multilingual sources ready out of the box.",
      ov_fact2_k: "Open-Source & Clean:",
      ov_fact2_v: "Public GPL-3.0 codebase with zero ads and zero commercial analytics.",
      ov_fact3_k: "Offline CBZ Support:",
      ov_fact3_v: "Open local comic archives and schedule chapter downloads for offline reading.",
      why_title: "Common Reader Frustrations & MangZenn Fixes",
      prob_1_q: "Sites or image CDNs blocked by local ISP",
      prob_1_a: "Cloudflare DoH is enabled by default with AdGuard and Google DNS fallback, plus automatic wsrv.nl image proxy recovery when direct loading fails.",
      prob_2_q: "Having to tap Update manually to refresh Feed",
      prob_2_a: "Starting in v2.3.0, Feed checks tracked titles automatically whenever MangZenn opens, guarded by a smart 30-minute cooldown.",
      prob_3_q: "Repeated scanlator banners inside chapters",
      prob_3_a: "Rub side-to-side with Erase Gesture to hide matching promo images permanently across chapters and backups.",
      prob_4_q: "Hard to find dedicated Yuri/GL and Yaoi/BL catalogs",
      prob_4_a: "Explore includes Yuri, GL, Yaoi, and BL genre filters with cross-source tag alias matching, built-in KomikBL source, and curated ID & EN presets.",
      feat_title: "Explore Core Capabilities",
      feat_subtitle: "Select a module below to inspect how each part of MangZenn works.",
      fcat_reader: "Reader & Formats",
      fcat_sources: "Sources & Genres",
      fcat_feed: "Feed & Tracking",
      fcat_network: "Network & Privacy",
      dl_title: "Download Hub & Release History",
      dl_subtitle: "All APKs are signed by GitHub Actions with package ID com.cocoyiyi88.mangzenn so upgrades preserve your favorites and reading progress.",
      dl_pick: "Select Release:",
      btn_dl_selected: "Download APK",
      dl_view_gh: "Open Release on GitHub",
      inst_title: "How to Install & Upgrade",
      inst_1_t: "Download the Signed APK",
      inst_1_d: "Select the latest release on the left (or from GitHub Releases) and wait for the APK download to finish.",
      inst_2_t: "Allow App Installation",
      inst_2_d: "When opening the .apk file, allow \"Install unknown apps\" for your browser or file manager if prompted.",
      inst_3_t: "Upgrade Over Existing Install",
      inst_3_d: "If you already run an older MangZenn v2.x build, install directly over it to keep your library and history intact.",
      inst_4_t: "Browse Sources & Presets",
      inst_4_d: "Open MangZenn and start reading from Source tabs or the pre-configured Yuri / GL and Yaoi / BL presets.",
      faq_title: "Frequently Asked Questions",
      faq_subtitle: "Quick technical answers about installation, sources, auto Feed checks, and privacy.",
      faq_1_q: "Does MangZenn require external extensions?",
      faq_1_a: "No. Over 900 sources (including KomikBL, YuriLab, Kiryuu, KomikIndo.ch, BacaKomik, MangaDex, DynastyScans, and Mangago) are built into the APK and updated automatically via OTA parser bundles.",
      faq_2_q: "How does automatic Feed update on app open work?",
      faq_2_a: "Whenever MangZenn launches or returns to the foreground, it checks if 30 minutes have passed since the last check and whether your network rules allow it. If ready, it runs the chapter tracker quietly in the background. You can toggle it anytime under Settings, New chapters.",
      faq_3_q: "Why do some sites fail to load on certain mobile networks, and how does MangZenn handle it?",
      faq_3_a: "Some ISPs block manga or CDN domains. MangZenn defaults to Cloudflare DoH with AdGuard/Google DNS fallback and automatically retries failed covers or pages via wsrv.nl image proxy.",
      faq_4_q: "Where can I find Yuri/GL and Yaoi/BL titles?",
      faq_4_a: "Yuri, GL, Yaoi, and BL genre filters are built right into Explore with alias matching for Girls' Love, Shoujo Ai, Boys' Love, and Shounen Ai, alongside pre-configured Yuri / GL (ID & EN) and Yaoi / BL (ID & EN) presets.",
      faq_5_q: "Can I read local CBZ or image archives?",
      faq_5_a: "Yes. MangZenn opens local CBZ/ZIP archives and decodes JPEG XL (.jxl), WebP, AVIF, PNG, and JPEG files offline.",
      faq_6_q: "Is MangZenn open-source and safe to install?",
      faq_6_a: "Yes. The full source code is published on GitHub under GPL-3.0, built and signed cleanly through GitHub Actions, with zero ads and optional local or Telegram backups.",
      footer_maintained: "Maintained by",
      footer_releases: "APK Releases",
      btn_share: "Copy Website Link",
    },
  };

  const FEATURE_DATA = {
    reader: {
      id: {
        badge: "READER ENGINE",
        heading: "Pengalaman Baca Presisi di Semua Jenis Layar",
        summary: "Ganti mode Webtoon, RTL Manga, LTR, Vertikal, atau E-Ink secara instan dengan optimasi halaman ganda dan pembersihan iklan otomatis.",
        points: [
          { t: "Snapshot 1 Ketuk ke Galeri", d: "Tangkap panel komik bersih tanpa bar maupun tombol melayang, langsung tersimpan di Pictures/MangZenn plus tombol Bagikan instan." },
          { t: "Auto-Failover Mirror Pintar", d: "Jika chapter atau halaman komik gagal dimuat di sumber utama, reader otomatis beralih ke mirror cadangan tanpa memecah entri riwayat." },
          { t: "Erase Gesture & Hidden Images", d: "Gosok kiri-kanan di reader untuk menyembunyikan gambar banner berulang di seluruh chapter." },
          { t: "Dukungan Penuh JPEG XL (.jxl)", d: "Dekoding .jxl cepat pada reader, thumbnail sampul, unduhan chapter, dan arsip CBZ lokal." },
          { t: "Mode E-Ink & Layar Lipat", d: "Preset kontras khusus perangkat E-Ink serta pemisahan dua halaman cerdas untuk tablet/foldable." },
          { t: "Deteksi Mode Otomatis", d: "Webtoon otomatis memakai gulir mulus, sedangkan manga memakai halaman RTL sesuai tipe konten." },
        ],
      },
      en: {
        badge: "READER ENGINE",
        heading: "Precision Reading Modes for Every Screen",
        summary: "Switch seamlessly between Webtoon, RTL Manga, LTR, Vertical, and E-Ink layouts with smart double-page detection and ad cleanup.",
        points: [
          { t: "1-Tap Clean Snapshot", d: "Capture the exact comic scene cleanly without toolbars or floating buttons straight to Pictures/MangZenn with an instant Share button." },
          { t: "Smart Auto-Failover Mirror", d: "Automatically switches to healthy backup sources when a chapter or image fails to load, keeping a single history entry." },
          { t: "Erase Gesture & Hidden Images", d: "Rub side-to-side over repeated promo banners to hide matching images across chapters and backups." },
          { t: "Native JPEG XL (.jxl)", d: "Full .jxl rendering inside the reader, covers, chapter downloads, and local CBZ archives." },
          { t: "E-Ink & Foldable Ready", d: "Dedicated E-Ink contrast tuning and automatic double-page split handling for wide screens." },
          { t: "Auto Mode Detection", d: "Automatically selects continuous scroll for webtoons and RTL pages for traditional manga." },
        ],
      },
    },
    sources: {
      id: {
        badge: "SOURCES & GENRES",
        heading: "900+ Sumber Aktif, OTA Update, & Preset BL/GL",
        summary: "Jelajahi katalog Indonesia, Inggris, dan multilingual dalam satu aplikasi lengkap dengan sumber bawaan KomikBL dan pembaruan parser OTA.",
        points: [
          { t: "Sumber Bawaan KomikBL", d: "Akses langsung katalog KomikBL Indonesia (BL, Yaoi, Yuri/GL) lengkap dengan filter status dan urutan." },
          { t: "Filter Explore Yuri/GL & Yaoi/BL", d: "Pemetaan tag kanonik mencocokkan Yuri, GL, Girls' Love, Shoujo Ai, Yaoi, BL, Boys' Love, dan Shounen Ai." },
          { t: "Preset Sumber Otomatis", d: "Preset Yuri / GL (ID & EN) dan Yaoi / BL (ID & EN) siap pakai sejak pertama kali aplikasi dibuka." },
          { t: "Alternatif & Ganti Sumber", d: "Cari sumber alternatif instan jika komik tidak tersedia dan perbaiki parser rusak lewat OTA update." },
        ],
      },
      en: {
        badge: "SOURCES & GENRES",
        heading: "900+ Active Sources, OTA Updates & BL/GL Presets",
        summary: "Browse Indonesian, English, and global catalogs in one APK with built-in KomikBL support and signed OTA parser updates.",
        points: [
          { t: "Built-In KomikBL Source", d: "Direct access to Indonesian BL, Yaoi, and Yuri/GL titles with genre, status, and sort filters." },
          { t: "Explore BL & GL Alias Matching", d: "Canonical tag matching links Yuri/GL/Girls' Love/Shoujo Ai and Yaoi/BL/Boys' Love/Shounen Ai." },
          { t: "Pre-Configured ID & EN Presets", d: "Ready-to-use Yuri / GL (ID & EN) and Yaoi / BL (ID & EN) presets seeded automatically on startup." },
          { t: "Alternatives & Source Switching", d: "Quickly replace unavailable manga sources or update broken parsers without reinstalling the APK." },
        ],
      },
    },
    feed: {
      id: {
        badge: "FEED & TRACKING",
        heading: "Update Otomatis Saat Aplikasi Dibuka & Sinkronisasi Tracker",
        summary: "Tidak perlu lagi menekan tombol Update manual setiap membuka MangZenn. Chapter baru terdeteksi otomatis dengan jeda cerdas.",
        points: [
          { t: "Auto-Update Saat Buka Aplikasi", d: "Cek chapter baru otomatis begitu MangZenn dibuka dengan cooldown 30 menit dan toggle di Settings." },
          { t: "Reading Streak, Target Harian & Recap", d: "Pantau streak hari beruntun, target baca harian, genre favorit, serta bagikan kartu visual MangZenn Recap." },
          { t: "For You & Top 100 Explore", d: "Rekomendasi berdasarkan riwayat baca, daftar Top 100 harian/mingguan/bulanan, serta tombol Tidak Tertarik." },
          { t: "Sinkronisasi Multi-Tracker", d: "Hubungkan progres baca langsung dengan AniList, MyAnimeList, Shikimori, dan Kitsu." },
          { t: "Feed Geser & Kelola Favorit", d: "Usap item Feed untuk menghapus cepat, sematkan favorit penting ke atas, dan urutkan dengan mudah." },
        ],
      },
      en: {
        badge: "FEED & TRACKING",
        heading: "Auto-Update on Launch & Multi-Tracker Sync",
        summary: "Skip tapping manual refresh every time. MangZenn automatically checks tracked manga on launch and tracks your reading streaks and daily goals.",
        points: [
          { t: "Auto-Check on App Open", d: "Checks tracked favorites and history quietly on foreground open with a 30-minute cooldown and Settings toggle." },
          { t: "Reading Streak, Goal & Recap", d: "Track consecutive reading days, daily reading goals, top genres/sources, and share crisp MangZenn Recap cards." },
          { t: "For You & Top 100 Charts", d: "Personalized picks, Day/Week/Month Top 100 charts, and one-tap Not Interested filtering with Undo." },
          { t: "Tracker Sync Integrations", d: "Keep chapters and scores synced with AniList, MyAnimeList, Shikimori, and Kitsu accounts." },
          { t: "Fast Feed & Shelf Controls", d: "Swipe-to-remove Feed items, pin top favorites, search inside library shelves, and pick custom covers." },
        ],
      },
    },
    network: {
      id: {
        badge: "NETWORK & PRIVACY",
        heading: "Tahan Blokir Jaringan & Perlindungan Privasi Penuh",
        summary: "Tetap lancar memuat halaman komik meski DNS operator membatasi akses, tanpa mengorbankan privasi riwayat baca Anda.",
        points: [
          { t: "Cloudflare DoH + Multi-Fallback", d: "DNS over HTTPS aktif default dan otomatis berpindah ke AdGuard/Google DNS jika resolusi gagal." },
          { t: "Auto Image-Proxy Self-Healing", d: "Jika gambar cover atau halaman gagal dimuat langsung, sistem mencoba memuat ulang lewat proxy wsrv.nl." },
          { t: "Mode Incognito & Kunci Biometrik", d: "Baca diam-diam tanpa menyimpan riwayat lokal serta amankan aplikasi dengan PIN atau sidik jari." },
          { t: "Cloud Auto-Sync (Drive & WebDAV)", d: "Sinkronisasi otomatis dua arah ke Google Drive pribadi atau server WebDAV tanpa kehilangan progres terbaru." },
          { t: "Backup Lokal & Telegram", d: "Ekspor dan pulihkan database favorit, pengaturan, dan daftar gambar tersembunyi kapan saja." },
        ],
      },
      en: {
        badge: "NETWORK & PRIVACY",
        heading: "Resilient Network Recovery & Local-First Privacy",
        summary: "Keep loading chapters even when carrier DNS filters block catalogs, while keeping your reading history private.",
        points: [
          { t: "Default DoH with Fallbacks", d: "Cloudflare DNS over HTTPS enabled out of the box with automatic AdGuard and Google DoH fallback." },
          { t: "Automatic Image-Proxy Recovery", d: "Direct-first image requests automatically fall back to wsrv.nl when a cover or page host is blocked." },
          { t: "Incognito & Biometric Lock", d: "Read privately without logging history and protect the app with PIN or fingerprint lock." },
          { t: "Cloud Auto-Sync (Drive & WebDAV)", d: "Automatic timestamp-safe background sync with personal Google Drive files or WebDAV servers." },
          { t: "Local & Telegram Backups", d: "Export and restore favorites, reading progress, source presets, and hidden banner rules anytime." },
        ],
      },
    },
  };

  const EXPLORE_ITEMS = [
    { title: "Eighteen's Bed", source: "KomikBL (ID)", genre: "yaoi", tagLabel: "BL / Yaoi" },
    { title: "Bloom Into You", source: "DynastyScans (EN)", genre: "yuri", tagLabel: "Yuri / Girls' Love" },
    { title: "Asumi-chan Is Interested in Lesbian Brothels", source: "YuriLab (ID)", genre: "yuri", tagLabel: "Yuri / GL" },
    { title: "Painter of the Night", source: "Mangago (EN)", genre: "yaoi", tagLabel: "Boys' Love / Yaoi" },
    { title: "Horimiya", source: "MangaDex (ID/EN)", genre: "romance", tagLabel: "Romance / Comedy" },
    { title: "Solo Leveling", source: "Kiryuu (ID)", genre: "action", tagLabel: "Action / Fantasy" },
  ];

  const SAMPLE_SOURCES = [
    { name: "KomikBL", lang: "ID", tags: ["id", "bl", "gl"], note: "BL, Yaoi, Yuri/GL (Sub Indo)" },
    { name: "YuriLab", lang: "ID", tags: ["id", "gl"], note: "Yuri & Girls' Love (Sub Indo)" },
    { name: "Kiryuu", lang: "ID", tags: ["id", "bl", "gl"], note: "Katalog Manga & Manhwa ID" },
    { name: "KomikIndo.ch", lang: "ID", tags: ["id", "bl", "gl"], note: "Manga, Manhwa & Manhua ID" },
    { name: "BacaKomik", lang: "ID", tags: ["id", "bl", "gl"], note: "Baca Komik Bahasa Indonesia" },
    { name: "WestManga", lang: "ID", tags: ["id", "gl"], note: "Katalog Manhwa & Manga ID" },
    { name: "DynastyScans", lang: "EN", tags: ["en", "gl"], note: "Arsip Utama Yuri / GL" },
    { name: "LilyManga", lang: "EN", tags: ["en", "gl"], note: "Yuri & Shoujo Ai English" },
    { name: "Mangago", lang: "EN", tags: ["en", "bl", "gl"], note: "Katalog Besar Yaoi / BL & GL" },
    { name: "YaoiScan", lang: "EN", tags: ["en", "bl"], note: "Yaoi & Boys' Love English" },
    { name: "MyReadingManga", lang: "ALL", tags: ["en", "bl"], note: "Yaoi, BL & Bara Multilingual" },
    { name: "MangaDex", lang: "ID / EN", tags: ["id", "en", "bl", "gl"], note: "Girls' Love & Boys' Love Tags" },
  ];

  let currentLang = "id";
  let currentTheme = "dark";
  let activeFeatureCat = "reader";
  let activeGenreFilter = "all";
  let activeSourceCat = "all";
  let feedCooldownActive = false;
  let feedTimerId = null;
  let loadedReleases = [];

  const htmlEl = document.documentElement;
  const metaThemeEl = document.getElementById("meta-theme-color");
  const liveStatusEl = document.getElementById("live-status");

  function announce(msg) {
    if (liveStatusEl) liveStatusEl.textContent = msg;
  }

  function applyTheme(theme) {
    currentTheme = theme === "light" ? "light" : "dark";
    htmlEl.setAttribute("data-theme", currentTheme);
    if (metaThemeEl) {
      metaThemeEl.setAttribute("content", currentTheme === "light" ? "#FAF8F5" : "#0F1117");
    }
    const toggleBtn = document.getElementById("theme-toggle");
    const labelEl = document.getElementById("theme-label");
    if (toggleBtn) toggleBtn.setAttribute("aria-pressed", currentTheme === "dark" ? "true" : "false");
    if (labelEl) {
      const key = currentTheme === "dark" ? "theme_dark" : "theme_light";
      labelEl.setAttribute("data-i18n", key);
      labelEl.textContent = I18N[currentLang][key];
    }
    try { localStorage.setItem("mangzenn_theme", currentTheme); } catch (_) {}
  }

  function applyLanguage(lang) {
    currentLang = lang === "en" ? "en" : "id";
    htmlEl.setAttribute("lang", currentLang);
    const langLabel = document.getElementById("lang-label");
    if (langLabel) langLabel.textContent = currentLang.toUpperCase();

    const dict = I18N[currentLang];
    document.querySelectorAll("[data-i18n]").forEach((el) => {
      const key = el.getAttribute("data-i18n");
      if (dict[key]) el.textContent = dict[key];
    });
    document.querySelectorAll("[data-i18n-placeholder]").forEach((el) => {
      const key = el.getAttribute("data-i18n-placeholder");
      if (dict[key]) el.setAttribute("placeholder", dict[key]);
    });

    const themeKey = currentTheme === "dark" ? "theme_dark" : "theme_light";
    const themeLabel = document.getElementById("theme-label");
    if (themeLabel) themeLabel.textContent = dict[themeKey];

    const dlBtnLabel = document.getElementById("download-label");
    const activeVer = document.getElementById("meta-version")?.textContent || "v2.3.0";
    if (dlBtnLabel) {
      dlBtnLabel.textContent = currentLang === "id" ? "Unduh APK " + activeVer : "Download APK " + activeVer;
    }

    renderFeaturePanel(activeFeatureCat);
    renderExploreList();
    renderFeedList(feedCooldownActive);
    updateFeedBannerCopy();
    try { localStorage.setItem("mangzenn_lang", currentLang); } catch (_) {}
  }

  // Mobile Menu
  const menuToggle = document.getElementById("menu-toggle");
  const mobileDrawer = document.getElementById("mobile-drawer");
  function closeMenu() {
    if (!menuToggle || !mobileDrawer) return;
    menuToggle.setAttribute("aria-expanded", "false");
    mobileDrawer.hidden = true;
  }
  if (menuToggle && mobileDrawer) {
    menuToggle.addEventListener("click", () => {
      const isOpen = menuToggle.getAttribute("aria-expanded") === "true";
      menuToggle.setAttribute("aria-expanded", String(!isOpen));
      mobileDrawer.hidden = isOpen;
    });
    mobileDrawer.querySelectorAll("a").forEach((link) => link.addEventListener("click", closeMenu));
    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape") closeMenu();
    });
  }

  // Theme & Language toggles
  document.getElementById("theme-toggle")?.addEventListener("click", () => {
    applyTheme(currentTheme === "dark" ? "light" : "dark");
  });
  document.getElementById("lang-toggle")?.addEventListener("click", () => {
    applyLanguage(currentLang === "id" ? "en" : "id");
  });

  // Copy helpers
  async function copyText(text, btn, defaultKey) {
    const dict = I18N[currentLang];
    try {
      await navigator.clipboard.writeText(text);
    } catch (_) {
      const ta = document.createElement("textarea");
      ta.value = text;
      ta.style.position = "fixed";
      ta.style.opacity = "0";
      document.body.appendChild(ta);
      ta.select();
      try { document.execCommand("copy"); } catch (_) {}
      document.body.removeChild(ta);
    }
    if (btn) {
      btn.textContent = dict.btn_copied;
      announce(dict.btn_copied + ": " + text);
      setTimeout(() => {
        btn.textContent = dict[defaultKey];
      }, 1800);
    }
  }

  document.getElementById("copy-pkg-btn")?.addEventListener("click", function () {
    copyText(PKG_ID, this, "btn_copy");
  });
  document.getElementById("share-site-btn")?.addEventListener("click", function () {
    copyText("https://cocoyiyi88.github.io/MangZenn/", this, "btn_share");
  });

  // Generic accessible tablist helper
  function setupTabs(tabSelector, onSelect) {
    const tabs = Array.from(document.querySelectorAll(tabSelector));
    tabs.forEach((tab, idx) => {
      tab.addEventListener("click", () => {
        tabs.forEach((t) => {
          t.classList.remove("is-active");
          t.setAttribute("aria-selected", "false");
          t.setAttribute("tabindex", "-1");
        });
        tab.classList.add("is-active");
        tab.setAttribute("aria-selected", "true");
        tab.removeAttribute("tabindex");
        onSelect(tab);
      });
      tab.addEventListener("keydown", (e) => {
        let nextIdx = -1;
        if (e.key === "ArrowRight") nextIdx = (idx + 1) % tabs.length;
        if (e.key === "ArrowLeft") nextIdx = (idx - 1 + tabs.length) % tabs.length;
        if (nextIdx >= 0) {
          e.preventDefault();
          tabs[nextIdx].focus();
          tabs[nextIdx].click();
        }
      });
    });
  }

  // Simulator tabs
  const statusPill = document.getElementById("sim-status-pill");
  setupTabs("[data-sim-tab]", (tab) => {
    const key = tab.getAttribute("data-sim-tab");
    document.querySelectorAll(".sim-panel").forEach((panel) => {
      const match = panel.id === "panel-" + key;
      panel.classList.toggle("is-active", match);
      panel.hidden = !match;
    });
    if (statusPill) statusPill.textContent = key.toUpperCase();
  });

  // Reader mode switcher & Erase Gesture demo
  const readerCanvas = document.getElementById("reader-canvas");
  const readerCaption = document.getElementById("reader-mode-caption");
  const readerPanelLabel = document.getElementById("reader-panel-label");
  document.querySelectorAll("[data-reader-mode]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const mode = btn.getAttribute("data-reader-mode");
      document.querySelectorAll("[data-reader-mode]").forEach((b) => b.classList.remove("is-selected"));
      btn.classList.add("is-selected");
      if (readerCanvas) readerCanvas.setAttribute("data-mode", mode);
      const mapKey = mode === "rtl" ? "reader_cap_rtl" : mode === "eink" ? "reader_cap_eink" : "reader_cap_webtoon";
      if (readerCaption) {
        readerCaption.setAttribute("data-i18n", mapKey);
        readerCaption.textContent = I18N[currentLang][mapKey];
      }
      if (readerPanelLabel) {
        readerPanelLabel.textContent = mode === "rtl" ? "RTL PAGE VIEW" : mode === "eink" ? "E-INK HIGH CONTRAST" : "WEBTOON STRIP";
      }
    });
  });

  const adBannerDemo = document.getElementById("ad-banner-demo");
  const adRemovedBar = document.getElementById("ad-removed-bar");
  document.getElementById("erase-ad-btn")?.addEventListener("click", () => {
    if (adBannerDemo) adBannerDemo.hidden = true;
    if (adRemovedBar) adRemovedBar.hidden = false;
    announce(I18N[currentLang].erase_done_msg);
  });
  document.getElementById("undo-ad-btn")?.addEventListener("click", () => {
    if (adRemovedBar) adRemovedBar.hidden = true;
    if (adBannerDemo) adBannerDemo.hidden = false;
  });

  // Explore simulator
  function renderExploreList() {
    const container = document.getElementById("explore-results");
    const noteEl = document.getElementById("explore-alias-note");
    if (!container) return;
    const keyMap = {
      all: "alias_all",
      yuri: "alias_yuri",
      yaoi: "alias_yaoi",
      romance: "alias_romance",
      action: "alias_action",
    };
    if (noteEl) noteEl.textContent = I18N[currentLang][keyMap[activeGenreFilter] || "alias_all"];

    const filtered = activeGenreFilter === "all"
      ? EXPLORE_ITEMS.slice(0, 4)
      : EXPLORE_ITEMS.filter((item) => item.genre === activeGenreFilter);

    container.innerHTML = "";
    filtered.forEach((item) => {
      const row = document.createElement("div");
      row.className = "sim-row";
      row.innerHTML =
        "<div><strong>" + item.title + "</strong><span>" + item.source + "</span></div>" +
        '<span class="sim-badge">' + item.tagLabel + "</span>";
      container.appendChild(row);
    });
  }

  document.querySelectorAll("[data-genre-filter]").forEach((btn) => {
    btn.addEventListener("click", () => {
      activeGenreFilter = btn.getAttribute("data-genre-filter") || "all";
      document.querySelectorAll("[data-genre-filter]").forEach((b) => b.classList.remove("is-selected"));
      btn.classList.add("is-selected");
      renderExploreList();
    });
  });

  // Feed simulator
  function renderFeedList(updated) {
    const list = document.getElementById("feed-sim-list");
    if (!list) return;
    const items = updated
      ? [
          { title: "Eighteen's Bed", source: "KomikBL", badge: currentLang === "id" ? "Baru: Ch. 71" : "New: Ch. 71" },
          { title: "Asumi-chan", source: "YuriLab", badge: currentLang === "id" ? "Baru: Ch. 44" : "New: Ch. 44" },
          { title: "Solo Leveling", source: "Kiryuu", badge: currentLang === "id" ? "Sudah terbaru" : "Up to date" },
        ]
      : [
          { title: "Eighteen's Bed", source: "KomikBL", badge: "Ch. 70" },
          { title: "Asumi-chan", source: "YuriLab", badge: "Ch. 43" },
          { title: "Solo Leveling", source: "Kiryuu", badge: "Ch. 200" },
        ];
    list.innerHTML = "";
    items.forEach((it) => {
      const li = document.createElement("li");
      li.className = "sim-row";
      li.innerHTML =
        "<div><strong>" + it.title + "</strong><span>" + it.source + "</span></div>" +
        '<span class="sim-badge mono">' + it.badge + "</span>";
      list.appendChild(li);
    });
  }

  function updateFeedBannerCopy() {
    const titleEl = document.getElementById("feed-state-title");
    const descEl = document.getElementById("feed-state-desc");
    const openBtn = document.getElementById("sim-open-app-btn");
    const resetBtn = document.getElementById("sim-reset-cooldown-btn");
    const dict = I18N[currentLang];
    if (!titleEl || !descEl) return;
    if (feedCooldownActive) {
      titleEl.textContent = dict.feed_done_title;
      descEl.textContent = dict.feed_done_desc;
      if (openBtn) openBtn.disabled = true;
      if (resetBtn) resetBtn.disabled = false;
    } else {
      titleEl.textContent = dict.feed_ready_title;
      descEl.textContent = dict.feed_ready_desc;
      if (openBtn) openBtn.disabled = false;
      if (resetBtn) resetBtn.disabled = true;
    }
  }

  document.getElementById("sim-open-app-btn")?.addEventListener("click", () => {
    if (feedCooldownActive) return;
    const titleEl = document.getElementById("feed-state-title");
    const descEl = document.getElementById("feed-state-desc");
    const openBtn = document.getElementById("sim-open-app-btn");
    const dict = I18N[currentLang];
    if (titleEl) titleEl.textContent = dict.feed_checking_title;
    if (descEl) descEl.textContent = dict.feed_checking_desc;
    if (openBtn) openBtn.disabled = true;

    const reducedMotion = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    clearTimeout(feedTimerId);
    feedTimerId = setTimeout(() => {
      feedCooldownActive = true;
      renderFeedList(true);
      updateFeedBannerCopy();
      announce(dict.feed_done_title);
    }, reducedMotion ? 0 : 650);
  });

  document.getElementById("sim-reset-cooldown-btn")?.addEventListener("click", () => {
    clearTimeout(feedTimerId);
    feedCooldownActive = false;
    renderFeedList(false);
    updateFeedBannerCopy();
  });

  // Sources simulator
  function renderSourcesList() {
    const grid = document.getElementById("source-results");
    const emptyEl = document.getElementById("source-empty-msg");
    const input = document.getElementById("source-search-input");
    if (!grid) return;
    const query = (input?.value || "").trim().toLowerCase();

    const filtered = SAMPLE_SOURCES.filter((src) => {
      const catOk = activeSourceCat === "all" || src.tags.includes(activeSourceCat);
      const qOk = !query || src.name.toLowerCase().includes(query) || src.note.toLowerCase().includes(query) || src.lang.toLowerCase().includes(query);
      return catOk && qOk;
    });

    grid.innerHTML = "";
    if (filtered.length === 0) {
      if (emptyEl) emptyEl.hidden = false;
      return;
    }
    if (emptyEl) emptyEl.hidden = true;
    filtered.forEach((src) => {
      const card = document.createElement("div");
      card.className = "source-pill-card";
      card.innerHTML =
        "<strong>" + src.name + " (" + src.lang + ")</strong>" +
        "<span>" + src.note + "</span>";
      grid.appendChild(card);
    });
  }

  document.getElementById("source-search-input")?.addEventListener("input", renderSourcesList);
  document.querySelectorAll("[data-source-cat]").forEach((btn) => {
    btn.addEventListener("click", () => {
      activeSourceCat = btn.getAttribute("data-source-cat") || "all";
      document.querySelectorAll("[data-source-cat]").forEach((b) => b.classList.remove("is-selected"));
      btn.classList.add("is-selected");
      renderSourcesList();
    });
  });

  // Feature deep-dive tabs
  function renderFeaturePanel(cat) {
    activeFeatureCat = cat;
    const data = FEATURE_DATA[cat]?.[currentLang] || FEATURE_DATA.reader.id;
    const badgeEl = document.getElementById("f-badge");
    const headingEl = document.getElementById("f-heading");
    const summaryEl = document.getElementById("f-summary");
    const pointsEl = document.getElementById("f-points");
    if (badgeEl) badgeEl.textContent = data.badge;
    if (headingEl) headingEl.textContent = data.heading;
    if (summaryEl) summaryEl.textContent = data.summary;
    if (pointsEl) {
      pointsEl.innerHTML = "";
      data.points.forEach((p) => {
        const li = document.createElement("li");
        li.innerHTML = "<strong>" + p.t + "</strong><span>" + p.d + "</span>";
        pointsEl.appendChild(li);
      });
    }
  }

  setupTabs("[data-feature-cat]", (tab) => {
    const cat = tab.getAttribute("data-feature-cat") || "reader";
    const showcase = document.getElementById("fpanel-view");
    if (showcase) showcase.setAttribute("aria-labelledby", tab.id);
    renderFeaturePanel(cat);
  });

  // GitHub Releases fetcher
  function formatBytes(bytes) {
    if (!bytes || bytes <= 0) return "-";
    return (bytes / (1024 * 1024)).toFixed(1) + " MB";
  }

  function formatDate(iso) {
    if (!iso) return "-";
    try {
      return new Date(iso).toLocaleDateString(currentLang === "id" ? "id-ID" : "en-US", {
        year: "numeric",
        month: "short",
        day: "numeric",
      });
    } catch (_) {
      return iso.slice(0, 10);
    }
  }

  function cleanReleaseText(raw) {
    return (raw || "")
      .split(String.fromCharCode(0x2014))
      .join(",")
      .replace(/--+/g, ",")
      .trim();
  }

  function selectRelease(index) {
    const rel = loadedReleases[index];
    if (!rel) return;
    const assets = Array.isArray(rel.assets) ? rel.assets : [];
    const apk = assets.find((a) => typeof a.name === "string" && a.name.toLowerCase().endsWith(".apk"));
    const tag = rel.tag_name || rel.name || "v2.5.1";

    const titleEl = document.getElementById("release-title");
    const metaEl = document.getElementById("release-file-meta");
    const dlBtn = document.getElementById("release-dl-btn");
    const dlLabel = document.getElementById("release-dl-label");
    const notesEl = document.getElementById("release-notes");
    const ghLink = document.getElementById("release-link");

    if (titleEl) titleEl.textContent = rel.name || "MangZenn " + tag;
    if (metaEl) {
      metaEl.textContent = apk
        ? apk.name + " | " + formatBytes(apk.size) + " | " + formatDate(rel.published_at || rel.created_at)
        : tag + " | " + formatDate(rel.published_at || rel.created_at);
    }
    if (dlBtn) dlBtn.href = apk ? apk.browser_download_url : (rel.html_url || FALLBACK_RELEASES);
    if (dlLabel) dlLabel.textContent = (currentLang === "id" ? "Unduh " : "Download ") + tag;
    if (ghLink) ghLink.href = rel.html_url || FALLBACK_RELEASES;
    if (notesEl) {
      const cleaned = cleanReleaseText(rel.body);
      notesEl.textContent = cleaned || (currentLang === "id"
        ? "Build rilis bertanda tangan resmi melalui GitHub Actions."
        : "Signed release build published via GitHub Actions.");
    }

    document.querySelectorAll(".release-pill").forEach((pill, i) => {
      pill.classList.toggle("is-selected", i === index);
      pill.setAttribute("aria-pressed", i === index ? "true" : "false");
    });
  }

  async function loadReleases() {
    const heroBtn = document.getElementById("download-btn");
    const heroLabel = document.getElementById("download-label");
    const metaVer = document.getElementById("meta-version");
    const metaSize = document.getElementById("meta-size");
    const metaDate = document.getElementById("meta-date");
    const pillsWrap = document.getElementById("release-pills");
    const notesEl = document.getElementById("release-notes");

    try {
      const res = await fetch(RELEASES_API, {
        headers: { Accept: "application/vnd.github+json" },
      });
      if (!res.ok) throw new Error("HTTP " + res.status);
      const list = await res.json();
      if (!Array.isArray(list) || list.length === 0) throw new Error("Empty");

      loadedReleases = list;
      const latest = list[0];
      const tag = latest.tag_name || latest.name || "v2.5.1";
      const assets = Array.isArray(latest.assets) ? latest.assets : [];
      const apk = assets.find((a) => typeof a.name === "string" && a.name.toLowerCase().endsWith(".apk"));

      if (metaVer) metaVer.textContent = tag;
      if (metaDate) metaDate.textContent = formatDate(latest.published_at || latest.created_at);
      if (metaSize) metaSize.textContent = apk ? formatBytes(apk.size) : "GitHub APK";
      if (heroBtn) heroBtn.href = apk ? apk.browser_download_url : (latest.html_url || FALLBACK_RELEASES);
      if (heroLabel) {
        heroLabel.textContent = (currentLang === "id" ? "Unduh APK " : "Download APK ") + tag;
      }

      if (pillsWrap) {
        pillsWrap.innerHTML = "";
        list.forEach((rel, idx) => {
          const btn = document.createElement("button");
          btn.type = "button";
          btn.className = "release-pill mono" + (idx === 0 ? " is-selected" : "");
          btn.textContent = rel.tag_name || rel.name || ("#" + (idx + 1));
          btn.setAttribute("aria-pressed", idx === 0 ? "true" : "false");
          btn.addEventListener("click", () => selectRelease(idx));
          pillsWrap.appendChild(btn);
        });
      }
      selectRelease(0);
    } catch (_) {
      if (metaSize) metaSize.textContent = "GitHub Releases";
      if (metaDate) metaDate.textContent = "cocoyiyi88/MangZenn";
      if (heroBtn) heroBtn.href = FALLBACK_RELEASES;
      if (notesEl) {
        notesEl.textContent = currentLang === "id"
          ? "Buka halaman GitHub Releases untuk mengunduh APK MangZenn bertanda tangan terbaru dan melihat daftar perubahan."
          : "Visit the GitHub Releases page to download the latest signed MangZenn APK and view release notes.";
      }
    }
  }

  // Initialize saved preferences
  let savedTheme = "dark";
  let savedLang = "id";
  try {
    savedTheme = localStorage.getItem("mangzenn_theme") || "dark";
    savedLang = localStorage.getItem("mangzenn_lang") || (navigator.language && navigator.language.startsWith("en") ? "en" : "id");
  } catch (_) {}

  applyTheme(savedTheme);
  renderSourcesList();
  applyLanguage(savedLang);
  loadReleases();
})();
