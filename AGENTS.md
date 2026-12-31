# Kinling Android: agent guide

Native Kotlin + Jetpack Compose Android client (`dev.dyna.kinling`, `minSdk 26`) for co-parenting growing animal-kids with a self-hosted `kinling-server`. Supports Android phones, Waydroid desktop windows, Android home-screen widgets, and Obtainium releases. Protocol contract is in [docs/protocol.md](docs/protocol.md).

**Only the coordinator edits this file.** Workers and auditors: end your handoff with an `AGENTS.md updates` list, or `none`.

## File map

Main code lives under `app/src/main/kotlin/dev/dyna/kinling/`, tests under `app/src/test/kotlin/dev/dyna/kinling/`.

| Path | What is there |
| --- | --- |
| `docs/protocol.md` | Authoritative REST + WebSocket + domain enum contract matching `kinling-server` |
| `docs/screenshots/` | 5 neutral README renders synced from `app/build/screenshots/` (`nursery_live_portrait`, `minigame_portrait`, `scrapbook_notes_portrait`, `nursery_live_landscape`, `widget_preview_themes`) |
| `KinlingApp.kt`, `MainActivity.kt`, `Host.kt` | App entry, widget/notification deep-link handling, Waydroid/wide-window runtime detection |
| `ui/theme/` | `Palette.kt` (ONLY place defining raw colors & `Pigment`; 3 cozy themes: `STORYBOOK`, `STICKERBOOK`, `COTTAGE`, WCAG `legible()`), `KinlingTheme.kt`, `Type.kt` (Fraunces + Nunito) |
| `art/` | Procedural Canvas illustration engine (`KinlingArt.kt`, `SpeciesTraits.kt`, `Critters.kt`, `AccessoryArt.kt`, `RoomArt.kt`, `Sketch.kt`, `ArtClock.kt`) — 13 species (`bat`, `chinchilla`, `snake` + original 10) × 6 coats × 5 stages × 10 moods × 10 poses × 10 accessories × 4 rooms × 4 daylights × 3 themes; zero steady-state allocations; reusable offscreen on `android.graphics.Canvas` |
| `audio/` | `PcmPlayer.kt` (Waydroid-safe 3-voice static `AudioTrack`, no SoundPool/MediaCodec) and `CozySynth.kt` (18 cues) |
| `notify/` | `CareNotifier.kt` (channels `kinling_care` & `kinling_notes`, prefs `kinling_alerts`, 3h cooldown, 1h seen grace, quiet hours, auto-cancel on resolution/sign-out, zero extra network calls) |
| `net/` | `Models.kt`, `Wire.kt` (R8-safe `org.json` codecs including v1.1 keepsakes/promises/world & v1.2 species profiles/care alerts/wallet), `KinlingApiClient.kt` (75s care/hatch read timeout, zero auto-retries, `doorway` `claim` hook), `KinlingSocketClient.kt` (WS live sync incl. `Event.Wallet`, 10-min phone background linger / unlimited on Waydroid) |
| `data/` | `KinlingStore.kt` (local session, prefs, `untold`, persisted `owed` payout queue, monotonic `coinVersion`, offline shared nursery & widget cache; memories never cached offline), `Catalog.kt` (`app/src/main/assets/catalog.json` — 57 options matching server `catalog_payload()` 1:1) |
| `ui/` | `KinlingRoot.kt`, `Components.kt`, `Details.kt`, `Treats.kt` (food/bath/roost/coin doodles), `Family.kt`, `connect/Connect.kt`, `adopt/AdoptScreen.kt`, `nursery/` (`Nursery.kt`, `Drawers.kt`, `Games.kt`, `GameArt.kt`, `Juice.kt`, `Round.kt` with `Yard` lane invariants, `Wallet.kt`), `scrapbook/` (`Scrapbook.kt`, `World.kt`), `settings/` (`Settings.kt`, `CareAlerts.kt`) |
| `widget/` | `KinlingWidgetProvider.kt` (`AppWidgetProvider` + `NetworkType.CONNECTED` 30-min `WorkManager` refresh serving both widget & `CareNotifier` + `Face.digest` skip), `WidgetRenderer.kt` |
| `app/src/test/` | 14 test suites (`ArtClockTest`, `ArtGalleryScreenshotTest`, `CareAlertsTest`, `CareNotifierTest`, `FamilyInteractionTest`, `OnboardingTest`, `OpenFamilyTest`, `PaletteTest`, `PlayTest`, `ProtocolTest`, `ScreensScreenshotTest`, `StoreTest`, `WalletTest`, `WidgetRefreshTest`) + shared `ActivityHarness.kt` (`TidyLooper`) |
| `scripts/build.sh` | Remote SSH Android build/test/APK verify (`BUILD_HOST`), sealed keystore on build host, syncs `app/build/` back |
| `flake.nix`, `nix/` | Waydroid desktop launcher flake & wrapper (`apkHash` pinned to signed release APK) |

## Build and test

Builds run on an x86_64 host with Android SDK, JDK 21, and Gradle 9.5 (or remotely via `BUILD_HOST=<host> ./scripts/build.sh`).

```bash
gradle testDebugUnitTest assembleDebug                              # local SDK host
BUILD_HOST=<host> ./scripts/build.sh                                # remote full tests + debug & signed release APK
BUILD_HOST=<host> ./scripts/build.sh compileDebugKotlin             # fast compile check
BUILD_HOST=<host> ./scripts/build.sh testDebugUnitTest --tests '*WalletTest*'
```

- Every Robolectric suite MUST extend `TidyLooper` (`ActivityHarness.kt`) so undrained Compose state never hangs later tests in the JVM.
- Always inspect rendered screenshots (`app/build/screenshots/`) via `read_file` after any UI or art change.
- Release signing key lives only on the signing host (`~/.config/kinling/release.jks`, sealed via `systemd-creds --user --name=kinling`). Never copy, regenerate, or commit it.

## Hard rules

- **NO Mocha / dev / dark terminal aesthetic as Kinling's default**: Kinling's 3 cozy themes (**Storybook**, **Stickerbook**, **Cottage**) live exclusively in `ui/theme/Palette.kt`, with bright/warm cozy palettes and automated contrast verification (`PaletteTest`). Raw colors outside `Palette.kt` (or NullBlock's own `Palette.kt`) are forbidden.
- **Discrete selectors only — ZERO sliders**: Every setting and control uses discrete chips/buttons/segmented pickers.
- **Standalone & neutral product**: Fixtures, screenshots, and `README.md` use only neutral demo names (`Alex`/`Sam`, `Papa`/`Mama`) and generic RFC 6598 IP examples (`100.64.0.1:8420`). Zero personal details, provider/model names, or private IPs.
- **Waydroid-first compatibility**: Bypass `SoundPool` and `MediaCodec` on Waydroid (static `AudioTrack`). Keep `nosensor` and `configChanges` in manifest. Support wide/landscape Waydroid windows with an adaptive side-rail layout.
- **Zero idle frame burn & zero draw allocations**: Pause `ArtClock`, mini-game clocks, and timers (`repeatOnLifecycle(RESUMED)`) when covered, unfocused, backgrounded, or Motion != `LIVELY`. Cache `Paint`/`Shader`/`Path` outside `draw()`. Mini-games allocate 0 bytes/frame median (`ArtGalleryScreenshotTest.playingFramesAllocateNothing`).
- **Coins & payouts**: A mini-game round is paid by `/interact` OR `/wallet/earn`, never both. Apply balances from HTTP replies through `Family.balance(before, coins)`, never `store.coins()` directly. Unpaid rounds persist in `owed`, are claimed via `doorway` only once connected (`ApiError.sent == false` is the only proof a request never left), and never double-pay on timeouts.
- **Care notifications & widget**: One shared 30-min `NetworkType.CONNECTED` periodic refresh serves both widget and `CareNotifier` with zero extra network calls. Publish widget bitmaps ONLY through `Widgets.publish`/`Widgets.refresh` (`Face.digest` deliberately omits coins, alerts, and species profile).
- **Open-family attribution & backwards compatibility**: Memories are attributed per parent and open to the whole household (not cached offline); keep `fridge_note` WS filtering on `target_parent_id == me.id`. Keep v1.0 & v1.1 servers working (`householdCoins == null` hides prices/jar; `/world` 404 hides v1.1 sections).
- **Traps**: Portrait Nursery reserves `634.dp` for controls when a banner/prompt shows (`571.dp` otherwise); `Yard` in `Round.kt` owns all Block Tower lane geometry; `FamilyInteractionTest` hardcodes Block Tower swing timings; tests forcing connection errors must use `127.0.0.1`, not `localhost`; `day()` uses a non-breaking space (`"Dec\u00a029"`).
- **K&R same-line braces everywhere**. Zero ads, zero analytics, zero third-party telemetry.
- **Persisted enum names & ProGuard**: Never rename wire/saved enum names; keep `dev.dyna.kinling.net.**`, `dev.dyna.kinling.widget.**`, and persisted enums in `app/proguard-rules.pro`.
- **No `git commit` or `git push`** by delegated workers.
