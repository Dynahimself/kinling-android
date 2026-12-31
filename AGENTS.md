# Kinling Android: agent guide

Native Kotlin + Jetpack Compose Android client (`dev.dyna.kinling`, `minSdk 26`) for co-parenting growing animal-kids with a self-hosted `kinling-server`. Supports Android phones, Waydroid desktop windows, Android home-screen widgets, and Obtainium releases. Protocol contract is in [docs/protocol.md](docs/protocol.md).

**Only the coordinator edits this file.** Workers and auditors: end your handoff with an `AGENTS.md updates` list, or `none`.

## File map

Main code lives under `app/src/main/kotlin/dev/dyna/kinling/` and `app/src/main/kotlin/dev/dyna/nullblock/`, tests under `app/src/test/kotlin/dev/dyna/{kinling,nullblock}/`.

| Path | What is there |
| --- | --- |
| `docs/protocol.md` | Authoritative REST + WebSocket + domain enum contract matching `kinling-server` |
| `docs/screenshots/` | 7 neutral README renders synced from `app/build/screenshots/` (`nursery_live_portrait`, `minigame_portrait`, `games_hub_portrait`, `nullblock_storybook`, `scrapbook_notes_portrait`, `nursery_live_landscape`, `widget_preview_themes`) |
| `KinlingApp.kt`, `MainActivity.kt`, `Host.kt` | App entry (owns lazy `ArcadeHost`), widget/notification deep-link handling, Waydroid/wide-window runtime detection |
| `ui/theme/` | `Palette.kt` (Kinling raw colors & `Pigment`; 3 cozy themes: `STORYBOOK`, `STICKERBOOK`, `COTTAGE`, WCAG `legible()`), `KinlingTheme.kt`, `Type.kt` (Fraunces + Nunito) |
| `art/` | Procedural Canvas illustration engine (`KinlingArt.kt`, `SpeciesTraits.kt`, `Critters.kt`, `AccessoryArt.kt`, `RoomArt.kt`, `Sketch.kt`, `ArtClock.kt`) — 13 species (`bat`, `chinchilla`, `snake` + original 10) × 6 coats × 5 stages × 10 moods × 10 poses × 10 accessories × 4 rooms × 4 daylights × 3 themes; zero steady-state allocations; reusable offscreen on `android.graphics.Canvas` |
| `audio/` | `PcmPlayer.kt` (Waydroid-safe 3-voice static `AudioTrack`, no SoundPool/MediaCodec) and `CozySynth.kt` (18 cues) |
| `notify/` | `CareNotifier.kt` (channels `kinling_care` & `kinling_notes`, prefs `kinling_alerts`, 3h cooldown, 1h seen grace, quiet hours, auto-cancel on resolution/sign-out, zero extra network calls) |
| `net/` | `Models.kt`, `Wire.kt` (R8-safe `org.json` codecs including v1.1 keepsakes/promises/world & v1.2 species profiles/care alerts/wallet), `KinlingApiClient.kt` (75s care/hatch read timeout, zero auto-retries, `doorway` `claim` hook), `KinlingSocketClient.kt` (WS live sync incl. `Event.Wallet`, 10-min phone background linger / unlimited on Waydroid) |
| `data/` | `KinlingStore.kt` (local session, prefs, `untold`, persisted `owed` payout queue, `paid_runs` dedup via `bankOnce()`, monotonic `coinVersion`, offline shared nursery & widget cache; memories never cached offline), `Catalog.kt` (`app/src/main/assets/catalog.json` — 57 options matching server `catalog_payload()` 1:1) |
| `ui/` | 4-tab `KinlingRoot.kt` (`Nursery`, `Games`, `Scrapbook`, `Settings`), `Components.kt` (`Cells`, `hyphens()`), `Details.kt`, `Treats.kt`, `Family.kt`, `connect/Connect.kt`, `adopt/AdoptScreen.kt`, `games/` (`GamesHub.kt`, `Arcade.kt`), `nursery/` (`Nursery.kt`, `Drawers.kt`, `Games.kt`, `GameArt.kt`, `Juice.kt`, `Round.kt` with `Yard` lane invariants, `Wallet.kt`), `scrapbook/` (`Scrapbook.kt`, `World.kt`), `settings/` (`Settings.kt` 4-page `SettingsPage` Big Unified Settings, `CareAlerts.kt`) |
| `dev/dyna/nullblock/` | Merged 3-game Puzzle Arcade (*Block*, *Crystal*, *Words* — 15 modes), Telemetry Lab (`nullblock.db`), Fairness sheets, `ArcadeHost.kt`, `ArcadeBridge.kt`, `ui/theme/Palette.kt` (14 `AppTheme` skins: `MATCH_KINLING` default + `KINLING_STORYBOOK`/`STICKERBOOK`/`COTTAGE` + 10 classic skins), `ui/settings/ArcadeSettings.kt` (all 19 arcade settings), `ui/components/Controls.kt` (`Segmented`, `shrunk()`), Waydroid-safe `PcmPlayer` |
| `widget/` | `KinlingWidgetProvider.kt` (`AppWidgetProvider` + `NetworkType.CONNECTED` 30-min `WorkManager` refresh serving both widget & `CareNotifier` + `Face.digest` skip), `WidgetRenderer.kt` |
| `app/src/test/` | 51 test suites (622 tests): 18 Kinling suites (incl. `ArcadeWindowTest`, `PuzzleArcadeTest`, `PuzzlePayTest`, `WalletTest`, `CareAlertsTest`, `PaletteTest`, `ArtGalleryScreenshotTest`, `ScreensScreenshotTest` + shared `ActivityHarness.kt`/`JarHarness.kt`) and 33 NullBlock suites (incl. `DrawPerformanceAuditTest`; uses `app/src/test/resources/robolectric.properties`) |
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

- **NO Mocha / dev / dark terminal aesthetic as Kinling's default**: Kinling's 3 cozy themes (**Storybook**, **Stickerbook**, **Cottage**) live in `kinling/ui/theme/Palette.kt`, and NullBlock's 14 themes (`AppTheme.MATCH_KINLING` default + 3 Kinling themes + 10 classic skins) live in `nullblock/ui/theme/Palette.kt`. Only those two `Palette.kt` files may hold raw colors (`PaletteTest` scans both trees).
- **Discrete selectors only — ZERO sliders**: Every setting and control uses discrete chips/buttons/segmented pickers.
- **Standalone & neutral product**: Fixtures, screenshots, and `README.md` use only neutral demo names (`Alex`/`Sam`, `Papa`/`Mama`) and generic RFC 6598 IP examples (`100.64.0.1:8420`). Zero personal details, provider/model names, or private IPs.
- **Waydroid-first compatibility**: Bypass `SoundPool` and `MediaCodec` on Waydroid (static `AudioTrack` in both `kinling` and `nullblock`). Keep `nosensor` and `configChanges` in manifest. Support wide/landscape Waydroid windows with an adaptive side-rail layout.
- **Zero idle frame burn & zero draw allocations**: Pause `ArtClock`, mini-game clocks, and `ArcadeHost` (`leave()` / `onPause()`) when switching tabs, covered, unfocused, or backgrounded. Cache `Paint`/`Shader`/`Path` outside `draw()`. Mini-games and NullBlock boards allocate 0 net bytes/frame (`ArtGalleryScreenshotTest.playingFramesAllocateNothing`, `DrawPerformanceAuditTest`).
- **Coins & payouts**: Mini-games pay via `/interact` OR `/wallet/earn`, never both; NullBlock puzzle runs pay exclusively through `Family.earnArcade()` + `store.bankOnce(runId)` (`paid_runs`). Apply balances from HTTP replies through `Family.balance(before, coins)`, never `store.coins()` directly. Server `/wallet/earn` sets `capped = true` on both `RUN_CAP = 60` and `WINDOW_CAP = 300`, so `jarFull` is true ONLY when `result.capped && result.earned < Coins.worth(run)`.
- **Care notifications & widget**: One shared 30-min `NetworkType.CONNECTED` periodic refresh serves both widget and `CareNotifier` with zero extra network calls. Publish widget bitmaps ONLY through `Widgets.publish`/`Widgets.refresh` (`Face.digest` deliberately omits coins, alerts, and species profile).
- **Open-family attribution & backwards compatibility**: Memories are attributed per parent and open to the whole household (not cached offline); keep `fridge_note` WS filtering on `target_parent_id == me.id`. Keep v1.0 & v1.1 servers working (`householdCoins == null` hides prices/jar; `/world` 404 hides v1.1 sections).
- **Traps & layout**:
  - Inside `Arcade.kt`, restore system-bar icon colors (`isAppearanceLight*Bars = true`) only in `DisposableEffect(bars)` on leaving Arcade, NEVER in an effect keyed on orientation (resizing/rotating dark skins breaks icons to black-on-black).
  - `NullBlockRoot` switches tabs internally, so `Family.arcade` is only the entry page; pass the live `Tab` to `onOpenSettings`.
  - Use `Segmented` / `shrunk()` (`nullblock/ui/components/Controls.kt`) for single-line arcade labels and verify with `cut()` at `320dp` and `1.3×`. Custom `layout {}` modifiers must report their own measured size or `IntrinsicSize` rows collapse.
  - Portrait Nursery reserves `634.dp` for controls when a banner/prompt shows (`571.dp` otherwise); `Yard` in `Round.kt` owns Block Tower lane geometry; `FamilyInteractionTest` hardcodes Block Tower swing timings; tests forcing connection errors must use `127.0.0.1`, not `localhost`; `day()` uses `"\u00a0"`; `Phone` must pause `ShadowChoreographer` so frame counts stay exact; `nix eval` dirties `flake.lock`.
- **Known flaky tests**: `CareAlertsTest.theSocketKeepsListeningForAWhileAfterLeaving` (~1/45 runs, rare timing race).
- **K&R same-line braces everywhere**. Zero ads, zero analytics, zero third-party telemetry.
- **Persisted enum names & ProGuard**: Never rename wire/saved enum names; keep `dev.dyna.kinling.net.**`, `dev.dyna.kinling.widget.**`, persisted enums across BOTH `dev.dyna.kinling` and `dev.dyna.nullblock`, and `-keep class * extends androidx.room.RoomDatabase { <init>(); }` (Room 2.6 omits `<init>()` under R8 full mode, crashing `WorkManagerInitializer` at startup; `scripts/build.sh` verifies `WorkDatabase_Impl.<init>()` in release DEX) in `app/proguard-rules.pro`.
- **No `git commit` or `git push`** by delegated workers.
