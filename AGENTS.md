# Kinling Android: agent guide

Native Kotlin + Jetpack Compose Android client (`dev.dyna.kinling`, `minSdk 26`) for co-parenting growing animal-kids with a self-hosted `kinling-server`. Supports Android phones, Waydroid desktop windows, Android home-screen widgets, and Obtainium releases. Protocol contract is in [docs/protocol.md](docs/protocol.md).

**Only the coordinator edits this file.** Workers and auditors: end your handoff with an `AGENTS.md updates` list, or `none`.

## File map

Main code lives under `app/src/main/kotlin/dev/dyna/kinling/`, tests under `app/src/test/kotlin/dev/dyna/kinling/`.

| Path | What is there |
| --- | --- |
| `docs/protocol.md` | Authoritative REST + WebSocket + domain enum contract matching `kinling-server` |
| `KinlingApp.kt`, `MainActivity.kt`, `Host.kt` | App entry, activity lifecycle, Waydroid/wide-window runtime detection |
| `ui/theme/` | `Palette.kt` (ONLY place defining raw colors & `Pigment`; 3 cozy themes: `STORYBOOK`, `STICKERBOOK`, `COTTAGE`, WCAG `legible()`), `KinlingTheme.kt`, `Type.kt` (Fraunces + Nunito) |
| `art/` | Procedural Canvas illustration engine (`KinlingArt.kt`, `SpeciesTraits.kt`, `AccessoryArt.kt`, `RoomArt.kt`, `Sketch.kt`, `ArtClock.kt`) — 10 species × 6 coats × 5 stages × 10 moods × 10 poses × 10 accessories × 4 rooms × 4 daylights × 3 themes; zero steady-state allocations; reusable offscreen on `android.graphics.Canvas` |
| `audio/` | `PcmPlayer.kt` (Waydroid-safe static `AudioTrack`, no SoundPool/MediaCodec) and `CozySynth.kt` |
| `net/` | `Models.kt` (all protocol v1 enums & DTOs), `Wire.kt` (R8-safe `org.json` codecs), `KinlingApiClient.kt` (REST client with URL normalization & clean FastAPI error parsing), `KinlingSocketClient.kt` (WS live sync with backoff & 401/403 terminal `Unauthorized`) |
| `data/` | `KinlingStore.kt` (local session, prefs, offline shared nursery & widget cache; zero private memory caching) |
| `ui/` | `KinlingRoot.kt` (adaptive portrait bottom-nav / Waydroid landscape side-rail shell), `Components.kt`, `ui/connect/Connect.kt` (server connect, parent picker/join), `ui/adopt/AdoptScreen.kt` (interactive adoption with live Canvas preview) |
| `app/src/test/` | 7 suites: `ArtClockTest`, `ArtGalleryScreenshotTest`, `OnboardingTest`, `PaletteTest`, `ProtocolTest`, `ScreensScreenshotTest`, `StoreTest` |
| `scripts/build.sh` | Remote SSH Android build/test/APK verify (`desktop` or `laptop` via `BUILD_HOST`), sealed keystore on build host, syncs `app/build/` back |
| `flake.nix`, `nix/` | Waydroid desktop launcher flake & wrapper (`apkHash` pinned to signed release APK; supports local APK override for pre-release testing) |

## Build and test

Builds run on an x86_64 NixOS host with Android SDK (`desktop` or `laptop`), never locally on the ARM Pi.

```bash
scripts/build.sh                                                    # full unit tests + debug & signed release APK
scripts/build.sh compileDebugKotlin                                 # fast compile check
scripts/build.sh testDebugUnitTest --tests '*PaletteTest*'          # single test class
```

- Test results: `app/build/test-results/`. Rendered screenshots: `app/build/screenshots/`.
- Always inspect rendered screenshots (`read_file`) after any UI or art change.
- Release signing key lives only on the build host (`~/.config/kinling/release.jks`, sealed via `systemd-creds --user --name=kinling`). Never copy, regenerate, or commit it.

## Hard rules

- **NO Mocha / dev / dark terminal aesthetic**: All 3 user-selectable themes (**Storybook**, **Stickerbook**, **Cottage**) live exclusively in `ui/theme/Palette.kt`, with bright/warm cozy palettes and automated contrast verification (`PaletteTest`). Raw colors outside `Palette.kt` are forbidden.
- **Discrete selectors only — ZERO sliders**: Every setting and control uses discrete chips/buttons/segmented pickers.
- **Waydroid-first compatibility**: Bypass `SoundPool` and `MediaCodec` on Waydroid (`PcmPlayer.kt` static `AudioTrack`). Keep `nosensor` and `configChanges` in manifest. Support wide/landscape Waydroid windows with an adaptive side-rail layout (verified by landscape Robolectric tests).
- **Zero idle frame burn & zero draw allocations**: Pause `ArtClock` when covered, unfocused, backgrounded, or Motion != `LIVELY`. Cache `Paint`/`Shader`/`Path` outside `draw()`.
- **K&R same-line braces everywhere**. Zero ads, zero analytics, zero third-party telemetry, zero personal IPs/secrets in public repo files (use generic `100.64.0.1:8420` for example hints).
- **Persisted enum names & ProGuard**: Never rename wire/saved enum names; keep `dev.dyna.kinling.net.**` and enums in `app/proguard-rules.pro`.
- **LLM interaction timeouts**: Use ~75s read timeout on `/interact` and `/hatch`, and NEVER auto-retry after a timeout (the server may have already persisted the care action).
- **Privacy**: Filter `fridge_note` WebSocket events by `target_parent_id == me.id`; never store or broadcast another parent's private memories.
- **No `git commit` or `git push`** by delegated workers.
