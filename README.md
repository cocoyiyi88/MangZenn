<div align="center">

<img src="./docs/assets/icon.svg" alt="MangZenn" width="112" height="112" />

# MangZenn

**An open-source Android manga &amp; webtoon reader based on Kotatsu &amp; Kotatsu-Redo.**

[![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-F43F5E?style=flat-square&logo=android&logoColor=white)](https://cocoyiyi88.github.io/MangZenn/)
[![Latest Release](https://img.shields.io/github/v/release/cocoyiyi88/MangZenn?style=flat-square&color=BE123C)](https://github.com/cocoyiyi88/MangZenn/releases/latest)
[![Build APK](https://img.shields.io/github/actions/workflow/status/cocoyiyi88/MangZenn/build-release.yml?style=flat-square&label=build)](https://github.com/cocoyiyi88/MangZenn/actions/workflows/build-release.yml)
[![License: GPL-3.0](https://img.shields.io/github/license/cocoyiyi88/MangZenn?style=flat-square)](./LICENSE)

[**Download &amp; Showcase Website**](https://cocoyiyi88.github.io/MangZenn/) &bull; [**Latest Releases**](https://github.com/cocoyiyi88/MangZenn/releases)

</div>

---

## Features (v2.0.0 — Rebased on Kotatsu-Redo 9.8.7)

- **Auto-Updating OTA Manga Sources**: Powered by `kotatsu-parsers-redo` with 900+ maintained sources (including Indonesian catalogues) and signed OTA parser bundle updates without waiting for an app update.
- **Erase Gesture &amp; Hidden Images**: Rub side-to-side over repeated ads/banners in the reader to hide them permanently across chapters &amp; backups, with a Hidden Images manager in Reader Settings.
- **New Explore Experience**: Dedicated **For You** ("Because you read" + personalized picks) and **Top 100** (Day / Week / Month) tabs, plus one-tap **Not Interested** (thumbs-down with Undo).
- **Opt-In Community Features**: Comments, ratings, reply notifications, cross-source smart Suggestions &amp; Related rows, and 🔥 popular source reliability ranking (key-based, no email/password).
- **JPEG XL (`.jxl`) &amp; E-Ink Reader**: Full `.jxl` support in reader, covers, downloads, and local CBZ archives, alongside E-Ink mode, optimized double-page reading, and Webtoon/RTL/LTR modes.
- **Source Presets &amp; Better Library Controls**: Custom source presets for search/alternatives, pin favorites to top, filter favorites/history via search, Smart Cover Picker, Replace Source, and Unavailable-Manga Alternatives dialog.
- **Expressive Material 3 + MangZenn Crimson**: Signature Crimson dark/light theme, Expressive UI mode, floating navigation bar option, pure-black AMOLED mode, swipe-to-delete feed notifications, and NSFW-safe launcher shortcuts.
- **Tracking, Sync &amp; Security**: AniList, MyAnimeList, Shikimori, and Kitsu sync, password/biometric lock, improved silent Cloudflare handling, and verified GitHub Releases auto-updater.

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
- Android SDK (`compileSdk 37`, `build-tools 35.0.0`)

```bash
git clone https://github.com/cocoyiyi88/MangZenn.git
cd MangZenn
./gradlew assembleRelease
```

To sign a release build locally, provide `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, and `SIGNING_KEY_PASSWORD` environment variables.

---

## Attribution &amp; License

**MangZenn** is a personal remake/fork built upon [KotatsuApp/Kotatsu](https://github.com/KotatsuApp/Kotatsu) and [Kotatsu-Redo/Kotatsu-Redo](https://github.com/Kotatsu-Redo/Kotatsu-Redo).
All source code is licensed under the **GNU General Public License v3.0** — see [LICENSE](./LICENSE) for details.
