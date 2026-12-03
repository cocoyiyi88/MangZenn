<div align="center">

<img src="./docs/assets/icon.svg" alt="MangZenn" width="112" height="112" />

# MangZenn

**An open-source Android manga &amp; webtoon reader built for speed, privacy, and customization.**

[![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-F43F5E?style=flat-square&logo=android&logoColor=white)](https://cocoyiyi88.github.io/MangZenn/)
[![Latest Release](https://img.shields.io/github/v/release/cocoyiyi88/MangZenn?style=flat-square&color=BE123C)](https://github.com/cocoyiyi88/MangZenn/releases/latest)
[![Build APK](https://img.shields.io/github/actions/workflow/status/cocoyiyi88/MangZenn/build-release.yml?style=flat-square&label=build)](https://github.com/cocoyiyi88/MangZenn/actions/workflows/build-release.yml)
[![License: GPL-3.0](https://img.shields.io/github/license/cocoyiyi88/MangZenn?style=flat-square)](./LICENSE)

[**Download &amp; Showcase Website**](https://cocoyiyi88.github.io/MangZenn/) &bull; [**Latest Releases**](https://github.com/cocoyiyi88/MangZenn/releases)

</div>

---

## Features (v2.4.0)

- **1-Tap Reader Snapshot**: Capture the exact comic scene currently on screen (clean without reader bars or status UI) straight to Gallery (`Pictures/MangZenn`) with instant Share via floating reader button, toolbar control, or configurable Tap Action.
- **Auto-Update Feed on App Open**: Automatically checks tracked favorites and history for new chapters whenever you open MangZenn (with a 30-minute cooldown and a toggle in **Settings &rarr; New chapters**).
- **Yuri/GL &amp; Yaoi/BL Support**: Dedicated **Yuri**, **GL**, **Yaoi**, and **BL** genre filters in Explore with canonical cross-source tag alias matching (`Girls' Love`, `Shoujo Ai`, `Boys' Love`, `Shounen Ai`), built-in Indonesian **KomikBL** (`komikbl.com`) source, and pre-configured **Yuri / GL (ID &amp; EN)** &amp; **Yaoi / BL (ID &amp; EN)** Source Presets.
- **Resilient Network &amp; Auto-Recovery**: Cloudflare DNS over HTTPS enabled out-of-the-box with automatic AdGuard/Google DoH fallback, plus direct-first image loading with automatic `wsrv.nl` proxy self-healing when a cover or page host is blocked.
- **Auto-Updating OTA Manga Sources**: 900+ active sources (including Indonesian catalogues &amp; legacy backup source aliases) with signed OTA parser bundle updates without waiting for an app update.
- **Erase Gesture &amp; Hidden Images**: Rub side-to-side over repeated ads/banners in the reader to hide them permanently across chapters &amp; backups, with a Hidden Images manager in Reader Settings.
- **For You &amp; Top 100 Explore**: Dedicated **For You** ("Because you read" + personalized picks) and **Top 100** (Day / Week / Month) tabs, plus one-tap **Not Interested** (thumbs-down with Undo).
- **Opt-In Community Features**: Comments, ratings, reply notifications, cross-source smart Suggestions &amp; Related rows, and popular source reliability ranking (key-based, no email/password).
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

## License

**MangZenn** is open-source software licensed under the **GNU General Public License v3.0** (see [LICENSE](./LICENSE) for details).
