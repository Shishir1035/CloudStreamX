# Changelog

Each release's notes are taken from the section whose heading matches its version (for example `## 1.1.0`).

## 1.1.0

### Changed
- **New Android package id** `com.lagradost.cloudstreamx`. CloudStreamX now installs next to the official CloudStream app instead of clashing with it. **Existing 1.0.0 installs are not upgraded in place**: install 1.1.0 fresh (it is a separate app) and uninstall 1.0.0 when you are ready.
- The Linux package is now named `cloudstreamx` (`cloudstreamx_<version>-1_amd64.deb`).

### Fixed
- **Updates** now come from CloudStreamX releases, not the official CloudStream repository, and the app downloads the APK that matches your device (64-bit or 32-bit).
- **Resume last played on start** now also reopens the last live TV channel, not only movies and series.
