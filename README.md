<div align="center">

<img src="Incogni.png" width="160" height="160" align="center">

# Incogni

### A powerful, modern video/audio downloader for Android

[![GitHub release (latest by date)](https://img.shields.io/github/v/release/IsmeetXD/Incogni?color=black&label=Stable&logo=github)](https://github.com/IsmeetXD/Incogni/releases/latest/)
[![GitHub Repo stars](https://img.shields.io/github/stars/IsmeetXD/Incogni?style=flat&logo=github&color=%23f8e444)](https://github.com/IsmeetXD/Incogni/stargazers)
[![Supported-Sites](https://img.shields.io/badge/Sites-9cf?style=flat&label=Supported)](https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md)

</div>

## 📖 Features

- **Broad Platform Support:** Download from YouTube, Twitter, Instagram, Reddit, and thousands of other websites supported by [yt-dlp](https://github.com/yt-dlp/yt-dlp).
- **High-Speed Downloads:** Accelerated multi-connection downloading via [aria2c](https://github.com/aria2/aria2).
- **Media Conversion:** Automatically extract audio or convert video formats post-download using bundled FFmpeg.
- **IncogniTorrents (Built-in BitTorrent Client):** Full-featured torrent engine powered by [libtorrent4j](https://github.com/aldenml/libtorrent4j) supporting Magnet links, `.torrent` files, creating `.torrent` files, RSS feeds, sequential & first/last piece priority, per-file priorities, trackers, peers, piece maps, fast-resume for 50 GB+ files, and uTorrent Android compatibility.
- **GitHub OTA Updates:** Check, download, and install the latest GitHub Release directly from **Settings → Auto update**.
- **Modern UI:** Built from the ground up using Kotlin, Jetpack Compose, and **Material 3 Expressive** ([Material Design 3](https://m3.material.io/)) with a redesigned expressive Incogni icon and responsive user experience.
- **Customizable:** Wide array of settings for download formats, quality preferences, and naming templates.

## 📸 Screenshots

<div align="center">
<table>
  <tr>
    <td align="center"><img src="screenshots/queue.png" width="200" alt="Download Queue" /><br /><sub><b>Download Queue</b></sub></td>
    <td align="center"><img src="screenshots/download_sheet.png" width="200" alt="New Download Task" /><br /><sub><b>New Download Task</b></sub></td>
    <td align="center"><img src="screenshots/downloads.png" width="200" alt="Downloads" /><br /><sub><b>Downloads</b></sub></td>
    <td align="center"><img src="screenshots/incognitorrents.png" width="200" alt="IncogniTorrents" /><br /><sub><b>IncogniTorrents</b></sub></td>
    <td align="center"><img src="screenshots/settings.png" width="200" alt="Settings" /><br /><sub><b>Settings</b></sub></td>
  </tr>
</table>
</div>

## ⬇️ Download

For most devices, it is recommended to install the **arm64-v8a** version of the APK.

- Download the latest stable version from [GitHub releases](https://github.com/IsmeetXD/Incogni/releases/latest)

## 🛠 Building the Project

To build Incogni locally, you will need **JDK 21** and the latest version of Android Studio.

1. **Clone the repository:**
   ```bash
   git clone https://github.com/IsmeetXD/Incogni.git
   cd Incogni
   ```

2. **Build the APK (Fdroid Debug):**
   ```bash
   ./gradlew assembleFdroidDebug
   ```
   The compiled APK will be available in the `app/build/outputs/apk/fdroid/debug/` directory.

## 🧱 Dependencies & Credits

Incogni integrates a custom fork of `youtubedl-android` (`:library`, `:ffmpeg`, `:aria2c`, and `:common`) directly into this repository for media extraction and downloading, and builds upon the UI and architecture of Seal:

- [JunkFood02/Seal](https://github.com/JunkFood02/Seal)
- [proninyaroslav/libretorrent](https://gitlab.com/proninyaroslav/libretorrent) (Torrent feature inspiration)
- [aldenml/libtorrent4j](https://github.com/aldenml/libtorrent4j)
- [yausername/youtubedl-android](https://github.com/yausername/youtubedl-android)
- [yt-dlp/yt-dlp](https://github.com/yt-dlp/yt-dlp)

## 📃 License

This project is open-source and available under the standard open-source licenses corresponding to its upstream dependencies.

## ⭐ Star History

<a href="https://www.star-history.com/#IsmeetXD/Incogni&Date">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=IsmeetXD/Incogni&type=Date&theme=dark" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=IsmeetXD/Incogni&type=Date" />
   <img alt="Star History Chart" src="https://api.star-history.com/svg?repos=IsmeetXD/Incogni&type=Date" />
 </picture>
</a>

<div align="right">
<table><td>
<a href="#start-of-content">👆 Scroll to top</a>
</td></table>
</div>
