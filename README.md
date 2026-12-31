# Kinling

Raise a little animal with someone you love. Warm an egg together, make honey pancakes, build a wobbly block tower and come back to a note on the fridge. No ads, coins, streaks or shops.

Native Android 8+ and Waydroid. Choose Storybook, Stickerbook or Cottage, then pick how much motion and sound you want.

<p>
  <img src="docs/screenshots/nursery_live_portrait.png" width="31%" alt="Mochi planning a star hunt over honey pancakes">
  <img src="docs/screenshots/minigame_portrait.png" width="31%" alt="Catch smiling stars in the garden">
  <img src="docs/screenshots/scrapbook_notes_portrait.png" width="31%" alt="Fridge notes from Mochi about the day with Mama">
</p>

![The nursery in a wide Waydroid window](docs/screenshots/nursery_live_landscape.png)

## Bring a Kinling home

1. Set up [kinling-server](https://github.com/Dynahimself/kinling-server) or ask the person hosting your household for its address and password. Both parents use the same server.
2. In [Obtainium](https://github.com/ImranR98/Obtainium), add `https://github.com/Dynahimself/kinling-android` as a GitHub app. Select the signed Kinling APK. You can also install it directly from [Releases](https://github.com/Dynahimself/kinling-android/releases).
3. Open Kinling and enter your server address. Use HTTPS for a public server. Check the household name, enter its password and pick your own parent profile or join as a new parent.
4. Adopt a kid, or meet the one your co-parent brought home. Tap the crown to dress them up. Accessories unlock through growth and family milestones.

Anyone with the household password can pick a profile and read the scrapbook, so share it only with people you trust.

## One open family

A Kinling grows up with all of its parents. It knows who sang which song and never mixes you up, and nothing it remembers is hidden from the rest of the family. Everything lives in the **Scrapbook**:

- **Memories** are labelled with the parent they’re about. Read everyone’s together or pick one parent, and pin, correct or remove any of them.
- **Promises & plans** keeps track of the pillow fort you promised, trips you planned, wishes, and questions your kid is saving for somebody. Mark one kept or let it go. If you tap the wrong one, undo it.
- **Keepsake box** holds the drawings, crafts, treasures, songs, stories and inside jokes your kid wants to keep, and who made them together.
- **Play & highlights** shows what each co-parent has been up to, the best mini-game scores and your favorite rituals.
- **Fridge notes** are little letters from your kid, each addressed to one parent. The **Journal** has every visit, with what was said and what changed.

In the nursery, ask “What did you do with Sam?” or “Any promises waiting?” to hear it from the kid. Memories are read from your server each time and never enter the app’s offline cache.

Promises, keepsakes, highlights and shared memories need kinling-server 1.1. The app still works with 1.0 and leaves those pages out.

## Home screen widget

The widget follows the kid selected in the nursery. Long-press the home screen, open Widgets and drag Kinling into place. Resize it from a square to a wide card and tap to return to that kid. Four dots show tummy, rest, cleanliness and comfort. A heart means there’s mail. The app updates the widget on visits and live changes. Android schedules background checks roughly every 30 minutes while a widget is pinned and you’re online.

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

You need JDK 21, Gradle 9.5 and an Android SDK with platform 36.1 or 37, build tools 36 and `ANDROID_HOME` set.

```bash
gradle testDebugUnitTest assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/`. Robolectric runs the tests without a device and saves native renders of the screens to `app/build/screenshots/`.

`gradle assembleRelease` builds the small, optimized APK. To sign it, write `storeFile` and `keyAlias` to `~/.config/kinling/keystore.properties` and pass the keystore password in `KINLING_SIGNING_SECRET`. Android only updates an installed app when the signature matches, so your own build can’t replace one from Releases.

The [protocol](docs/protocol.md) describes the API. Android sources live under `app/src/main`. The bundled `assets/catalog.json` mirrors the server’s public catalog and supplies offline choices.
