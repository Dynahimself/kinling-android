# Kinling Android: agent guide

Native Kotlin + Jetpack Compose Android client (`dev.dyna.kinling`, `minSdk 26`) for co-parenting growing animal-kids with a self-hosted `kinling-server`. Supports Android phones, Waydroid desktop windows, Android home-screen widgets, and Obtainium releases. Protocol contract is in [docs/protocol.md](docs/protocol.md).

**Only the coordinator edits this file.** Workers and auditors: end your handoff with an `AGENTS.md updates` list, or `none`.

## File map

Main code lives under `app/src/main/kotlin/dev/dyna/kinling/`, tests under `app/src/test/kotlin/dev/dyna/kinling/`.

| Path | What is there |
| --- | --- |
| `docs/protocol.md` | Authoritative REST + WebSocket + domain enum contract matching `kinling-server` |
| `docs/screenshots/` | 5 neutral README renders synced from `app/build/screenshots/` (`nursery_live_portrait`, `minigame_portrait`, `scrapbook_notes_portrait`, `nursery_live_landscape`, `widget_preview_themes`) |
| `KinlingApp.kt`, `MainActivity.kt`, `Host.kt` | App entry, widget deep-link handling, Waydroid/wide-window runtime detection |
| `ui/theme/` | `Palette.kt` (ONLY place defining raw colors & `Pigment`; 3 cozy themes: `STORYBOOK`, `STICKERBOOK`, `COTTAGE`, WCAG `legible()`), `KinlingTheme.kt`, `Type.kt` (Fraunces + Nunito) |
| `art/` | Procedural Canvas illustration engine (`KinlingArt.kt`, `SpeciesTraits.kt`, `AccessoryArt.kt`, `RoomArt.kt`, `Sketch.kt`, `ArtClock.kt`) — 10 species × 6 coats × 5 stages × 10 moods × 10 poses × 10 accessories × 4 rooms × 4 daylights × 3 themes; zero steady-state allocations; reusable offscreen on `android.graphics.Canvas` |
| `audio/` | `PcmPlayer.kt` (Waydroid-safe static `AudioTrack`, no SoundPool/MediaCodec) and `CozySynth.kt` |
| `net/` | `Models.kt`, `Wire.kt` (R8-safe `org.json` codecs including v1.1 `Keepsake`, `KidPromise`, `CoParentHighlight`, `KidWorld` with v1.0 backwards compatibility), `KinlingApiClient.kt` (URL normalization, 75s care/hatch read timeout with zero auto-retries, clean FastAPI error parsing), `KinlingSocketClient.kt` (WS live sync with backoff & 401/403 terminal `Unauthorized`) |
| `data/` | `KinlingStore.kt` (local session, prefs, offline shared nursery & widget cache; memories are never cached offline), `Catalog.kt` (live `/api/v1/catalog` with exact server fallback bundled in `app/src/main/assets/catalog.json`) |
| `ui/` | `KinlingRoot.kt`, `Components.kt` (including family doodles `Sketch.keepsake`), `Family.kt` (live household state, WS echo protection), `Details.kt`, `connect/Connect.kt`, `adopt/AdoptScreen.kt`, `nursery/` (`Nursery.kt`, `Drawers.kt`, `Games.kt` — 3 playable mini-games: Peek-a-Boo, Block Tower, Star Catch), `scrapbook/` (`Scrapbook.kt` open-family Memories with parent filters, Fridge Notes, Journal; `World.kt` Promises & Plans with Undo, Keepsake Box, Play & Co-Parent Highlights), `settings/Settings.kt` |
| `widget/` | `KinlingWidgetProvider.kt` (`AppWidgetProvider` + `NetworkType.CONNECTED` periodic `WorkManager` refresh + `Face.digest` skip), `WidgetRenderer.kt` (offscreen Bitmap renderer across all 3 themes) |
| `app/src/test/` | 11 test suites (`ArtClockTest`, `ArtGalleryScreenshotTest`, `FamilyInteractionTest`, `OnboardingTest`, `OpenFamilyTest`, `PaletteTest`, `PlayTest`, `ProtocolTest`, `ScreensScreenshotTest`, `StoreTest`, `WidgetRefreshTest`) plus shared `ActivityHarness.kt` |
| `scripts/build.sh` | Remote SSH Android build/test/APK verify (`BUILD_HOST`), sealed keystore on build host, syncs `app/build/` back |
| `flake.nix`, `nix/` | Waydroid desktop launcher flake & wrapper (`apkHash` pinned to signed release APK; supports local APK override for pre-release testing) |

## Build and test

Builds run on an x86_64 host with Android SDK, JDK 21, and Gradle 9.5 (or remotely via `BUILD_HOST=<host> ./scripts/build.sh`).

```bash
gradle testDebugUnitTest assembleDebug                              # local SDK host
BUILD_HOST=<host> ./scripts/build.sh                                # remote full tests + debug & signed release APK
BUILD_HOST=<host> ./scripts/build.sh compileDebugKotlin             # fast compile check
BUILD_HOST=<host> ./scripts/build.sh testDebugUnitTest --tests '*OpenFamilyTest*'
```

- Test results: `app/build/test-results/`. Rendered screenshots: `app/build/screenshots/`.
- Always inspect rendered screenshots (`read_file`) after any UI or art change.
- Release signing key lives only on the signing host (`~/.config/kinling/release.jks`, sealed via `systemd-creds --user --name=kinling`). Never copy, regenerate, or commit it.

## Hard rules

- **NO Mocha / dev / dark terminal aesthetic**: All 3 user-selectable themes (**Storybook**, **Stickerbook**, **Cottage**) live exclusively in `ui/theme/Palette.kt`, with bright/warm cozy palettes and automated contrast verification (`PaletteTest`). Raw colors outside `Palette.kt` are forbidden.
- **Discrete selectors only — ZERO sliders**: Every setting and control uses discrete chips/buttons/segmented pickers.
- **Standalone & neutral product**: Fixtures, screenshots, and `README.md` use only neutral demo names (`Alex`/`Sam`, `Papa`/`Mama`) and generic RFC 6598 IP examples (`100.64.0.1:8420`). Zero personal details, provider/model names, or private IPs.
- **Waydroid-first compatibility**: Bypass `SoundPool` and `MediaCodec` on Waydroid (`PcmPlayer.kt` static `AudioTrack`). Keep `nosensor` and `configChanges` in manifest. Support wide/landscape Waydroid windows with an adaptive side-rail layout (verified by landscape Robolectric tests).
- **Zero idle frame burn & zero draw allocations**: Pause `ArtClock`, mini-game clocks, and timers (`repeatOnLifecycle(RESUMED)`) when covered, unfocused, backgrounded, or Motion != `LIVELY`. Cache `Paint`/`Shader`/`Path` outside `draw()`.
- **Widget efficiency**: Publish widget bitmaps ONLY through `Widgets.publish` / `Widgets.refresh` (which skip unchanged pictures via `Face.digest`); use `force = true` only for launcher or user requests. Any new field that changes widget visuals MUST be included in `Face`. Keep `androidx.work:work-testing` matched to `work-runtime-ktx`.
- **Open-family attribution & v1.0 compatibility**: Memories are attributed per parent and open to the whole household (not cached offline); keep `fridge_note` WebSocket filtering on `target_parent_id == me.id`. Keep v1.0 servers working: all v1.1 fields default cleanly, and a `/world` 404 hides the new sections without an error banner.
- **Traps**: Portrait Nursery reserves 571dp for controls when sizing the stage (adjust if adding rows); `day()` uses a non-breaking space (`"Dec\u00a029"`).
- **K&R same-line braces everywhere**. Zero ads, zero analytics, zero third-party telemetry.
- **Persisted enum names & ProGuard**: Never rename wire/saved enum names; keep `dev.dyna.kinling.net.**`, `dev.dyna.kinling.widget.**`, and enums in `app/proguard-rules.pro`.
- **LLM interaction timeouts**: Use 75s read timeout on `/interact` and `/hatch`, and NEVER auto-retry after a timeout.
- **Releasing**: Raise `versionCode` & `versionName` in `app/build.gradle.kts` + `version` in `flake.nix`, run `scripts/build.sh`, copy the 5 updated README PNGs to `docs/screenshots/`, update `apkHash` in `flake.nix`, tag `vX.Y.Z`, and publish GitHub release asset `Kinling-vX.Y.Z.apk` for Obtainium.
- **No `git commit` or `git push`** by delegated workers.
