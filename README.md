# Kinling

Raise a little animal with someone you love. Warm an egg together, make honey pancakes, build a wobbly block tower and come back to a note on the fridge. When the kids are asleep, there’s a whole puzzle arcade for the grown-ups, and every round fills the family’s coin jar. No ads, nothing to buy with real money, and no daily streaks to keep up.

Native Android 8+ and Waydroid. Choose from 13 app-wide themes — Kinling’s three originals (Storybook, Stickerbook, Cottage), four cozy bright palettes, and six lamplit dark modes — then pick how much motion and sound you want.

<p>
  <img src="docs/screenshots/nursery_live_portrait.png" width="24%" alt="Mochi planning a star hunt over honey pancakes in Storybook">
  <img src="docs/screenshots/dark_nursery_mocha.png" width="24%" alt="Lamplit dark mode nursery in Catppuccin Mocha">
  <img src="docs/screenshots/games_hub_portrait.png" width="24%" alt="The Games tab with Block, Crystal and Words, each paused with its score, and 120 coins in the jar">
  <img src="docs/screenshots/scrapbook_notes_portrait.png" width="24%" alt="Fridge notes from Mochi about the day with Mama">
</p>

![The nursery in a wide Waydroid window](docs/screenshots/nursery_live_landscape.png)

## Bring a Kinling home

1. Set up [kinling-server](https://github.com/Dynahimself/kinling-server) or ask the person hosting your household for its address and password. Both parents use the same server.
2. In [Obtainium](https://github.com/ImranR98/Obtainium), add `https://github.com/Dynahimself/kinling-android` as a GitHub app. Select the signed Kinling APK. You can also install it directly from [Releases](https://github.com/Dynahimself/kinling-android/releases).
3. Open Kinling and enter your server address. Use HTTPS for a public server. Check the household name, enter its password and pick your own parent profile or join as a new parent.
4. Adopt a kid, or meet the one your co-parent brought home. Tap the crown to dress them up. Accessories unlock through growth and family milestones.

Anyone with the household password can pick a profile and read the scrapbook, so share it only with people you trust.

## Thirteen animals, each with its own ways

Panda, red panda, fox, bunny, bear, kitten, puppy, penguin, otter, froglet, bat, chinchilla and snake. The species matters: a bat is up at night and naps hanging upside down, a chinchilla wants dust and never water, and a snake likes a sunny blanket, warm mist and a slow supper. The adoption page tells you about each one, and care drawers mark what your kid loves.

## One jar of coins

The whole household shares one jar. Every game in the **Games** tab fills it, and special treats and baths cost a few coins. Toast, a simple rinse, sleep, cuddles and every game are always free, so an empty jar never leaves a kid hungry.

Coins you earn offline wait on your phone and reach the jar once when you’re back.

### Play with your kid

Peek-a-Boo, Block Tower and Star Catch are short games for two. Tell your kid about a round afterwards and they’ll remember it. They work with touch, a mouse or a keyboard. Press Space or Enter to act and use the arrow keys to reach for stars.

<img src="docs/screenshots/minigame_portrait.png" width="31%" alt="Catch smiling stars over the hills at dusk">

### Puzzle arcade

![Block, Crystal and Words in the Storybook theme](docs/screenshots/nullblock_storybook.png)

Three full puzzle games with 15 modes, from [NullBlock](https://github.com/Dynahimself/nullblock). They play offline, and each keeps its own paused run while you look after your kid.

| | Block | Crystal | Words |
| --- | --- | --- | --- |
| How it plays | Fit pieces on an 8×8 board and clear lines | Swap gems to match three or more | Swipe hidden words in eight directions |
| Everyday modes | Pure, Daily, Zen, Blitz | Classic, Daily, Zen, Blitz | Classic, Daily, Zen, Blitz |
| Special mode | **Flux**: special tiles and chain reactions | **Arcane**: five gem colors and two abilities | **Cipher**: clues in place of the word list |

Puzzles live right inside the **Games** tab with the same navigation bar and font as the rest of Kinling. They wear your Kinling theme by default and change along with it, or you can pick any of the 13 themes just for the arcade.

The **Telemetry Lab** shows how you play: heatmaps, thinking times, piece and gem statistics, a reading compass for Words, and every finished run with its seed to replay. Moves are stored only on your phone, and you can export them as JSON or CSV. For the coins, your server gets the game, mode, score and time of a finished run, and which kid you had open.

## One settings menu

| Page | What’s there |
| --- | --- |
| **Kinling** | Theme, motion, sounds and vibration, care alerts and quiet hours, your profile, the household, the widget |
| **Arcade look** | Arcade theme, block textures, gem finishes and shapes, letter tiles, board surface, with a live preview |
| **Arcade feel** | Animation and effects, how Block deals its pieces, swap hints, sound packs and volume, haptics, tray and live stats |
| **Arcade data** | Export runs, read how dealing and scoring work, or reset arcade stats |

Resetting arcade stats deletes your puzzle runs and boards from this phone. Your kids, coins and settings stay.

## Care alerts

Kinling can knock when a kid needs a bath, gets really hungry, is ready for bed, wants a cuddle, is about to hatch or has left you a note. Tap an alert to go straight to that kid. It disappears once any parent has helped.

The same need of the same kid never asks twice within three hours. Under **Settings → Kinling → Care alerts** you can pick quiet hours, choose what may knock or turn alerts off. On Android 13 and later, tap **Allow notifications** there first.

Alerts come from your own server, with no push service in between. The app listens live for about ten minutes after you leave it, and on Waydroid for as long as it runs. After that, Android checks roughly every 30 minutes for the kid you last had open.

Species ways, coins and care alerts need kinling-server 1.2.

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

The widget follows the kid selected in the nursery. Long-press the home screen, open Widgets and drag Kinling into place. Resize it from a square to a wide card and tap to return to that kid. Four dots show tummy, rest, cleanliness and comfort. A heart means there’s mail. The app updates the widget on visits and live changes. Android checks in the background roughly every 30 minutes while a widget is pinned or care alerts are on, and you’re online.

![Square and wide widgets across bright and dark themes](docs/screenshots/widget_preview_themes.png)

![Dark mode widgets across all six dark themes](docs/screenshots/widget_preview_dark.png)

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
