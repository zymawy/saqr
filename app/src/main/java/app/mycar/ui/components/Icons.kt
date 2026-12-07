package app.mycar.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Stroke icons from the mockup (24 px grid). Path data is ported from mockup/js/icons.js. */
enum class McIcon(private val pathData: String) {
    BACK("M19 12 H5 M11 6 l-6 6 6 6"),

    /** The Saqr mark: a falcon head in profile. Drawn for this app, not taken from any brand. */
    FALCON("M5.5 21 C4 13 6 6 11.5 4 c2.2-.8 4.4-.2 6 1.4 l3.6 3.4 c.6 2-.2 3.8-2 5 c.2-1.6-.6-2.8-2.4-3.4 c-2.4 2.4-3.2 5.8-2.9 10.6 M10.5 8 l4 1 M13.3 10.4 h.01"),
    HOME("M3 11 l9-8 9 8 M5 10 v10 h5 v-6 h4 v6 h5 V10"),
    CLOSE("M6 6 l12 12 M18 6 L6 18"),
    SEND("M3 5 h13 v10 H3 z M7.5 19 h4 M9.5 15 v4 M15 11 l6-6 M16 5 h5 v5"),
    GRID("M4 4 h6 v6 H4 z M14 4 h6 v6 h-6 z M4 14 h6 v6 H4 z M14 14 h6 v6 h-6 z"),
    SEARCH("M11 4 a7 7 0 1 0 0 14 7 7 0 0 0 0 -14 z M20 20 l-4-4"),
    MAP("M9 4 L3 6 v14 l6-2 6 2 6-2 V4 l-6 2-6-2 z M9 4 v14 M15 6 v14"),
    PLAY("M7 4 l13 8-13 8 z"),
    PAUSE("M8 5 v14 M16 5 v14"),
    PLAY_PAUSE("M4 5 l9 7-9 7 z M17 6 v12 M21 6 v12"),
    NEXT("M6 5 l9 7-9 7 z M18 5 v14"),
    PREV("M18 5 l-9 7 9 7 z M6 5 v14"),
    MUSIC("M9 18 V5 l11-2 v13 M9 18 a3 3 0 1 1 -6 0 3 3 0 0 1 6 0 z M20 16 a3 3 0 1 1 -6 0 3 3 0 0 1 6 0 z"),
    TV("M3 6 h18 v12 H3 z M8 21 h8"),
    FOLDER("M3 6 h6 l2 2 h10 v11 H3 z"),
    GLOBE("M12 3 a9 9 0 1 0 0 18 9 9 0 0 0 0 -18 z M3 12 h18 M12 3 c3 3 3 15 0 18 M12 3 c-3 3-3 15 0 18"),
    BOOK("M4 5 h6 a2 2 0 0 1 2 2 v13 a2 2 0 0 0 -2 -2 H4 z M20 5 h-6 a2 2 0 0 0 -2 2 v13 a2 2 0 0 1 2 -2 h6 z"),
    MOON("M20 14 A8 8 0 0 1 10 4 a8 8 0 1 0 10 10 z"),
    CAMERA("M4 8 h4 l2-3 h4 l2 3 h4 v11 H4 z M12 11 a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0 -7 z"),
    CLOUD("M7 18 a4 4 0 0 1 0 -8 5 5 0 0 1 9.5 -1 A4.5 4.5 0 0 1 17 18 z"),
    CAL("M4 6 h16 v14 H4 z M4 10 h16 M8 3 v4 M16 3 v4"),
    SLIDERS("M4 7 h9 M17 7 h3 M13 5 v4 M4 17 h3 M11 17 h9 M7 15 v4 M4 12 h16"),
    CAR("M5 16 v3 h3 v-3 M16 16 v3 h3 v-3 M3 16 v-4 l2-5 h14 l2 5 v4 z M3 12 h18"),
    FUEL("M5 20 V5 a1 1 0 0 1 1 -1 h7 a1 1 0 0 1 1 1 v15 M4 20 h11 M14 9 h2 a2 2 0 0 1 2 2 v5 a1.5 1.5 0 0 0 3 0 V8 l-3-3 M7 8 h5"),
    CLOCK("M12 3 a9 9 0 1 0 0 18 9 9 0 0 0 0 -18 z M12 7 v5 l3 2"),
    COIN("M12 3 a9 9 0 1 0 0 18 9 9 0 0 0 0 -18 z M12 7 v10 M9.5 9.8 c0-1.4 1.2-2 2.5-2 s2.5.6 2.5 1.8-1.2 1.6-2.5 2-2.5.7-2.5 2 1.2 1.8 2.5 1.8 2.5-.6 2.5-2"),
    TIRE("M12 3 a9 9 0 1 0 0 18 9 9 0 0 0 0 -18 z M12 8 a4 4 0 1 0 0 8 4 4 0 0 0 0 -8 z M12 3 v5 M12 16 v5 M3 12 h5 M16 12 h5"),
    BATTERY("M3 8 h15 v8 H3 z M21 11 v2 M7 11 v2 M11 11 v2"),
    THERMO("M10 14 V5 a2 2 0 0 1 4 0 v9 a4 4 0 1 1 -4 0 z"),
    GAUGE("M4 17 a8 8 0 1 1 16 0 M12 17 l4-5"),
    WRENCH("M14 6 a4 4 0 0 0 5 5 l-9 9 a2.5 2.5 0 0 1 -3.5 -3.5 l9-9 a4 4 0 0 0 -1.5 -1.5 z"),
    DOWNLOAD("M12 4 v11 M7 11 l5 5 5-5 M5 20 h14"),
    USB("M12 3 v14 M9 6 l3-3 3 3 M12 12 l5-3 V7 M12 14 l-5-3 V9 M12 17 a2 2 0 1 0 0 4 2 2 0 0 0 0 -4 z"),
    LINK("M10 14 a4 4 0 0 0 5.7 0 l3-3 a4 4 0 0 0 -5.7 -5.7 l-1 1 M14 10 a4 4 0 0 0 -5.7 0 l-3 3 a4 4 0 0 0 5.7 5.7 l1-1"),
    QR("M4 4 h6 v6 H4 z M14 4 h6 v6 h-6 z M4 14 h6 v6 H4 z M14 14 h3 v3 h-3 z M20 14 v6 h-3 M14 20 h.01"),
    PHONE("M8 3 h8 a1 1 0 0 1 1 1 v16 a1 1 0 0 1 -1 1 H8 a1 1 0 0 1 -1 -1 V4 a1 1 0 0 1 1 -1 z M11 18 h2"),
    TRASH("M5 7 h14 M9 7 V4 h6 v3 M7 7 l1 13 h8 l1-13"),
    REFRESH("M20 11 a8 8 0 0 0 -14 -4 L4 9 M4 4 v5 h5 M4 13 a8 8 0 0 0 14 4 l2-2 M20 20 v-5 h-5"),
    CHECK("M5 12 l5 5 9-10"),
    WARN("M12 3 l10 18 H2 z M12 10 v5 M12 18 h.01"),
    SPEAKER("M4 9 h4 l5-4 v14 l-5-4 H4 z M16 9 a4 4 0 0 1 0 6 M18.5 6.5 a8 8 0 0 1 0 11"),
    HEADPHONES("M4 15 v-3 a8 8 0 0 1 16 0 v3 M4 15 h3 v5 H5 a1 1 0 0 1 -1 -1 z M20 15 h-3 v5 h2 a1 1 0 0 0 1 -1 z"),
    SUN("M12 8 a4 4 0 1 0 0 8 4 4 0 0 0 0 -8 z M12 2 v3 M12 19 v3 M2 12 h3 M19 12 h3 M5 5 l2 2 M17 17 l2 2 M19 5 l-2 2 M7 17 l-2 2"),
    MIRROR("M3 6 h7 v12 H3 z M14 6 h7 v12 h-7 z M12 3 v18"),
    PLUS("M12 5 v14 M5 12 h14"),
    CHEV("M9 5 l7 7-7 7"),
    ROUTE("M6 19 a2 2 0 1 0 0 -4 2 2 0 0 0 0 4 z M18 9 a2 2 0 1 0 0 -4 2 2 0 0 0 0 4 z M8 17 h6 a3 3 0 0 0 0 -6 h-4 a3 3 0 0 1 0 -6 h6"),
    MOUNTAIN("M3 19 l6-11 4 7 3-4 5 8 z"),
    BELL("M6 17 v-6 a6 6 0 0 1 12 0 v6 l2 2 H4 z M10 21 h4"),
    WIFI("M3 9 a14 14 0 0 1 18 0 M6 12.5 a9 9 0 0 1 12 0 M9 16 a4.5 4.5 0 0 1 6 0 M12 19.5 h.01"),
    SNOW("M12 3 v18 M4 7.5 l16 9 M4 16.5 l16-9 M9 4 l3 2 3-2 M9 20 l3-2 3 2"),
    FAN("M12 10.5 C10 6 12 3 15 4 s2 5-3 6.5 M13.5 12 c4.5-2 7.5 0 7 3 s-5 2-6.5-3 M12 13.5 C14 18 12 21 9 20 s-2-5 3-6.5 M10.5 12 C6 14 3 12 3.5 9 s5-2 6.5 3"),
    SMILE("M12 3 a9 9 0 1 0 0 18 9 9 0 0 0 0 -18 z M8.5 14 a4 4 0 0 0 7 0 M9 9.5 h.01 M15 9.5 h.01"),
    FLAG("M5 21 V4 M5 4 h12 l-2 4 2 4 H5"),
    SIGNAL("M4 19 v-3 M9 19 v-6 M14 19 v-9 M19 19 V5"),
    TURN("M9 20 v-9 a3 3 0 0 1 3 -3 h7 M15 4 l4 4-4 4"),
    UP("M12 20 V5 M6 11 l6-6 6 6"),
    LOCK("M6 11 h12 v9 H6 z M8 11 V8 a4 4 0 0 1 8 0 v3"),
    LIST("M8 6 h13 M8 12 h13 M8 18 h13 M3 6 h.01 M3 12 h.01 M3 18 h.01"),
    CHART("M4 20 V4 M4 20 h16 M8 16 v-5 M12 16 V8 M16 16 v-3"),
    DROP("M12 3 s6 6.5 6 11 a6 6 0 0 1 -12 0 c0-4.5 6-11 6-11 z"),
    EDIT("M4 20 h4 L19 9 l-4-4 L4 16 z"),
    IMAGE("M3 5 h18 v14 H3 z M3 16 l5-5 4 4 3-3 6 6 M16 9 h.01"),
    INFO("M12 3 a9 9 0 1 0 0 18 9 9 0 0 0 0 -18 z M12 11 v5 M12 8 h.01"),
    SEAT("M8 3 c2 0 3 1 3 3 v7 h6 a2 2 0 0 1 2 2 v3 h-3 v3 H8 v-3 H6 V6 a3 3 0 0 1 2 -3 z"),
    WINDOW("M4 6 h16 v13 H4 z M4 11 h16 M12 11 v8"),
    POWER("M12 3 v8 M6.5 6.5 a8 8 0 1 0 11 0"),
    ORBIT("M12 9.5 a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0 -5 z M12 3 v3 M12 18 v3 M3 12 h3 M18 12 h3"),
    SPARKLE("M12 3 l2 6 6 2-6 2-2 6-2-6-6-2 6-2 z"),
    STAR("M12 3 l2.7 5.6 6.1.9-4.4 4.3 1 6.1 L12 17 l-5.4 2.9 1-6.1 L3.2 9.5 l6.1-.9 z"),
    HIDE("M3 3 l18 18 M10.6 6.2 A9.8 9.8 0 0 1 12 6 c5 0 8.5 4 9.5 6 a13 13 0 0 1 -2.6 3.4 M6.3 7.7 A13 13 0 0 0 2.5 12 c1 2 4.5 6 9.5 6 a9.6 9.6 0 0 0 3.6 -0.7 M9.9 9.9 a3 3 0 0 0 4.2 4.2"),
    ;

    val vector: ImageVector by lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(pathData),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }
}

/** [flip] mirrors direction icons (back, chevron) in RTL. Leave it off for physical arrows. */
@Composable
fun Ic(
    icon: McIcon,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    flip: Boolean = false,
) {
    val mirrored = flip && LocalLayoutDirection.current == LayoutDirection.Rtl
    Icon(icon.vector, null, modifier.size(size).scale(if (mirrored) -1f else 1f, 1f), tint)
}
