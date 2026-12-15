package com.drivebeat.player.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.ui.theme.DbColors

/**
 * Small in-house icon set: the "DriveBeat Brand Icon Set" from Stitch, completed with Material icon
 * path data (Apache-2.0) so we avoid the large material-icons-extended dependency. Each icon is a 24x24 viewport, tinted by Icon().
 */
object DbIcons {
    val Play by icon("M7,5l12,7l-12,7z")
    val Pause by icon("M6,19h4V5H6v14zM14,5v14h4V5h-4z")
    val SkipNext by icon("M6,6l8,6l-8,6zM16.5,6h0.5a1,1 0 0 1 1,1v10a1,1 0 0 1 -1,1h-0.5a1,1 0 0 1 -1,-1V7a1,1 0 0 1 1,-1z")
    val SkipPrevious by icon("M18,6l-8,6l8,6zM7,6h0.5a1,1 0 0 1 1,1v10a1,1 0 0 1 -1,1H7a1,1 0 0 1 -1,-1V7a1,1 0 0 1 1,-1z")
    val Shuffle by icon(
        "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5V4h-5.5z" +
            "M14.83,13.41l-1.41,1.41 3.13,3.13L14.5,20H20v-5.5l-2.04,2.04 -3.13,-3.13z",
    )
    val Repeat by icon("M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2v4z")
    val RepeatOne by icon(
        "M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2v4zM13,15V9h-1l-2,1v1h1.5v4H13z",
    )
    private const val HEART = "M12,20.5s-7,-4.5 -7,-10a4,4 0 0 1 7,-2.6A4,4 0 0 1 19,10.5c0,5.5 -7,10 -7,10z"
    val Favorite by icon(fill = HEART, stroke = HEART)
    val FavoriteBorder by icon(stroke = HEART)
    val Download by icon("M19,9h-4V3H9v6H5l7,7 7,-7zM5,18v2h14v-2H5z")
    val Bookmark by icon("M17,3H7c-1.1,0 -1.99,0.9 -1.99,2L5,21l7,-3 7,3V5c0,-1.1 -0.9,-2 -2,-2z")
    val BookmarkAdd by icon(stroke = "M6,4h12a1,1 0 0 1 1,1v15l-7,-4l-7,4V5a1,1 0 0 1 1,-1zM12,8v4M10,10h4")
    val Library by icon(
        "M20,2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zm-2,5h-3v5.5" +
            "c0,1.38 -1.12,2.5 -2.5,2.5S10,13.88 10,12.5s1.12,-2.5 2.5,-2.5c0.57,0 1.08,0.19 1.5,0.51V5h4v2z" +
            "M4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6z",
    )
    val MusicNote by icon(
        "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z",
    )
    val Settings by icon(
        "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58" +
            "c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96" +
            "c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84" +
            "c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33" +
            "c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58" +
            "C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61" +
            "l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54" +
            "c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54" +
            "c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32" +
            "c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6" +
            "s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z",
    )
    val Cloud by icon(
        "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14" +
            "c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96z",
    )
    val CloudOff by icon(
        "M19.35,10.04C18.67,6.59 15.64,4 12,4c-1.48,0 -2.85,0.43 -4.01,1.17l1.46,1.46C10.21,6.23 11.08,6 12,6" +
            "c3.04,0 5.5,2.46 5.5,5.5v0.5H19c1.66,0 3,1.34 3,3 0,1.13 -0.64,2.11 -1.56,2.62l1.45,1.45" +
            "C23.16,18.16 24,16.68 24,15c0,-2.64 -2.05,-4.78 -4.65,-4.96zM3,5.27l2.75,2.74" +
            "C2.56,8.15 0,10.77 0,14c0,3.31 2.69,6 6,6h11.73l2,2L21,20.73 4.27,4 3,5.27z" +
            "M7.73,10l8,8H6c-2.21,0 -4,-1.79 -4,-4s1.79,-4 4,-4h1.73z",
    )
    val WifiOff by icon(
        "M23.64,7c-0.45,-0.34 -4.93,-4 -11.64,-4 -1.5,0 -2.89,0.19 -4.15,0.48L18.18,13.8 23.64,7z" +
            "M17.04,15.22L3.27,1.44 2,2.72l2.05,2.06C1.91,5.76 0.59,6.82 0.36,7l11.63,14.49 0.01,0.01 0.01,-0.01" +
            " 3.9,-4.86 3.32,3.32 1.27,-1.27 -3.46,-3.46z",
    )
    val Search by icon(
        "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16" +
            "c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5" +
            "S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z",
    )
    val Close by icon(
        "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z",
    )
    val Refresh by icon(
        "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6" +
            "h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78" +
            "L13,11h7V4l-2.35,2.35z",
    )
    val Delete by icon("M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6v12zM19,4h-3.5l-1,-1h-5l-1,1H5v2h14V4z")
    val CheckCircle by icon(
        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM10,17l-5,-5 1.41,-1.41" +
            "L10,14.17l7.59,-7.59L19,8l-9,9z",
    )
    val Error by icon(
        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zm1,15h-2v-2h2v2zm0,-4h-2V7h2v6z",
    )
    val Schedule by icon(
        "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20" +
            "c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z",
    )
    val Link by icon(
        "M3.9,12c0,-1.71 1.39,-3.1 3.1,-3.1h4V7H7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-1.9H7" +
            "c-1.71,0 -3.1,-1.39 -3.1,-3.1zM8,13h8v-2H8v2zm9,-6h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1" +
            "s-1.39,3.1 -3.1,3.1h-4V17h4c2.76,0 5,-2.24 5,-5s-2.24,-5 -5,-5z",
    )
    val QueueMusic by icon("M19,9H2v2h17V9zM19,5H2v2h17V5zM2,15h13v-2H2V15zM17,13v6l5,-3L17,13z")
    val Smartphone by icon(
        "M17,1.01L7,1c-1.1,0 -2,0.9 -2,2v18c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V3c0,-1.1 -0.9,-1.99 -2,-1.99z" +
            "M17,19H7V5h10v14z",
    )
    val PlayCircle by icon(
        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM10,16.5v-9l6,4.5 -6,4.5z",
    )
    val GraphicEq by icon("M7,18h2V6H7v12zM11,22h2V2h-2v20zM3,14h2v-4H3v4zM15,18h2V6h-2v12zM19,10v4h2v-4h-2z")
    val Folder by icon(
        "M20,6h-8l-2,-2H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8" +
            "c0,-1.1 -0.9,-2 -2,-2zM20,18H4V8h16v10z",
    )
    // Where a track comes from
    val SourceLocal by icon(
        stroke = "M3,7a2,2 0 0 1 2,-2h4l2,2h8a2,2 0 0 1 2,2v8a2,2 0 0 1 -2,2H5a2,2 0 0 1 -2,-2V7z" +
            "M12,11v4M10,13.5l2,1.5l2,-1.5",
    )
    val SourceYouTube by icon(
        fill = "M10,9l6,3l-6,3z",
        stroke = "M6.5,5h11a4,4 0 0 1 4,4v6a4,4 0 0 1 -4,4h-11a4,4 0 0 1 -4,-4V9a4,4 0 0 1 4,-4z",
    )
    val SourceZing by icon(stroke = "M3,12a9,9 0 1 0 18,0a9,9 0 1 0 -18,0M8.5,9h7l-7,6h7")
    val OfflinePin by icon(stroke = "M12,3a9,9 0 1 0 9,9M12,8v5M9.5,10.5l2.5,2.5l2.5,-2.5M8.5,16.5h7")

    /** Logo without its speed ring, for small sizes. Same artwork as drawable/ic_notification. */
    val Brand by lazy(LazyThreadSafetyMode.NONE) {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 52f, viewportHeight = 52f)
            .addGroup(translationX = -20.5f, translationY = -18f)
            .addPath(
                nodes(
                    "M24,39a3,3 0 0 1 6,0v10a3,3 0 0 1 -6,0zM35,29a3,3 0 0 1 6,0v30a3,3 0 0 1 -6,0z" +
                        "M48,29.5C48,27.6 50.1,26.5 51.7,27.5L67.7,37.8C69.1,38.7 69.1,40.8 67.7,41.7L51.7,52C50.1,53 48,51.9 48,50V29.5Z",
                ),
                fill = SolidColor(Color.Black),
            )
            .clearGroup()
            .build()
    }

    /** Two-coloured: draw it with Color.Unspecified as tint. */
    val MiniBubble by lazy(LazyThreadSafetyMode.NONE) {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                nodes(
                    "M20.00,12.00A8,8 0 0 1 19.02,15.84M16.99,18.25A8,8 0 0 1 13.38,19.88M10.22,19.80A8,8 0 0 1 6.70,17.99M4.79,15.47A8,8 0 0 1 4.01,11.59" +
                        "M4.79,8.53A8,8 0 0 1 7.34,5.50M10.22,4.20A8,8 0 0 1 14.18,4.30M16.99,5.75A8,8 0 0 1 19.38,8.90",
                ),
                stroke = SolidColor(DbColors.TextPrimary),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            )
            .addPath(nodes("M9,12a3,3 0 1 0 6,0a3,3 0 1 0 -6,0"), fill = SolidColor(DbColors.Lime))
            .build()
    }

    val ArrowBack by icon("M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z")
    val Add by icon("M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z")
    val OpenInNew by icon(
        "M19,19H5V5h7V3H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2v-7h-2v7z" +
            "M14,3v2h3.59l-9.83,9.83 1.41,1.41L19,6.41V10h2V3h-7z",
    )
}

private fun nodes(pathData: String) = PathParser().parsePathString(pathData).toNodes()

private fun icon(fill: String? = null, stroke: String? = null) = lazy(LazyThreadSafetyMode.NONE) {
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        fill?.let { addPath(nodes(it), fill = SolidColor(Color.Black)) }
        stroke?.let {
            addPath(
                nodes(it),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
}

/** Icon of the place a track comes from; [app] is the display name of an external player. */
fun sourceIcon(type: SourceType, app: String?): ImageVector = when {
    type == SourceType.LOCAL -> DbIcons.SourceLocal
    type == SourceType.ONLINE -> DbIcons.Cloud
    app.orEmpty().contains("youtube", ignoreCase = true) -> DbIcons.SourceYouTube
    app.orEmpty().contains("zing", ignoreCase = true) -> DbIcons.SourceZing
    else -> DbIcons.Smartphone
}
