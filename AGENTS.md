# Kinling Android: agent guide

Native Kotlin + Jetpack Compose Android client (`dev.dyna.kinling`, `minSdk 26`) for co-parenting growing animal-kids with a self-hosted `kinling-server`. Supports Android phones, Waydroid desktop windows, Android home-screen widgets, and Obtainium releases. Protocol contract is in [docs/protocol.md](docs/protocol.md).

**Only the coordinator edits this file.** Workers and auditors: end your handoff with an `AGENTS.md updates` list, or `none`.

## File map

Planned layout (coordinator updates after each milestone):

| Path | What is there |
| --- | --- |
| `docs/protocol.md` | Authoritative REST + WebSocket + domain enum contract matching `kinling-server` |
| `app/src/main/kotlin/dev/dyna/kinling/` | App root (`KinlingApp.kt`, `MainActivity.kt`), `Host.kt` (Waydroid/landscape detection), `ui/theme/Palette.kt` (3 themes: Storybook, Stickerbook, Cottage), `art/` (procedural Canvas renderer for 10 animal-kid species × 5 growth stages × 10 moods × accessories × 4 time-of-day rooms), `audio/` (Waydroid-safe `PcmPlayer.kt` cozy synth chimes), `net/` (HTTP + WebSocket live sync client), `data/` (local cache, prefs, session store), `ui/` (Connect/Onboarding, Nursery, Activities & Mini-Games, Scrapbook & Memories, Settings), `widget/` (`KinlingWidgetProvider.kt` + Canvas bitmap renderer + `WorkManager` refresh) |
| `app/src/test/` | JUnit + Robolectric unit & visual screenshot tests (`app/build/screenshots/`) |
| `scripts/build.sh` | Remote Android build & test runner (`desktop` or `laptop` via `BUILD_HOST`, default auto-detects reachable host) |
| `flake.nix`, `nix/` | Waydroid desktop launcher flake & wrapper |

## Build and test

Builds run on an x86_64 NixOS host with Android SDK (`desktop` or `laptop`), never locally on the ARM Pi.

```bash
scripts/build.sh                                                    # full unit tests + debug & signed release APK
scripts/build.sh compileDebugKotlin                                 # fast compile check
scripts/build.sh testDebugUnitTest --tests '*PaletteTest*'          # single test class
```

- Test results: `app/build/test-results/`. Rendered screenshots: `app/build/screenshots/`.
- Always inspect rendered screenshots (`read_file`) after any UI or art change.

## Hard rules

- **NO Mocha / dev / dark terminal aesthetic**: All 3 user-selectable themes (**Storybook**, **Stickerbook**, **Cottage**) live exclusively in `ui/theme/Palette.kt`, with bright/warm cozy palettes and automated contrast verification (`PaletteTest`). Raw colors outside `Palette.kt` are forbidden.
- **Discrete selectors only — ZERO sliders**: Every setting and control uses discrete chips/buttons/segmented pickers.
- **Waydroid-first compatibility**: Bypass `SoundPool` and `MediaCodec` on Waydroid (`PcmPlayer.kt` static `AudioTrack`). Keep `nosensor` and configChanges in manifest. Support wide/landscape Waydroid windows with an adaptive side-rail layout (verified by landscape Robolectric tests).
- **Zero idle frame burn**: Pause clocks/animations when covered, backgrounded, or when Motion is set to Calm/Still.
- **K&R same-line braces everywhere**. Zero ads, zero analytics, zero third-party telemetry.
- **Persisted enum names & ProGuard**: Never rename wire/saved enum names; keep network DTOs & enums in `app/proguard-rules.pro`.
- **Signing key safety**: Release keystore lives only on the build host sealed with `systemd-creds`; never copy or commit keystores or secrets.
- **No `git commit` or `git push`** by delegated workers.
