# Kinling

Raise a little animal with someone you love. Warm an egg together, make honey pancakes, build a wobbly block tower and come back to a note on the fridge. No ads, coins, streaks or shops.

Native Android 8+ and Waydroid. Choose Storybook, Stickerbook or Cottage, then pick how much motion and sound you want.

<p>
  <img src="docs/screenshots/nursery_live_portrait.png" width="31%" alt="Mochi asking to save a pancake for Mama">
  <img src="docs/screenshots/minigame_portrait.png" width="31%" alt="Catch smiling stars in the garden">
  <img src="docs/screenshots/scrapbook_notes_portrait.png" width="31%" alt="Magnetic fridge notes from Mochi">
</p>

![The nursery in a wide Waydroid window](docs/screenshots/nursery_live_landscape.png)

## Bring a Kinling home

1. Set up [kinling-server](https://github.com/Dynahimself/kinling-server) or ask the person hosting your household for its address and password. Both parents use the same server.
2. In [Obtainium](https://github.com/ImranR98/Obtainium), add `https://github.com/Dynahimself/kinling-android` as a GitHub app. Select the signed Kinling APK. You can also install it directly from [Releases](https://github.com/Dynahimself/kinling-android/releases).
3. Open Kinling and enter your server address. Use HTTPS for a public server. Check the household name, enter its password and pick your own parent profile or join as a new parent.
4. Adopt a kid, or meet the one your co-parent brought home. Tap the crown to dress them up. Accessories unlock through growth and family milestones.

**Your scrapbook** keeps memories and bond details separate by parent profile. The family journal shares visits, messages and replies. Fridge notes go to their named recipient. Anyone with the household password can choose a profile, so share it only with people you trust. Private memories stay out of the device’s offline cache.

**Your widget** follows the kid selected in the nursery. Long-press the home screen, open Widgets and drag Kinling into place. Resize it from a square to a wide card and tap to return to that kid. Four dots show tummy, rest, cleanliness and comfort. A heart means there’s mail. The app updates the widget on visits and live changes. Android schedules background checks roughly every 30 minutes while a widget is pinned and you’re online.

![Square and wide widgets in all three themes](docs/screenshots/widget_preview_themes.png)

## Waydroid on NixOS

With Waydroid initialized and its container running, launch from a Wayland session with `nix run github:Dynahimself/kinling-android`. The launcher starts a session if needed, installs the pinned APK and opens Kinling. Use `-- --install-only` to install without opening the nursery.

For a persistent install, add the flake input and import its module in your NixOS configuration.

```nix
# flake.nix
inputs.kinling.url = "github:Dynahimself/kinling-android";

# A module with inputs in scope
imports = [ inputs.kinling.nixosModules.default ];
programs.kinling.enable = true;
```

The Home Manager module is `inputs.kinling.homeManagerModules.default` and uses the same option. Enable Waydroid at the system level separately for Home Manager.

## Build and test

The [protocol](docs/protocol.md) describes the v1 API. Android sources live under `app/src/main`. The bundled `assets/catalog.json` mirrors the server’s public catalog and supplies offline choices.

On an Android SDK host with JDK 21 and Gradle 9.5, run `gradle testDebugUnitTest assembleDebug`. Robolectric saves its native renders to `app/build/screenshots/`. The maintainer’s `BUILD_HOST=desktop scripts/build.sh` runs the tests, builds debug and signed release APKs and verifies signatures and native libraries on the configured NixOS build host. The signing key stays on that host.
