package dev.dyna.kinling.widget

/** What the home screen shows. Names are persisted. */
enum class WidgetStyle(val label: String, val line: String) {
    LIVING_ROOM("Living Room", "The whole room, wall to wall"),
    STATUS_CARD("Status Card", "A portrait and all the news"),
    POCKET_WINDOW("Pocket Window", "A little window to peek through"),
}
