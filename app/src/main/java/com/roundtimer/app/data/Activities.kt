package com.roundtimer.app.data

/** Built-in activities shown on the home screen. "其他" lets the user type a name. */
data class ActivityType(val id: String, val label: String, val emoji: String)

object Activities {
    val Running = ActivityType("running", "跑步", "🏃")
    val Rowing = ActivityType("rowing", "划船機", "🚣")
    val Cycling = ActivityType("cycling", "腳踏車", "🚴")
    val Stairs = ActivityType("stairs", "階梯機", "🪜")
    val Shadowboxing = ActivityType("shadowboxing", "空拳", "🥊")
    const val OTHER_ID = "other"

    val builtIn = listOf(Running, Rowing, Cycling, Stairs, Shadowboxing)

    fun other(name: String) = ActivityType(OTHER_ID, name, "✏️")

    /** Name to show for a logged activity: built-in label, or the user's own text for "其他". */
    fun emojiFor(label: String): String = builtIn.firstOrNull { it.label == label }?.emoji ?: "✏️"
}
