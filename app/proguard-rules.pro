-keep class dev.dyna.kinling.net.** { *; }
-keep enum dev.dyna.kinling.** { *; }
-keep class dev.dyna.kinling.KinlingApp
-keep class dev.dyna.kinling.MainActivity
-keep class dev.dyna.kinling.widget.** { *; }

# Room 2.6's consumer rules omit <init>() under R8 full mode, crashing WorkManagerInitializer on launch.
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}

# The puzzle arcade. Enum constants form the SharedPreferences, saved state, snapshot, SQLite and clip cache keys.
# Full keeps, so every release dex can be checked for them by name. Everything else remains
# eligible for shrinking and obfuscation.
-keep enum dev.dyna.nullblock.data.*,dev.dyna.nullblock.ui.ActiveGame,dev.dyna.nullblock.ui.Tab,dev.dyna.nullblock.ui.OpenSheet,dev.dyna.nullblock.ui.settings.SettingsTab,dev.dyna.nullblock.engine.GameMode,dev.dyna.nullblock.engine.BlockDealing,dev.dyna.nullblock.engine.DeathReason,dev.dyna.nullblock.engine.SpecialTileType,dev.dyna.nullblock.flux.Ability,dev.dyna.nullblock.audio.Sfx,dev.dyna.nullblock.telemetry.ModeFilter {
    public static final ** *;
}
-keep enum dev.dyna.nullblock.crystal.CrystalMode,dev.dyna.nullblock.crystal.CrystalColor,dev.dyna.nullblock.crystal.CrystalSpecial,dev.dyna.nullblock.crystal.CrystalAbility,dev.dyna.nullblock.crystal.CrystalEndReason,dev.dyna.nullblock.crystal.MegaComboKind,dev.dyna.nullblock.telemetry.CrystalModeFilter {
    public static final ** *;
}
-keep enum dev.dyna.nullblock.words.WordMode,dev.dyna.nullblock.words.WordCategory,dev.dyna.nullblock.words.WordDirection,dev.dyna.nullblock.words.WordAbility,dev.dyna.nullblock.words.WordEndReason,dev.dyna.nullblock.telemetry.WordModeFilter,dev.dyna.nullblock.telemetry.WordCategoryFilter {
    public static final ** *;
}

# The weather a family picked comes back by name, in the app and on the home screen.
-keep enum dev.dyna.kinling.art.SpaceWeather { *; }

# What a kid is up to, by name, in case anybody ever writes that down.
-keep enum dev.dyna.kinling.art.HangoutActivity,dev.dyna.kinling.art.EggPlay { *; }

# How a family has done up its rooms, what hangs on the home screen and which badge it wears, all kept by name.
-keep enum dev.dyna.kinling.art.RugStyle,dev.dyna.kinling.art.LampStyle,dev.dyna.kinling.art.RoomToy,dev.dyna.kinling.art.RoomProp,dev.dyna.kinling.data.ParentVibe,dev.dyna.kinling.widget.WidgetStyle { *; }

# Which drawer is open, which shelf of it, and the notes in it. Saved state brings them back by name.
-keep enum dev.dyna.kinling.ui.Panel,dev.dyna.kinling.ui.nursery.Shelf,dev.dyna.kinling.ui.scrapbook.Closeness { *; }
