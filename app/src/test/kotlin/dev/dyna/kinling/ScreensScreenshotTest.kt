package dev.dyna.kinling

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import dev.dyna.kinling.data.*
import dev.dyna.kinling.ui.scrapbook.*
import dev.dyna.kinling.widget.WidgetRenderer
import org.robolectric.RuntimeEnvironment
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.adopt.AdoptScreen
import dev.dyna.kinling.ui.connect.*
import dev.dyna.kinling.ui.games.LocalArcade
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.ArcadeHost
import dev.dyna.nullblock.ui.theme.LocalHouse
import java.time.Duration
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [35],
    qualifiers = "w390dp-h844dp-xhdpi",
    application = android.app.Application::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensScreenshotTest : ScreenHarness() {
    @Test
    fun connect() =
        render("connect_portrait") {
            Welcome(
                "100.64.0.1:8420",
                "test",
                Health(true, "kinling-server", "1", "Our Nursery", true, null, 2, 1),
                false,
                null,
                {},
                {},
                {},
                {},
            )
        }

    /** Every need running out at once. Each level lies across the end of its bar, so it has to read on the bar and beside it. */
    @Test
    fun lowNeedsReadInEveryTheme() {
        val levels = listOf(3, 15, 18, 24, 29)
        val kid = with(levels.map { it.toDouble() }) { mochi.copy(needs = Needs(this[0], this[1], this[2], this[3], this[4])) }
        for (theme in Theme.entries) render("low_needs_nord".takeIf { theme == Theme.NORD_SLATE }, theme = theme, inspect = { nodes ->
            val p = theme.palette()
            for ((level, shade) in levels.zip(listOf(p.butter, p.lavender, p.sky, p.rose, p.sage))) {
                val label = nodes.single { it.config.getOrNull(SemanticsProperties.Text)?.singleOrNull()?.text == "$level%" }
                val laid = mutableListOf<TextLayoutResult>()
                label.config[SemanticsActions.GetTextLayoutResult].action!!(laid)
                val color = laid.single().layoutInput.style.color
                check(color != p.ink) { "$theme doesn't warn about $level%" }
                for (ground in listOf(shade, p.card)) check(contrast(color, ground) >= 4.5f) {
                    "$theme $level% reads ${contrast(color, ground)} on $ground"
                }
            }
        }) { preview(kid = kid) }
    }

    @Test
    fun profiles() {
        render("parent_picker_portrait") { profilesContent() }
        render("parent_picker_cottage", theme = Theme.COTTAGE) { profilesContent() }
    }

    @Composable
    private fun profilesContent() {
        ParentPicker(
            Verified(
                true,
                "Our Nursery",
                listOf(
                    parent,
                    Parent("p2", "Sam", "Mama", AvatarColor.rose, Badge.heart, null),
                ),
            ),
            false,
            null,
            {},
            {},
            {},
        )
    }

    private fun checkSpecies(nodes: List<SemanticsNode>) {
        val tiles = Species.entries.map { species ->
            val label = species.label()
            val tile = nodes.single {
                it.config.getOrNull(SemanticsProperties.ContentDescription) == listOf(label)
            }
            val text = nodes.single {
                it.config.getOrNull(SemanticsProperties.Text)?.singleOrNull()?.text == label
            }
            val layouts = mutableListOf<TextLayoutResult>()
            text.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            val layout = layouts.single()
            check(layout.lineCount <= label.split(' ').size) { "Split word in $label" }
            val inset = with(layout.layoutInput.density) { 4.dp.toPx() }
            val left = text.positionInRoot.x - tile.positionInRoot.x
            check(left >= inset && left + text.size.width <= tile.size.width - inset) {
                "Crowded label: $label"
            }
            tile
        }
        for (row in tiles.groupBy { it.positionInRoot.y }.values) {
            check(row.map { it.size.height }.distinct().size == 1) { "Uneven species row" }
        }
    }

    @Test
    fun adopt() = render("adopt_portrait", height = 980, inspect = ::checkSpecies) {
        AdoptScreen(false, null, {}, Catalog.bundled(LocalContext.current)::nature) {}
    }

    @Test
    fun scaledSpecies() {
        for (width in listOf(320, 390)) {
            render("adopt_${width}_large", width, 1400, inspect = ::checkSpecies) {
                val large = Density(LocalDensity.current.density, fontScale = 1.3f)
                CompositionLocalProvider(LocalDensity provides large) {
                    AdoptScreen(false, null, {}, Catalog.bundled(LocalContext.current)::nature) {}
                }
            }
        }
    }

    @Test fun phone() = render("nursery_live_portrait") { preview() }
    @Test fun waydroid() = render("nursery_live_landscape",1050,590,Theme.COTTAGE) { preview() }
    @Test fun egg() = render("nursery_egg_portrait",theme=Theme.COTTAGE) {
        preview(kid=mochi.copy(stage=Stage.egg,growthXp=24,nextStageXp=50,unreadNotesCount=0))
    }
    @Test fun cooking()=render("care_sheet_portrait") { preview(Panel.Food) }
    @Test fun game()=render("minigame_portrait",theme=Theme.STICKERBOOK) { preview(game=Game.star_catch) }
    @Test fun shortWindow() = render("game_short_landscape",720,360) { preview(game=Game.block_tower) }
    @Test fun narrow() = render("nursery_small_portrait",320,660,Theme.STICKERBOOK) {
        val home=sample()
        remember(home) {
            home.store.update(mochi.copy(name="Basil",id="k2",species=Species.otter))
            home.store.update(mochi.copy(name="Juniper",id="k3",species=Species.bunny))
            home.connection=Connection.Retrying
            Unit
        }
        Household(home,time=Daylight.Morning)
    }
    @Test fun coinsAndAlert() {
        render("nursery_coins_alert_portrait") { preview(kid=dusty) }
        render("nursery_coins_alert_small",320,700,Theme.STICKERBOOK) { preview(kid=noodle,coins=1480) }
        render("nursery_coins_alert_landscape",1050,590,Theme.COTTAGE) { preview(kid=fig,coins=7) }
        render(null,320,626,Theme.COTTAGE) { preview(kid=fig,coins=99999) }
    }
    @Test fun pricedCare() {
        render("care_sheet_coins_portrait") { preview(Panel.Food,kid=fig,coins=11) }
        render("care_sheet_bath_portrait",theme=Theme.STICKERBOOK) { preview(Panel.Bath,kid=dusty) }
        render("care_sheet_bedtime_portrait",theme=Theme.COTTAGE) { preview(Panel.Bedtime,kid=noodle) }
        render("care_sheet_small",320,640) { preview(Panel.Food,kid=dusty,coins=0) }
        render(null) { preview(Panel.Food,coins=null) }
    }
    @Test fun emptyJar() {
        render("nursery_shortage_portrait") { preview(kid=fig,coins=8) {
            fail(ApiError(409,"insufficient_coins","You need 14 coins (you have 8)",required=14,balance=8))
        } }
        render("coin_jar_offline") { preview(Panel.Coins) }
    }
    @Test fun preferences() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        render("settings_portrait",height=1850) { preview(tab=Tab.Settings) }
        render("settings_landscape",1024,1240) { preview(tab=Tab.Settings) }
    }
    @Test fun preferencesBeforePermission()=render("settings_permission_small",320,2160,Theme.COTTAGE) { preview(tab=Tab.Settings) }

    @Test fun scrapbook() {
        chapter(Chapter.Memories,"scrapbook_memories_portrait",height=1240)
        chapter(Chapter.Growth,"scrapbook_growth_portrait",height=2880,theme=Theme.COTTAGE)
        chapter(Chapter.Notes,"scrapbook_notes_portrait",theme=Theme.STICKERBOOK)
    }

    @Test fun scrapbookFitsEveryWindow() {
        chapter(Chapter.Memories,"scrapbook_memories_small",320,900,Theme.STICKERBOOK,"p2")
        chapter(Chapter.Memories,"scrapbook_memories_landscape",1050,590,Theme.COTTAGE)
        chapter(Chapter.Growth,"scrapbook_growth_small",320,3160,Theme.STICKERBOOK,
            tapped=Tapped("pr4",book.promises.last(),PromiseStatus.kept))
        chapter(Chapter.Growth,"scrapbook_growth_landscape",1050,1960,tapped=Tapped("pr1"),error="Couldn’t reach your household.")
        for(theme in Theme.entries) chapter(Chapter.Growth,null,412,3000,theme,
            data=book.copy(keepsakes=emptyList(),promises=emptyList(),coParentHighlights=emptyList()),
            totals=ActionStats(0,emptyMap(),emptyMap(),emptyList()))
        for(width in listOf(320,390)) {
            chapter(Chapter.Memories,null,width,1900,Theme.COTTAGE,scale=1.3f)
            chapter(Chapter.Growth,if(width==320) "scrapbook_growth_large" else null,width,3900,Theme.COTTAGE,scale=1.3f)
        }
        chapter(Chapter.Growth,null,720,360)
    }

    @Test fun doodles() = render("doodles_family",600,560) { doodleSheet(ThemeShelf.ORIGINALS) }

    @Test fun widgets() = widgetSheet(ThemeShelf.ORIGINALS,"widget_preview_themes")
    @Test fun brightWidgets() = widgetSheet(ThemeShelf.BRIGHT,"widget_preview_bright")

    @Test fun compact() {
        render(null,320,626) { preview() }
        render(null,720,360) { preview() }
        render(null,320,540,inspect=::checkSpecies) { AdoptScreen(false,null,{},Catalog.bundled(LocalContext.current)::nature) {} }
        render(null,320,560,theme=Theme.STICKERBOOK) { preview(Panel.Clothes) }
        render(null,840,450) { preview(Panel.Play) }
    }
}
