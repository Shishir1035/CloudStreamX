<p align="center"><img src=".github/images/banner.svg" alt="CloudStreamX for all your devices" width="100%"/></p>

<p align="center">
  <a href="https://github.com/Shishir1035/CloudStreamX/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Shishir1035/CloudStreamX?style=for-the-badge&color=7c3aed"/></a>
  <a href="https://github.com/Shishir1035/CloudStreamX/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/Shishir1035/CloudStreamX/total?style=for-the-badge&color=0ea5e9"/></a>
  <a href="https://github.com/Shishir1035/CloudStreamX/actions/workflows/ci.yml"><img alt="CI" src="https://img.shields.io/github/actions/workflow/status/Shishir1035/CloudStreamX/ci.yml?branch=main&style=for-the-badge&label=CI"/></a>
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/github/license/Shishir1035/CloudStreamX?style=for-the-badge"/></a>
</p>

<p align="center">
  <b>🤖 Android</b> · <b>📱 Tablet</b> · <b>🐧 Linux</b> · <b>🪟 Windows</b><br/>
  One extension-based media center, now on every screen you own.
</p>

> ⚠️ **No video sources are included.** Like the project it is built on, the app ships without any content; you add extensions yourself. Please don't use extensions that host copyrighted media.

## What is CloudStreamX?

CloudStreamX is an independent project built on [CloudStream](https://github.com/recloudstream/cloudstream) by the reCloudStream team. It keeps everything that makes CloudStream great (the extension system, no ads, no tracking) and adds a **native desktop app for Linux and Windows** plus Android improvements. It tracks upstream releases, so new upstream features land here too.

## 🖥️ Desktop app for Linux & Windows

The desktop app shares the same provider and extractor library as Android, so the same extensions work.

| | |
|---|---|
| 🧩 **Extensions** | Add repositories, install and update extensions from inside the app |
| 🔎 **Catalog & search** | Browse and search every installed provider |
| ⭐ **Favorites & history** | Pick up where you left off |
| 🎬 **Playback** | Powered by [mpv](https://mpv.io): bundled on Windows, system mpv on Linux |
| ⬇️ **Downloads** | Built-in downloader, including HLS |
| 🎨 **Themes** | Light and dark |

## 📱 Android improvements

- **Favorites** entry in the navigation rail
- Optional **resume of the last played title**
- **One APK per ARM ABI** (`arm64-v8a`, `armeabi-v7a`): smaller downloads than a universal APK
- Everything from upstream, merged regularly (for example libass subtitle rendering and automatic fallback to the next link when a stream fails)

## ⬇️ Download

Grab the latest build from the **[Releases page](https://github.com/Shishir1035/CloudStreamX/releases/latest)**.

| Platform | File | Install |
|---|---|---|
| Android (most phones) | `CloudStreamX-v<version>-arm64-v8a.apk` | Open it and allow installs from this source |
| Android (older 32-bit) | `CloudStreamX-v<version>-armeabi-v7a.apk` | Same |
| 🐧 Debian / Ubuntu | `cloudstreamx_<version>-1_amd64.deb` | `sudo apt install ./cloudstreamx_*.deb` (also needs `mpv`) |
| 🪟 Windows 10/11 (64-bit) | `CloudStreamX-v<version>-Setup-x64.exe` | Run the installer (per-user, no admin needed) |

Every release lists SHA-256 checksums so you can verify downloads. **Note:** the Windows installer is not code-signed, so SmartScreen shows a warning; choose *More info → Run anyway*. Android APKs are signed with CloudStreamX's own key, so they can't update the official CloudStream app (and vice versa). Existing CloudStream extensions and repositories keep working.

## 🔏 Code signing policy

See [CODE_SIGNING_POLICY.md](CODE_SIGNING_POLICY.md) for how releases are built and signed, who approves them, and our privacy statement.

## 🗺️ Roadmap

- [ ] **Cross-device sync**: start a movie on your phone and resume it on your PC (watch progress, favorites and history)
- [ ] macOS build
- [ ] Code-signed Windows installer
- [ ] Embedded desktop player

Ideas and bug reports are welcome in [Issues](https://github.com/Shishir1035/CloudStreamX/issues).

## 🛠️ Build from source

Requires JDK 17.

```bash
./gradlew :app:assembleStableRelease              # Android APKs (unsigned)
./gradlew :desktopApp:run                         # run the desktop app
./gradlew :desktopApp:packageLinuxDeb             # Linux .deb
./gradlew :desktopApp:packageWindowsInstaller     # Windows installer (cross-built on Linux)
```

Releases are built by GitHub Actions: pushing a tag like `v1.0.0` builds, signs and publishes everything.

## 🙏 Credits

This project would not exist without the **[reCloudStream team and all CloudStream contributors](https://github.com/recloudstream/cloudstream/graphs/contributors)**. Please support the original project, read its [documentation](https://recloudstream.github.io/csdocs/), and see the [original README](https://github.com/recloudstream/cloudstream#readme) for extension development and general information. Desktop playback uses [mpv](https://mpv.io).

## 📄 License

[GPL-3.0](LICENSE), inherited from CloudStream. CloudStreamX is not affiliated with or endorsed by the reCloudStream team. Per upstream's stance, the project does not provide or endorse any copyrighted content; see their [DMCA statement](https://github.com/recloudstream).
