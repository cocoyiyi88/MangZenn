<div align="center">

<img src="./docs/assets/icon.svg" alt="MangZenn" width="112" height="112" />

# MangZenn

**An open-source Android manga &amp; webtoon reader based on Kotatsu.**

[![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-F43F5E?style=flat-square&logo=android&logoColor=white)](https://cocoyiyi88.github.io/MangZenn/)
[![Latest Release](https://img.shields.io/github/v/release/cocoyiyi88/MangZenn?style=flat-square&color=BE123C)](https://github.com/cocoyiyi88/MangZenn/releases/latest)
[![Build APK](https://img.shields.io/github/actions/workflow/status/cocoyiyi88/MangZenn/build-release.yml?style=flat-square&label=build)](https://github.com/cocoyiyi88/MangZenn/actions/workflows/build-release.yml)
[![License: GPL-3.0](https://img.shields.io/github/license/cocoyiyi88/MangZenn?style=flat-square)](./LICENSE)

[**Download &amp; Showcase Website**](https://cocoyiyi88.github.io/MangZenn/) &bull; [**Latest Releases**](https://github.com/cocoyiyi88/MangZenn/releases)

</div>

---

## Features

- **1,200+ Manga Sources**: Powered by `kotatsu-parsers` with genre, status, demographic, and sort filters.
- **Customizable Reader**: Standard (RTL / LTR / vertical / double-page) and Webtoon modes with gesture controls, volume-key paging, and color correction.
- **Offline &amp; Local Archives**: Background chapter downloads plus full support for third-party CBZ/ZIP archives.
- **MangZenn Crimson Theme**: Material 3 design with custom Crimson dark/light palettes, dynamic color (Material You), and pure-black AMOLED mode.
- **Library &amp; Tracking**: Category-organized favorites, reading history, bookmarks, incognito mode, and AniList / MyAnimeList / Shikimori / Kitsu integration.
- **Privacy &amp; In-App Updates**: Password/biometric lock and built-in GitHub Releases updater verified with release signing fingerprint.

---

## Download

Grab the latest signed APK from:
- **Website**: https://cocoyiyi88.github.io/MangZenn/
- **GitHub Releases**: https://github.com/cocoyiyi88/MangZenn/releases/latest

Package ID: `com.cocoyiyi88.mangzenn`

---

## Building from Source

Requirements:
- JDK 17
- Android SDK (compileSdk 36, build-tools 35.0.0)

```bash
git clone https://github.com/cocoyiyi88/MangZenn.git
cd MangZenn
./gradlew assembleRelease
```

To sign a release build locally, provide `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, and `SIGNING_KEY_PASSWORD` environment variables.

---

## Attribution &amp; License

**MangZenn** is a personal remake/fork based on [KotatsuApp/Kotatsu](https://github.com/KotatsuApp/Kotatsu).
All source code is licensed under the **GNU General Public License v3.0** — see [LICENSE](./LICENSE) for details.
