# Kinling Android: agent guide

Native Kotlin + Jetpack Compose Android client (`dev.dyna.kinling`, `minSdk 26`) for co-parenting growing animal-kids with a self-hosted `kinling-server`. Supports Android phones, Waydroid desktop windows, Android home-screen widgets, and Obtainium releases. Protocol contract is in [docs/protocol.md](docs/protocol.md).

**Only the coordinator edits this file.** Workers and auditors: end your handoff with an `AGENTS.md updates` list, or `none`.

## File map

Main code lives under `app/src/main/kotlin/dev/dyna/kinling/` and `app/src/main/kotlin/dev/dyna/nullblock/`, tests under `app/src/test/kotlin/dev/dyna/{kinling,nullblock}/`.

| Path | What is there |
| --- | --- |
| `docs/protocol.md` | Authoritative REST + WebSocket + domain enum contract matching `kinling-server` |
| `docs/screenshots/` | Neutral README renders synced from `app/build/screenshots/` (light + dark mode nurseries, games hub, unified puzzle arcade, scrapbook, landscape, and widget previews) |
| `KinlingApp.kt`, `MainActivity.kt`, `Host.kt` | App entry (owns lazy `ArcadeHost`), widget/notification deep-link handling, Waydroid/wide-window runtime detection |
| `ui/theme/` | `Palette.kt` (Kinling raw colors & `Pigment`; 13 themes across 3 `ThemeShelf` groups: 3 Originals `STORYBOOK`/`STICKERBOOK`/`COTTAGE`, 4 Cozy & Bright, 6 Dark Mode; `Paints`, `chosen`, `deep`, `scrim`, WCAG `legible()`), `KinlingTheme.kt` (`Overhead` + `SystemBars`), `Type.kt` (Fraunces + Nunito with trimmed metrics `869/-303`) |
| `art/` | Procedural Canvas illustration engine (`KinlingArt.kt`, `SpeciesTraits.kt`, `Critters.kt`, `AccessoryArt.kt`, `RoomArt.kt` with cached static `Backdrop` + dark-mode `Lamplight`, `SpaceWeather.kt` 4 weathers & 7 `RoomProp` tap zones, `Outdoors.kt` sky/weather, `RoomLife.kt` live room props, `Sketch.kt`, `ArtClock.kt` with `roomClock`) — 13 species (`bat`, `chinchilla`, `snake` + original 10) × 6 coats × 5 stages × 10 moods × 10 poses × 10 accessories × 4 rooms × 4 daylights × 4 weathers × 13 themes; zero steady-state allocations; reusable offscreen on `android.graphics.Canvas` |
| `audio/` | `PcmPlayer.kt` (Waydroid-safe 3-voice static `AudioTrack`, no SoundPool/MediaCodec) and `CozySynth.kt` (23 cues; append new cues at end since combos depend on order) |
| `notify/` | `CareNotifier.kt` (channels `kinling_care` & `kinling_notes`, prefs `kinling_alerts`, 3h cooldown, 1h seen grace, quiet hours, auto-cancel on resolution/sign-out, zero extra network calls) |
| `net/` | `Models.kt`, `Wire.kt` (R8-safe `org.json` codecs including v1.1 keepsakes/promises/world & v1.2 species profiles/care alerts/wallet), `KinlingApiClient.kt` (75s care/hatch read timeout; `GET`s use pooled `readHttp` with retries; writes use zero-idle `ConnectionPool(0, 1, NANOSECONDS)`, `Connection: close`, zero retries, and last-answering DNS affinity; `doorway` `claim` hook), `KinlingSocketClient.kt` (WS live sync incl. `Event.Wallet`, 10-min phone background linger / unlimited on Waydroid) |
| `data/` | `KinlingStore.kt` (local session, prefs incl. `weather` (`SpaceWeather`) surviving sign-out, `untold`, `@Volatile` persisted `owed` payout queue, `paid_runs` dedup via `bankOnce()`, monotonic `coinVersion`, offline shared nursery & widget cache; memories never cached offline), `Catalog.kt` (`app/src/main/assets/catalog.json` — 57 options matching server `catalog_payload()` 1:1) |
| `ui/` | Persistent 4-tab `KinlingRoot.kt` (`Shell` wraps all screens incl. hosted arcade & lab; `Marks` tab seals; compact rail on short wide windows), `Components.kt` (`Cells`, `hyphens()`), `Details.kt`, `Treats.kt`, `Family.kt` (`Family.arcade` remembers active Games page), `connect/Connect.kt`, `adopt/AdoptScreen.kt`, `games/` (`GamesHub.kt` with Resume card, `Arcade.kt` hosted inside `Shell`), `nursery/` (`Nursery.kt`, `Drawers.kt`, `Games.kt`, `GameArt.kt`, `Juice.kt`, `Round.kt` with `Yard` lane invariants, `Wallet.kt`), `scrapbook/` (`Scrapbook.kt`, `World.kt`), `settings/` (`Settings.kt` 4-page `SettingsPage` Big Unified Settings, `CareAlerts.kt`) |
| `dev/dyna/nullblock/` | Merged 3-game Puzzle Arcade (*Block*, *Crystal*, *Words* — 15 modes), Telemetry Lab (`nullblock.db`), Fairness sheets, `ArcadeHost.kt`, `ArcadeBridge.kt`, `ui/ArcadeBar.kt` (hosted top bar; `TabBar` is standalone-only), `ui/theme/Palette.kt` (14 `AppTheme` skins: `MATCH_KINLING` default mapping 1:1 to all 13 Kinling themes + 13 named skins), `ui/settings/ArcadeSettings.kt` (all 19 arcade settings wearing house chrome with `Pictured` previews), `ui/components/Controls.kt` (`Segmented`, `shrunk()`), Waydroid-safe `PcmPlayer` |
| `widget/` | `KinlingWidgetProvider.kt` (`AppWidgetProvider` + `NetworkType.CONNECTED` 30-min `WorkManager` refresh serving both widget & `CareNotifier` + `Face.digest` skip incl. `weather`; preserves `householdCoins` on `no_kids` and advances `coinVersion`), `WidgetRenderer.kt` |
| `app/src/test/` | 56 test suites (693 tests): 23 Kinling suites (incl. `LivingRoomsTest`, `LivingSpacesTest`, `ArcadeWindowTest`, `ArcadeSkinsTest`, `DarkModeScreenshotTest`, `UnifiedShellTest`, `PuzzleArcadeTest`, `PuzzlePayTest`, `WalletTest`, `CareAlertsTest`, `PaletteTest`, `ArtGalleryScreenshotTest`, `ScreensScreenshotTest` + shared `ActivityHarness.kt`/`JarHarness.kt`/`HouseHarness.kt`/`ScreenHarness.kt`) and 33 NullBlock suites (incl. `DrawPerformanceAuditTest`; uses `app/src/test/resources/robolectric.properties`) |
| `scripts/build.sh` | Remote SSH Android build/test/APK verify (`BUILD_HOST`), sealed keystore on build host, syncs `app/build/` back |
| `flake.nix`, `nix/` | Waydroid desktop launcher flake & wrapper (`apkHash` pinned to signed release APK) |

## Build and test

Builds run on an x86_64 host with Android SDK, JDK 21, and Gradle 9.5 (or remotely via `BUILD_HOST=<host> ./scripts/build.sh`).

```bash
gradle testDebugUnitTest assembleDebug                              # local SDK host
BUILD_HOST=<host> ./scripts/build.sh                                # remote full tests + debug & signed release APK
BUILD_HOST=<host> ./scripts/build.sh compileDebugKotlin             # fast compile check
BUILD_HOST=<host> ./scripts/build.sh testDebugUnitTest --tests '*PuzzlePayTest*'
```

- Every Robolectric suite MUST extend `TidyLooper` (`ActivityHarness.kt`) so undrained Compose state never hangs later tests in the JVM.
- Always inspect rendered screenshots (`app/build/screenshots/`) via `read_file` after any UI or art change.
- Release signing key lives only on the signing host (`~/.config/kinling/release.jks`, sealed via `systemd-creds --user --name=kinling`). Never copy, regenerate, or commit it.

## Hard rules

- **Themes & dark mode**: Kinling's fresh-install default stays cozy **Storybook**, and all 13 themes (3 Originals + 4 Cozy & Bright + 6 Dark Mode) live in `kinling/ui/theme/Palette.kt` alongside NullBlock's 14 `AppTheme` entries (`MATCH_KINLING` default + 13 skins) in `nullblock/ui/theme/Palette.kt`. Only those two `Palette.kt` files may hold raw colors (`PaletteTest` scans both trees).
- **Discrete selectors only — ZERO sliders**: Every setting and control uses discrete chips/buttons/segmented pickers.
- **Standalone & neutral product**: Fixtures, screenshots, and `README.md` use only neutral demo names (`Alex`/`Sam`, `Papa`/`Mama`) and generic RFC 6598 IP examples (`100.64.0.1:8420`). Zero personal details, provider/model names, or private IPs.
- **Waydroid-first compatibility**: Bypass `SoundPool` and `MediaCodec` on Waydroid (static `AudioTrack` in both `kinling` and `nullblock`). Keep `nosensor` and `configChanges` in manifest. Support wide/landscape Waydroid windows with an adaptive side-rail layout.
- **Zero idle frame burn & zero draw allocations**: Pause `ArtClock`, `roomClock` (`Motion.CALM` runs tap-only bursts; `Motion.STILL` never moves), mini-game clocks, and `ArcadeHost` (`leave()` / `onPause()`) when switching tabs, covered, unfocused, or backgrounded. Cache `Paint`/`Shader`/`Path` outside `draw()`, and tint live dark-mode room items via `inside`/`outside`/`falling`/`shining`. Rooms (`LivingRoomsTest.livingFramesAllocateNothing`, `<= 300` curves & `<= 300` simple calls/frame), mini-games (`ArtGalleryScreenshotTest.playingFramesAllocateNothing`), and NullBlock boards (`DrawPerformanceAuditTest`) allocate 0 net bytes/frame.
- **Coins & payouts**: Mini-games pay via `/interact` OR `/wallet/earn`, never both; NullBlock puzzle runs pay exclusively through `Family.earnArcade()` + `store.bankOnce(runId)` (`paid_runs`). Apply balances from HTTP replies through `Family.balance(before, coins)`, never `store.coins()` directly. Any code rebuilding `Nursery` MUST preserve `householdCoins` and advance `coinVersion` via `store.coins()`. Never let writes share `readHttp`'s connection pool (a stale pooled socket fails after `store.claim()` and loses coins). Server `/wallet/earn` sets `capped = true` on both `RUN_CAP = 60` and `WINDOW_CAP = 300`, so `jarFull` is true ONLY when `result.capped && result.earned < Coins.worth(run)`.
- **Care notifications & widget**: One shared 30-min `NetworkType.CONNECTED` periodic refresh serves both widget and `CareNotifier` with zero extra network calls. Publish widget bitmaps ONLY through `Widgets.publish`/`Widgets.refresh` (`Face.digest` deliberately omits coins, alerts, and species profile).
- **Open-family attribution & backwards compatibility**: Memories are attributed per parent and open to the whole household (not cached offline); keep `fridge_note` WS filtering on `target_parent_id == me.id`. Keep v1.0 & v1.1 servers working (`householdCoins == null` hides prices/jar; `/world` 404 hides v1.1 sections).
- **Traps & layout**:
  - Only `SystemBars` in `KinlingTheme.kt` sets system-bar icon polarity; `Arcade.kt` reports overrides through `LocalOverhead` (`(dark || covered && night).takeIf { edge }`) so mixed light/dark skins and scrim overlays stay readable in both directions.
  - `NullBlockRoot` switches between Play and Lab internally and reports via `onTurn`; hosted mode renders `ArcadeBar` inside Kinling's persistent `Shell`, while `TabBar` is standalone-only.
  - Nunito TTFs (`nunito_550.ttf`, `nunito_800.ttf`) have trimmed line metrics (`ascent 869`, `descent -303`) so hosted arcade rows keep their height; apply the same trim to any font replacement or `WordScreensTest` fails.
  - Use `Segmented` / `shrunk()` (`nullblock/ui/components/Controls.kt`) for single-line arcade labels and verify with `cut()` at `320dp` and `1.3×` (which also fails on mid-word splits). Custom `layout {}` modifiers must report their own measured size or `IntrinsicSize` rows collapse.
  - Portrait Nursery reserves `634.dp` for controls when a banner/prompt shows (`571.dp` otherwise); `Yard` in `Round.kt` owns Block Tower lane geometry; `FamilyInteractionTest` hardcodes Block Tower swing timings; tests forcing connection errors must use `127.0.0.1`, not `localhost`; `day()` uses `"\u00a0"`; `Phone` must pause `ShadowChoreographer` so frame counts stay exact; never use `runBlocking(Dispatchers.Main…)` in Robolectric tests (use plain `runBlocking {}`); `--configuration-cache` breaks `generateIconColors`; `nix eval` dirties `flake.lock`.
- **Known flaky tests**: `CareAlertsTest.theSocketKeepsListeningForAWhileAfterLeaving` (~1/45 runs, rare timing race); `LandscapeTest.tenMinutesOfPlayInARestlessWindow` (~1/5 full runs, thread teardown race from `PcmPlayerTest`).
- **K&R same-line braces everywhere**. Zero ads, zero analytics, zero third-party telemetry.
- **Persisted enum names & ProGuard**: Never rename wire/saved enum names (incl. `SpaceWeather`); keep `dev.dyna.kinling.net.**`, `dev.dyna.kinling.widget.**`, `SpaceWeather`, persisted & `rememberSaveable` enums across BOTH `dev.dyna.kinling` and `dev.dyna.nullblock` (`scripts/build.sh` verifies `Tab`, `OpenSheet`, `SettingsTab`, and `WorkDatabase_Impl.<init>()` in release DEX), and `-keep class * extends androidx.room.RoomDatabase { <init>(); }` in `app/proguard-rules.pro`.
- **No `git commit` or `git push`** by delegated workers.
