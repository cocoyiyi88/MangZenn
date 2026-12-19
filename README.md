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

## Features (v2.6.0)

- **Hybrid On-Screen Bubble Translation (OCR + Translate Overlay)**: On-device ML Kit text recognition (Latin, Japanese, Korean via unbundled Play Services models to keep the APK lightweight) paired with fast cloud translation and automatic speech-bubble color sampling, rounded pill overlays, auto-fit typography, tap-for-detail dialog, and instant peek-original toggle.
- **Dead-CDN Page Recovery & Multi-Tier Mirror Failover**: Automatically detects broken image hosts (HTTP 5xx/DNS errors), skips dead-CDN mirrors via live image reachability probes, matches multi-title and article-variant mirrors across enabled, disabled, and multilingual sources, and atomically swaps the full chapter page list when a mirror has a different slice count.
- **Animated MangZenn Launch Transition**: Custom kinetic **MZ** crimson monogram splash animation paired with a zoom-through launch transition into the main library.

- **Smart Reader Auto-Failover Mirror**: Automatically falls back to healthy alternative sources in your active preset or same language when chapter details, chapter lists, or page images fail to load inside the reader (including automatic suffix matching for localized titles), keeping your history anchored to a single entry.
- **Updated Indonesian Catalog Compatibility**: Includes updated built-in parsers for **ShiroDoujin** (`shirodoujin.com`) and **KomikBL** (`komikbl.com`), cleaner Multi-Source Search sorting that keeps valid results above failing sources and suppresses empty `NotFound` noise.
- **Cloud Auto-Sync (Google Drive & WebDAV)**: Automatically merges and syncs reading progress, favorites, categories, bookmarks, stats, filters, and hidden images via personal Google Drive files or WebDAV servers (Nextcloud, Synology NAS, Koofr) with timestamp-safe conflict resolution.
- **Reading Streak, Daily Goal & MangZenn Recap**: Track consecutive reading streaks, configure daily reading targets, inspect favorite genres/hours/sources, and export a 1080x1350 shareable **MangZenn Recap** card.
- **1-Tap Reader Snapshot**: Capture the clean comic viewport directly (without the floating button, toolbars, or status UI) straight to Gallery (`Pictures/MangZenn`) with instant Share via floating reader button, toolbar control, or Tap Grid action.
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
