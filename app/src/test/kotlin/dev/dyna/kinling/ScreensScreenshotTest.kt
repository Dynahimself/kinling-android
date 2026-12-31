package dev.dyna.kinling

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
import dev.dyna.kinling.ui.theme.*
import java.time.Duration
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

internal val parent = Parent("p1", "Dyna", "Dada", AvatarColor.sage, Badge.star, null)
internal val session = Session("test_only", parent, "Our Nursery")
internal val mochi =
    KidSummary(
        "k1",
        "Mochi",
        Species.panda,
        Coat.classic,
        Spark.gentle,
        Stage.toddler,
        265,
        500,
        Mood.cozy,
        Pose.wave,
        Room.nursery,
        false,
        Accessory.leaf_crown,
        listOf(Accessory.none, Accessory.leaf_crown),
        Needs(82.0, 74.0, 91.0, 88.0, 65.0),
        "Dada! I saved you a spot on my rug.",
        1,
        null,
        "Lily",
        "2026-12-28T10:00:00Z",
    )

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [35],
    qualifiers = "w390dp-h844dp-xhdpi",
    application = android.app.Application::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensScreenshotTest {
    private fun render(
        file: String?,
        width: Int = 390,
        height: Int = 844,
        theme: Theme = Theme.STORYBOOK,
        inspect: (List<SemanticsNode>) -> Unit = {},
        screen: @Composable () -> Unit,
    ) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val view = ComposeView(activity)
        activity.setContentView(view)
        view.setContent {
            KinlingTheme(theme) {
                CompositionLocalProvider(LocalMotion provides Motion.STILL) {
                    val framed = file == "connect_portrait" || file?.startsWith("parent_picker") == true
                    Page(framed = framed) { screen() }
                }
            }
        }
        fun find(v: View): RootForTest? =
            v as? RootForTest
                ?: (v as? ViewGroup)?.let { g ->
                    (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) }
                }
        val root = find(view)!!
        val density = activity.resources.displayMetrics.density
        fun size(dp: Int) =
            View.MeasureSpec.makeMeasureSpec((dp * density).toInt(), View.MeasureSpec.EXACTLY)
        repeat(4) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(64))
            view.measure(size(width), size(height))
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            root.measureAndLayoutForTest()
        }
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        if (file != null) image.save(file) else image.recycle()
        val nodes = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
        inspect(nodes)
        val labels =
            nodes.flatMap { node ->
                val results = mutableListOf<TextLayoutResult>()
                node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
                results
            }
        check(labels.isNotEmpty())
        val cut =
            labels.filter { t ->
                t.multiParagraph.didExceedMaxLines ||
                    t.multiParagraph.height > t.size.height + 1 ||
                    (0 until t.lineCount).any {
                        t.getLineRight(it) - t.getLineLeft(it) > t.size.width + 1
                    }
            }
        check(cut.isEmpty()) {
            "$file $width x $height clipped ${cut.map { it.layoutInput.text.text }}"
        }
        view.disposeComposition()
        controller.pause().stop().destroy()
    }

    @Test
    fun connect() =
        render("connect_portrait") {
            Welcome(
                "100.97.162.110:8420",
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
                    Parent("p2", "Lily", "Mama", AvatarColor.rose, Badge.heart, null),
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
        AdoptScreen(false, null, {}, {})
    }

    @Test
    fun scaledSpecies() {
        for (width in listOf(320, 390)) {
            render("adopt_${width}_large", width, 1400, inspect = ::checkSpecies) {
                val large = Density(LocalDensity.current.density, fontScale = 1.3f)
                CompositionLocalProvider(LocalDensity provides large) {
                    AdoptScreen(false, null, {}, {})
                }
            }
        }
    }

    @Composable
    private fun preview() {
        Shell(Tab.Nursery, {}) { wide ->
            NurseryPreview(
                wide,
                session,
                listOf(mochi),
                mochi,
                Connection.Live,
                null,
                Theme.STORYBOOK,
                {},
                {},
                {},
                time = Daylight.Morning,
            )
        }
    }

    @Test fun phone() = render("nursery_preview_portrait") { preview() }

    @Test fun waydroid() = render("nursery_preview_landscape", 1050, 590) { preview() }

    @Test
    fun compact() {
        render(null, 320, 626) { preview() }
        render(null, 720, 360) { preview() }
        render(null, 320, 540, inspect = ::checkSpecies) { AdoptScreen(false, null, {}, {}) }
    }
}
