# Maintainer guide for AI assistants

This repo is **Shishir1035/CloudStreamX**, an independent project derived from `recloudstream/cloudstream` (GPL-3.0).
It is a standalone GitHub repo (detached from the fork network so it is searchable), not a GitHub fork.
Purpose: "CloudStreamX: CloudStream for all your devices". The fork adds a native **Linux/Windows desktop app**
(`desktopApp/`, Compose Desktop + mpv) and a few Android tweaks, and keeps pulling in upstream features.
Credit to the upstream team stays in the README. The fork has its **own version numbers** (`vMAJOR.MINOR.PATCH`),
independent of upstream's.

## Naming
User-visible name is **CloudStreamX** (Android label, desktop UI, Windows shortcuts, release asset names). Internal
identifiers were deliberately NOT renamed to avoid breaking data dirs, installers and extension compatibility:
Android `applicationId` `com.lagradost.cloudstream3`, Kotlin packages, desktop `packageName`/app folder `CloudStream`,
`AppDirs` data dir, `.deb` package name `cloudstream`. Do not rename them without asking.

## Branches and remotes
- `dev`: all work happens here. The user builds and tests locally from `dev`.
- `main` (default): released code only. Merge `dev` into `main` (fast-forward) when ready, then tag the release on `main`.
- No `master` mirror. Upstream syncs go on a `sync/upstream-YYYYMMDD` branch, merged into `dev` first, never straight into `main`.
- `origin` = Shishir1035/CloudStreamX (SSH host alias `mygithub`). `upstream` = recloudstream/cloudstream, fetched with `--no-tags`.
- Never push to `upstream`. Upstream tags are not copied into the fork.

## Syncing upstream (do this with the user, not silently)
1. `git status` must be clean. `git fetch upstream`.
2. Show the user what is new: `git log --oneline dev..upstream/master` and `git diff --stat dev...upstream/master`.
   **Ask which changes they want** (all, or a subset to cherry-pick). Default is a full merge.
3. Work on a branch: `git switch -c sync/upstream-YYYYMMDD`. Full merge: `git merge upstream/master`.
   Subset: `git cherry-pick <sha>...`.
4. Conflicts: never blindly take "theirs" or "ours". For each conflicted file read both sides, keep upstream's
   change AND the fork's change, and tell the user what you decided. If the intent is unclear, ask.
   A clean textual merge can still break things: always build (below).
5. Build/verify, then merge the sync branch into `dev`, push, and delete the branch.
6. If upstream changed a dependency (`gradle/libs.versions.toml`), the first build needs network (no `--offline`).

### Files the fork modified in upstream code (most likely to conflict)
`app/build.gradle.kts` (per-ABI APK splits, `appVersion`/`appVersionCode` overrides),
`app/.../MainActivity.kt`, `ui/library/LibraryFragment.kt`, `ui/settings/SettingsGeneralScreen.kt`
(Favorites rail item, resume-last-played switch), `activity_main*.xml`, `mobile_navigation.xml`,
`donottranslate-strings.xml`, `strings.xml`, `gradle/libs.versions.toml`,
`desktopApp/build.gradle.kts` + `Main.kt`, `shared/build.gradle.kts`, `shared/.../DevicePreferenceStore.kt`.
Upstream workflows in `.github/workflows/` were deleted on purpose (they need upstream secrets); if upstream edits
one, keep it deleted. `README.md` is entirely the fork's: keep ours on conflict.
`desktopApp/src/**` is fork-only code (about 150 files); upstream only ships a stub there.
Shared contracts to re-check after every sync: `shared/` interfaces and the `library` provider API,
because the desktop app implements/consumes them.

## Build and verify (low-RAM machine: the user's PC freezes with default Gradle settings)
Always pass limits: `--max-workers=1 -Dorg.gradle.jvmargs=-Xmx2500m -Pkotlin.compiler.execution.strategy=in-process`.
- Compile check: `./gradlew :desktopApp:compileKotlinJvm :app:compileStableDebugKotlin <limits>`
- Desktop run: `./gradlew :desktopApp:run`; packages: `:desktopApp:packageLinuxDeb`, `:desktopApp:packageWindowsInstaller`
  (Windows installer is cross-built on Linux; MSI needs Windows + WiX).
- Android: `:app:assembleStableRelease` gives unsigned per-ABI APKs; CI signs them.
- `:desktopApp:compileKotlin` is ambiguous: use `compileKotlinJvm`.

## Releasing
Releases are built by GitHub Actions, never by hand.
- Tag on `main` only: `git tag vX.Y.Z && git push origin vX.Y.Z`, or Actions -> Release -> Run workflow with a version.
- Builds signed APKs (arm64-v8a, armeabi-v7a), `.deb`, Windows `Setup-x64.exe`, `SHA256SUMS.txt` and publishes them.
- Pick the next version with the user (patch for fixes/syncs, minor for features). Do not reuse tags.
- Workflows: `release.yml` (tags + manual), `ci.yml` (manual only), `sync-upstream.yml` (manual only). They are
  manual on purpose to save free Actions minutes: do not add push/PR/schedule triggers without asking.

## Secrets and safety
- Signing key lives in GitHub Actions secrets `KEYSTORE_B64` and `KEYSTORE_PASSWORD` (alias `release`).
  The user keeps a local copy outside this repo. Never commit keys, passwords, `local.properties` or `.env` files.
- Commits: no AI attribution lines. Ask before pushing tags, force-pushing, or deleting branches/releases.

## Known gaps
No README screenshots yet; Windows build untested on real hardware and unsigned (SmartScreen warns);
cross-device sync (resume on another device) is planned, not built.
