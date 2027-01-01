package dev.dyna.kinling

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** The same as [HangoutPhoneFrameTest], and next to it, as both take a while: a room as narrow as its owner is tall. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HangoutNarrowFrameTest : TidyLooper() {
    @Test
    fun hangingOutStaysInsideANarrowRoom() = HangoutFrameTest.staysInside(360, 520)
}
