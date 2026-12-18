package com.crichub.app.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object CricHubIcons {
    val Home: ImageVector by lazy {
        outlineIcon("CricHubHome") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 10.5f)
                lineTo(12f, 3f)
                lineTo(21f, 10.5f)
                verticalLineTo(20f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 21f)
                horizontalLineTo(4f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3f, 20f)
                close()
                moveTo(9.2f, 21f)
                verticalLineTo(13.8f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.2f, 12.8f)
                horizontalLineTo(13.8f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.8f, 13.8f)
                verticalLineTo(21f)
            }
        }
    }

    val Matches: ImageVector by lazy {
        outlineIcon("CricHubMatches") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Tilted cricket bat blade capsule
                moveTo(5.2f, 14.0f)
                lineTo(13.8f, 5.4f)
                curveTo(14.5f, 4.7f, 15.6f, 4.7f, 16.3f, 5.4f)
                lineTo(17.6f, 6.7f)
                curveTo(18.3f, 7.4f, 18.3f, 8.5f, 17.6f, 9.2f)
                lineTo(9.0f, 17.8f)
                curveTo(8.3f, 18.5f, 7.2f, 18.5f, 6.5f, 17.8f)
                lineTo(5.2f, 16.5f)
                curveTo(4.5f, 15.8f, 4.5f, 14.7f, 5.2f, 14.0f)
                close()
                // Bat handle
                moveTo(16.9f, 6.1f)
                lineTo(19.5f, 3.5f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Cricket ball beside bat
                moveTo(19.6f, 17.2f)
                arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 14.8f, 17.2f)
                arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.6f, 17.2f)
                close()
            }
        }
    }

    val Trophy: ImageVector by lazy {
        outlineIcon("CricHubTrophy") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 4f)
                horizontalLineTo(17.5f)
                verticalLineTo(9f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.5f, 9f)
                close()
                // Left handle
                moveTo(6.5f, 5.5f)
                horizontalLineTo(4.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 3f, 7f)
                verticalLineTo(8.2f)
                arcTo(2.8f, 2.8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 5.8f, 11f)
                horizontalLineTo(6.7f)
                // Right handle
                moveTo(17.5f, 5.5f)
                horizontalLineTo(19.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21f, 7f)
                verticalLineTo(8.2f)
                arcTo(2.8f, 2.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.2f, 11f)
                horizontalLineTo(17.3f)
                // Stem and pedestal
                moveTo(12f, 14.5f)
                verticalLineTo(19f)
                moveTo(8f, 21f)
                horizontalLineTo(16f)
                moveTo(9.5f, 19f)
                horizontalLineTo(14.5f)
            }
        }
    }

    val Teams: ImageVector by lazy {
        outlineIcon("CricHubTeams") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Primary user head
                moveTo(12.2f, 7.2f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 5.8f, 7.2f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12.2f, 7.2f)
                close()
                // Primary shoulders
                moveTo(3f, 20f)
                verticalLineTo(18.2f)
                arcTo(4.2f, 4.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 7.2f, 14f)
                horizontalLineTo(10.8f)
                arcTo(4.2f, 4.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15f, 18.2f)
                verticalLineTo(20f)
                // Secondary overlapping user
                moveTo(15.6f, 4.3f)
                arcTo(3.0f, 3.0f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.6f, 10.1f)
                moveTo(17.8f, 14.2f)
                arcTo(4.0f, 4.0f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21f, 18.1f)
                verticalLineTo(20f)
            }
        }
    }

    val Pin: ImageVector by lazy {
        outlineIcon("CricHubPin") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 21f)
                curveTo(12f, 21f, 18.5f, 15.2f, 18.5f, 9.8f)
                arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 5.5f, 9.8f)
                curveTo(5.5f, 15.2f, 12f, 21f, 12f, 21f)
                close()
                moveTo(14.3f, 9.8f)
                arcTo(2.3f, 2.3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.7f, 9.8f)
                arcTo(2.3f, 2.3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 14.3f, 9.8f)
                close()
            }
        }
    }

    val Bell: ImageVector by lazy {
        outlineIcon("CricHubBell") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.2f, 9.5f)
                arcTo(5.8f, 5.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.8f, 9.5f)
                curveTo(17.8f, 14.8f, 20f, 16.5f, 20f, 16.5f)
                horizontalLineTo(4f)
                curveTo(4f, 16.5f, 6.2f, 14.8f, 6.2f, 9.5f)
                close()
                moveTo(10.2f, 19.5f)
                arcTo(1.9f, 1.9f, 0f, isMoreThanHalf = false, isPositiveArc = false, 13.8f, 19.5f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        outlineIcon("CricHubPlus") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val Close: ImageVector by lazy {
        outlineIcon("CricHubClose") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }
    }

    val ArrowRight: ImageVector by lazy {
        outlineIcon("CricHubArrowRight") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 12f)
                horizontalLineTo(19f)
                moveTo(13.5f, 6.5f)
                lineTo(19f, 12f)
                lineTo(13.5f, 17.5f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        outlineIcon("CricHubChevronLeft") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15f, 6f)
                lineTo(9f, 12f)
                lineTo(15f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        outlineIcon("CricHubChevronRight") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 6f)
                lineTo(15f, 12f)
                lineTo(9f, 18f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        outlineIcon("CricHubChevronDown") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val Check: ImageVector by lazy {
        outlineIcon("CricHubCheck") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7.5f)
            }
        }
    }

    val Bolt: ImageVector by lazy {
        outlineIcon("CricHubBolt") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(13f, 2.5f)
                lineTo(4.5f, 13.5f)
                horizontalLineTo(12f)
                lineTo(11f, 21.5f)
                lineTo(19.5f, 10.5f)
                horizontalLineTo(12f)
                close()
            }
        }
    }

    val Sliders: ImageVector by lazy {
        outlineIcon("CricHubSliders") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6.5f)
                horizontalLineTo(9f)
                moveTo(13f, 6.5f)
                horizontalLineTo(20f)
                moveTo(9f, 4.5f)
                verticalLineTo(8.5f)
                moveTo(4f, 12f)
                horizontalLineTo(15f)
                moveTo(19f, 12f)
                horizontalLineTo(20f)
                moveTo(15f, 10f)
                verticalLineTo(14f)
                moveTo(4f, 17.5f)
                horizontalLineTo(7f)
                moveTo(11f, 17.5f)
                horizontalLineTo(20f)
                moveTo(7f, 15.5f)
                verticalLineTo(19.5f)
            }
        }
    }

    val Undo: ImageVector by lazy {
        outlineIcon("CricHubUndo") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 14f)
                lineTo(4f, 9f)
                lineTo(9f, 4f)
                moveTo(4f, 9f)
                horizontalLineTo(14.5f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 14.5f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.5f, 20f)
                horizontalLineTo(11f)
            }
        }
    }

    val Share: ImageVector by lazy {
        outlineIcon("CricHubShare") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.5f)
                verticalLineTo(14.5f)
                moveTo(7.5f, 8f)
                lineTo(12f, 3.5f)
                lineTo(16.5f, 8f)
                moveTo(5f, 14f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 7f, 21f)
                horizontalLineTo(17f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19f, 19f)
                verticalLineTo(14f)
            }
        }
    }

    val Search: ImageVector by lazy {
        outlineIcon("CricHubSearch") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17f, 10.5f)
                arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4f, 10.5f)
                arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17f, 10.5f)
                close()
                moveTo(15.5f, 15.5f)
                lineTo(20.5f, 20.5f)
            }
        }
    }

    val Replay: ImageVector by lazy {
        outlineIcon("CricHubReplay") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 12f)
                arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = false, 6.5f, 6.2f)
                lineTo(4f, 8.7f)
                moveTo(4f, 4.2f)
                verticalLineTo(8.7f)
                horizontalLineTo(8.5f)
            }
        }
    }

    val CloudSync: ImageVector by lazy {
        outlineIcon("CricHubCloudSync") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7.5f, 17.5f)
                horizontalLineTo(16.8f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 17.4f, 9.6f)
                arcTo(5.4f, 5.4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 6.9f, 8.5f)
                arcTo(3.9f, 3.9f, 0f, isMoreThanHalf = false, isPositiveArc = false, 7.5f, 17.5f)
                close()
            }
        }
    }

    val Globe: ImageVector by lazy {
        outlineIcon("CricHubGlobe") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
                close()
                moveTo(3f, 12f)
                horizontalLineTo(21f)
                moveTo(12f, 3f)
                curveTo(14.8f, 6.4f, 14.8f, 17.6f, 12f, 21f)
                curveTo(9.2f, 17.6f, 9.2f, 6.4f, 12f, 3f)
                close()
            }
        }
    }

    val Calendar: ImageVector by lazy {
        outlineIcon("CricHubCalendar") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6f, 4f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 6f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18f, 21f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4f, 19f)
                close()
                moveTo(4f, 9.5f)
                horizontalLineTo(20f)
                moveTo(8f, 2.5f)
                verticalLineTo(5.5f)
                moveTo(16f, 2.5f)
                verticalLineTo(5.5f)
            }
        }
    }

    val Info: ImageVector by lazy {
        outlineIcon("CricHubInfo") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
                close()
                moveTo(12f, 16f)
                verticalLineTo(11.5f)
                moveTo(12f, 8.5f)
                verticalLineTo(8.4f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        outlineIcon("CricHubEdit") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(11f, 4f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 2f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 4f, 22f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20f, 20f)
                verticalLineTo(13f)
                moveTo(18.5f, 2.5f)
                arcTo(2.121f, 2.121f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.5f, 5.5f)
                lineTo(12f, 15f)
                lineTo(8f, 16f)
                lineTo(9f, 12f)
                lineTo(18.5f, 2.5f)
                close()
            }
        }
    }

    val WicketBowled: ImageVector by lazy {
        outlineIcon("WicketBowled") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Ground crease
                moveTo(4.5f, 20.5f)
                horizontalLineTo(19.5f)
                // 3 Stumps (center slightly tilted from impact)
                moveTo(7.5f, 8.5f)
                verticalLineTo(20.5f)
                moveTo(12f, 8.5f)
                lineTo(12.3f, 20.5f)
                moveTo(16.5f, 8.5f)
                verticalLineTo(20.5f)
                // Flying dislodged bails
                moveTo(5.5f, 5.5f)
                lineTo(10.5f, 3.8f)
                moveTo(13.5f, 3.8f)
                lineTo(18.5f, 5.5f)
            }
        }
    }

    val WicketCaught: ImageVector by lazy {
        outlineIcon("WicketCaught") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Cricket ball
                moveTo(12f, 4f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 9.4f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 4f)
                close()
                // Cupped catching hands
                moveTo(4.8f, 12.2f)
                curveTo(5.2f, 16.5f, 8.2f, 19.2f, 12f, 19.2f)
                curveTo(15.8f, 19.2f, 18.8f, 16.5f, 19.2f, 12.2f)
                moveTo(7.8f, 12.8f)
                curveTo(8.5f, 15.2f, 10.1f, 16.4f, 12f, 16.4f)
                curveTo(13.9f, 16.4f, 15.5f, 15.2f, 16.2f, 12.8f)
                // Wrist base
                moveTo(9.2f, 21f)
                horizontalLineTo(14.8f)
            }
        }
    }

    val WicketStumped: ImageVector by lazy {
        outlineIcon("WicketStumped") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Popping crease
                moveTo(4.5f, 20.5f)
                horizontalLineTo(19.5f)
                // Stumps
                moveTo(6.8f, 8.5f)
                verticalLineTo(20.5f)
                moveTo(11f, 8.5f)
                verticalLineTo(20.5f)
                moveTo(15.2f, 8.5f)
                verticalLineTo(20.5f)
                // Bail knocked off top
                moveTo(7f, 5.2f)
                lineTo(12.2f, 3.6f)
                // Keeper glove scoop behind stumps
                moveTo(18f, 6.2f)
                arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.2f, 8.6f)
                lineTo(19.6f, 11.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.6f, 13.2f)
            }
        }
    }

    val WicketRunOut: ImageVector by lazy {
        outlineIcon("WicketRunOut") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Crease line & stumps on right
                moveTo(12.5f, 20.5f)
                horizontalLineTo(20.5f)
                moveTo(14.5f, 8.5f)
                verticalLineTo(20.5f)
                moveTo(18.5f, 8.5f)
                verticalLineTo(20.5f)
                // Flying bail
                moveTo(14f, 5.4f)
                lineTo(19.5f, 3.8f)
                // Dash arrow / short-of-crease indicator on left
                moveTo(3.5f, 14f)
                horizontalLineTo(10.8f)
                moveTo(8f, 11.2f)
                lineTo(10.8f, 14f)
                lineTo(8f, 16.8f)
            }
        }
    }

    val WicketLbw: ImageVector by lazy {
        outlineIcon("WicketLbw") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Batting leg pad silhouette
                moveTo(10f, 5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 3.2f)
                horizontalLineTo(15.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.5f, 5f)
                verticalLineTo(18.8f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.5f, 20.8f)
                horizontalLineTo(12f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10f, 18.8f)
                close()
                // Pad straps
                moveTo(10f, 8.5f)
                horizontalLineTo(17.5f)
                moveTo(10f, 16f)
                horizontalLineTo(17.5f)
                // Ball trajectory & ball striking front of pad
                moveTo(2.8f, 12.2f)
                horizontalLineTo(4.2f)
                moveTo(7.4f, 12.2f)
                arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4.2f, 12.2f)
                arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 7.4f, 12.2f)
                close()
            }
        }
    }

    val WicketHitWicket: ImageVector by lazy {
        outlineIcon("WicketHitWicket") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Ground crease & 3 stumps
                moveTo(5.5f, 20.5f)
                horizontalLineTo(20f)
                moveTo(8.5f, 8.5f)
                verticalLineTo(20.5f)
                moveTo(13f, 8.5f)
                verticalLineTo(20.5f)
                moveTo(17.5f, 8.5f)
                verticalLineTo(20.5f)
                // Bat handle & blade contacting off/leg stump
                moveTo(3.5f, 5f)
                lineTo(9.5f, 12.5f)
                // Dislodged bails
                moveTo(11f, 5.5f)
                lineTo(15f, 3.6f)
                moveTo(16.5f, 4.4f)
                lineTo(20f, 6.2f)
            }
        }
    }

    val WicketRetired: ImageVector by lazy {
        outlineIcon("WicketRetired") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Boundary gate / pavilion frame
                moveTo(10f, 3.5f)
                horizontalLineTo(17.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.5f, 5.5f)
                verticalLineTo(18.5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.5f, 20.5f)
                horizontalLineTo(10f)
                // Walk-off arrow
                moveTo(14f, 12f)
                horizontalLineTo(4f)
                moveTo(7.2f, 8.6f)
                lineTo(3.8f, 12f)
                lineTo(7.2f, 15.4f)
            }
        }
    }

    val QrCode: ImageVector by lazy {
        outlineIcon("CricHubQrCode") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 3f)
                horizontalLineTo(9f)
                verticalLineTo(9f)
                horizontalLineTo(3f)
                close()
                moveTo(15f, 3f)
                horizontalLineTo(21f)
                verticalLineTo(9f)
                horizontalLineTo(15f)
                close()
                moveTo(3f, 15f)
                horizontalLineTo(9f)
                verticalLineTo(21f)
                horizontalLineTo(3f)
                close()
                moveTo(15f, 15f)
                horizontalLineTo(18f)
                moveTo(18f, 18f)
                horizontalLineTo(21f)
                moveTo(15f, 21f)
                horizontalLineTo(21f)
            }
        }
    }

    val CloudOff: ImageVector by lazy {
        outlineIcon("CricHubCloudOff") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20f, 16.5f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 17.5f, 9.5f)
                arcTo(5.4f, 5.4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 9.6f, 6.2f)
                moveTo(6.3f, 8.8f)
                arcTo(3.9f, 3.9f, 0f, isMoreThanHalf = false, isPositiveArc = false, 7.5f, 17.5f)
                horizontalLineTo(16.2f)
                moveTo(3f, 3f)
                lineTo(21f, 21f)
            }
        }
    }

    val SwapHoriz: ImageVector by lazy {
        outlineIcon("CricHubSwapHoriz") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 8f)
                horizontalLineTo(19f)
                moveTo(15.5f, 4.5f)
                lineTo(19f, 8f)
                lineTo(15.5f, 11.5f)
                moveTo(20f, 16f)
                horizontalLineTo(5f)
                moveTo(8.5f, 12.5f)
                lineTo(5f, 16f)
                lineTo(8.5f, 19.5f)
            }
        }
    }

    val Clock: ImageVector by lazy {
        outlineIcon("CricHubClock") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
                close()
                moveTo(12f, 7f)
                verticalLineTo(12f)
                lineTo(15.5f, 14f)
            }
        }
    }

    val Play: ImageVector by lazy {
        outlineIcon("CricHubPlay") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7f, 5.2f)
                lineTo(18.5f, 12f)
                lineTo(7f, 18.8f)
                close()
            }
        }
    }

    val GoogleG: ImageVector by lazy {
        ImageVector.Builder(
            name = "CricHubGoogleG",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Blue right bar & arc
            path(fill = SolidColor(Color(0xFF4285F4))) {
                moveTo(21.8f, 12.2f)
                curveTo(21.8f, 11.5f, 21.7f, 10.8f, 21.6f, 10.2f)
                horizontalLineTo(12.2f)
                verticalLineTo(14.1f)
                horizontalLineTo(17.6f)
                curveTo(17.4f, 15.3f, 16.7f, 16.4f, 15.6f, 17.1f)
                verticalLineTo(19.6f)
                horizontalLineTo(18.8f)
                curveTo(20.7f, 17.9f, 21.8f, 15.3f, 21.8f, 12.2f)
                close()
            }
            // Green bottom arc
            path(fill = SolidColor(Color(0xFF34A853))) {
                moveTo(12.2f, 22.0f)
                curveTo(14.9f, 22.0f, 17.2f, 21.1f, 18.8f, 19.6f)
                lineTo(15.6f, 17.1f)
                curveTo(14.7f, 17.7f, 13.6f, 18.1f, 12.2f, 18.1f)
                curveTo(9.6f, 18.1f, 7.4f, 16.3f, 6.6f, 13.9f)
                horizontalLineTo(3.3f)
                verticalLineTo(16.5f)
                curveTo(5.0f, 19.8f, 8.3f, 22.0f, 12.2f, 22.0f)
                close()
            }
            // Yellow left arc
            path(fill = SolidColor(Color(0xFFFBBC05))) {
                moveTo(6.6f, 13.9f)
                curveTo(6.4f, 13.3f, 6.3f, 12.7f, 6.3f, 12.0f)
                curveTo(6.3f, 11.3f, 6.4f, 10.7f, 6.6f, 10.1f)
                verticalLineTo(7.5f)
                horizontalLineTo(3.3f)
                curveTo(2.6f, 8.9f, 2.2f, 10.4f, 2.2f, 12.0f)
                curveTo(2.2f, 13.6f, 2.6f, 15.1f, 3.3f, 16.5f)
                lineTo(6.6f, 13.9f)
                close()
            }
            // Red top arc
            path(fill = SolidColor(Color(0xFFEA4335))) {
                moveTo(12.2f, 5.9f)
                curveTo(13.7f, 5.9f, 15.0f, 6.4f, 16.0f, 7.4f)
                lineTo(18.9f, 4.5f)
                curveTo(17.1f, 2.9f, 14.9f, 2.0f, 12.2f, 2.0f)
                curveTo(8.3f, 2.0f, 5.0f, 4.2f, 3.3f, 7.5f)
                lineTo(6.6f, 10.1f)
                curveTo(7.4f, 7.7f, 9.6f, 5.9f, 12.2f, 5.9f)
                close()
            }
        }.build()
    }

    val Phone: ImageVector by lazy {
        outlineIcon("CricHubPhone") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(21f, 16.5f)
                verticalLineTo(19.2f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19f, 21f)
                curveTo(10.6f, 20.3f, 3.7f, 13.4f, 3f, 5f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.8f, 3f)
                horizontalLineTo(7.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9f, 4.3f)
                lineTo(9.6f, 7.1f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9.1f, 8.6f)
                lineTo(7.6f, 9.9f)
                curveTo(8.9f, 12.6f, 11.4f, 15.1f, 14.1f, 16.4f)
                lineTo(15.4f, 14.9f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16.9f, 14.4f)
                lineTo(19.7f, 15f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21f, 16.5f)
                close()
            }
        }
    }

    val Download: ImageVector by lazy {
        outlineIcon("CricHubDownload") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.5f)
                verticalLineTo(14.5f)
                moveTo(7.5f, 10.5f)
                lineTo(12f, 15f)
                lineTo(16.5f, 10.5f)
                moveTo(5f, 15.5f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 7f, 21f)
                horizontalLineTo(17f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19f, 19f)
                verticalLineTo(15.5f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        outlineIcon("CricHubLock") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 11f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21f, 13f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3f, 19f)
                verticalLineTo(13f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5f, 11f)
                close()
                moveTo(7.5f, 11f)
                verticalLineTo(7.5f)
                arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16.5f, 7.5f)
                verticalLineTo(11f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        outlineIcon("CricHubSettings") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.2f, 12f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8.8f, 12f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.2f, 12f)
                close()
                moveTo(12f, 2.5f)
                verticalLineTo(5f)
                moveTo(12f, 19f)
                verticalLineTo(21.5f)
                moveTo(2.5f, 12f)
                horizontalLineTo(5f)
                moveTo(19f, 12f)
                horizontalLineTo(21.5f)
                moveTo(5.3f, 5.3f)
                lineTo(7.1f, 7.1f)
                moveTo(16.9f, 16.9f)
                lineTo(18.7f, 18.7f)
                moveTo(18.7f, 5.3f)
                lineTo(16.9f, 7.1f)
                moveTo(7.1f, 16.9f)
                lineTo(5.3f, 18.7f)
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        outlineIcon("CricHubBookmark") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 4f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8f, 2.5f)
                horizontalLineTo(16f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18f, 4f)
                verticalLineTo(21f)
                lineTo(12f, 16.5f)
                lineTo(6f, 21f)
                close()
            }
        }
    }

    val BookmarkFilled: ImageVector by lazy {
        outlineIcon("CricHubBookmarkFilled") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 4f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8f, 2.5f)
                horizontalLineTo(16f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18f, 4f)
                verticalLineTo(21f)
                lineTo(12f, 16.5f)
                lineTo(6f, 21f)
                close()
            }
        }
    }

    val Trash: ImageVector by lazy {
        outlineIcon("CricHubTrash") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6.5f)
                horizontalLineTo(20f)
                moveTo(9f, 6.5f)
                verticalLineTo(4f)
                horizontalLineTo(15f)
                verticalLineTo(6.5f)
                moveTo(6.5f, 6.5f)
                lineTo(7.4f, 19.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 8.9f, 21f)
                horizontalLineTo(15.1f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 16.6f, 19.5f)
                lineTo(17.5f, 6.5f)
            }
        }
    }

    val Image: ImageVector by lazy {
        outlineIcon("CricHubImage") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 5f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 22f, 7f)
                verticalLineTo(18f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 20f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 2f, 18f)
                verticalLineTo(7f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4f, 5f)
                close()
                moveTo(3f, 16.5f)
                lineTo(8.5f, 11.5f)
                lineTo(13.5f, 16f)
                lineTo(16.5f, 13f)
                lineTo(21f, 17.5f)
            }
        }
    }

    val Wallet: ImageVector by lazy {
        outlineIcon("CricHubWallet") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 7f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5f, 5f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 7f)
                verticalLineTo(18f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18f, 20f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3f, 18f)
                close()
                moveTo(15.5f, 11f)
                horizontalLineTo(21f)
                verticalLineTo(14.5f)
                horizontalLineTo(15.5f)
                close()
            }
        }
    }

    val Dashboard: ImageVector by lazy {
        outlineIcon("CricHubDashboard") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 4f)
                horizontalLineTo(10.5f)
                verticalLineTo(10.5f)
                horizontalLineTo(4f)
                close()
                moveTo(13.5f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(10.5f)
                horizontalLineTo(13.5f)
                close()
                moveTo(4f, 13.5f)
                horizontalLineTo(10.5f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
                moveTo(13.5f, 13.5f)
                horizontalLineTo(20f)
                verticalLineTo(20f)
                horizontalLineTo(13.5f)
                close()
            }
        }
    }

    val MoreHoriz: ImageVector by lazy {
        outlineIcon("CricHubMoreHoriz") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6.5f, 12f)
                close()
                moveTo(13.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.5f, 12f)
                close()
                moveTo(20.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20.5f, 12f)
                close()
            }
        }
    }

    val MoreVert: ImageVector by lazy {
        outlineIcon("CricHubMoreVert") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 6.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 3.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 6.5f)
                close()
                moveTo(12f, 13.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 10.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 13.5f)
                close()
                moveTo(12f, 20.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 17.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 20.5f)
                close()
            }
        }
    }

    val BarChart: ImageVector by lazy {
        outlineIcon("CricHubBarChart") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 20f)
                horizontalLineTo(20f)
                moveTo(6.5f, 20f)
                verticalLineTo(12.5f)
                horizontalLineTo(9.5f)
                verticalLineTo(20f)
                moveTo(10.5f, 20f)
                verticalLineTo(6f)
                horizontalLineTo(13.5f)
                verticalLineTo(20f)
                moveTo(14.5f, 20f)
                verticalLineTo(9.5f)
                horizontalLineTo(17.5f)
                verticalLineTo(20f)
            }
        }
    }

    val Award: ImageVector by lazy {
        outlineIcon("CricHubAward") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.5f, 8.5f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6.5f, 8.5f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.5f, 8.5f)
                close()
                moveTo(8.5f, 13.2f)
                lineTo(7f, 21f)
                lineTo(12f, 18.5f)
                lineTo(17f, 21f)
                lineTo(15.5f, 13.2f)
            }
        }
    }

    val Megaphone: ImageVector by lazy {
        outlineIcon("CricHubMegaphone") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 11f)
                verticalLineTo(13f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 5f, 15f)
                horizontalLineTo(7f)
                lineTo(16.5f, 19.5f)
                verticalLineTo(4.5f)
                lineTo(7f, 9f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 3f, 11f)
                close()
                moveTo(7.5f, 15f)
                lineTo(9f, 20f)
                moveTo(19f, 9f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19f, 15f)
            }
        }
    }

    val Shield: ImageVector by lazy {
        outlineIcon("CricHubShield") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f)
                lineTo(19.5f, 6f)
                verticalLineTo(11.5f)
                curveTo(19.5f, 16.2f, 16.2f, 19.7f, 12f, 21f)
                curveTo(7.8f, 19.7f, 4.5f, 16.2f, 4.5f, 11.5f)
                verticalLineTo(6f)
                close()
                moveTo(9.5f, 12f)
                lineTo(11.3f, 13.8f)
                lineTo(14.8f, 10.2f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        outlineIcon("CricHubCopy") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8f, 7.5f)
                verticalLineTo(4.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9.5f, 3f)
                horizontalLineTo(19.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21f, 4.5f)
                verticalLineTo(14.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.5f, 16f)
                horizontalLineTo(16.5f)
                moveTo(4.5f, 8f)
                horizontalLineTo(15.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17f, 9.5f)
                verticalLineTo(19.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.5f, 21f)
                horizontalLineTo(4.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3f, 19.5f)
                verticalLineTo(9.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.5f, 8f)
                close()
            }
        }
    }

    val MessageCircle: ImageVector by lazy {
        outlineIcon("CricHubMessageCircle") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(21f, 11.5f)
                arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.5f, 18.2f)
                lineTo(19f, 21f)
                lineTo(15.8f, 19.9f)
                arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 11.5f)
                close()
            }
        }
    }

    val Sort: ImageVector by lazy {
        outlineIcon("CricHubSort") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6f)
                horizontalLineTo(20f)
                moveTo(4f, 12f)
                horizontalLineTo(14f)
                moveTo(4f, 18f)
                horizontalLineTo(8f)
            }
        }
    }

    val Warning: ImageVector by lazy {
        outlineIcon("CricHubWarning") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.29f, 3.86f)
                lineTo(1.82f, 18f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 3.53f, 21f)
                horizontalLineTo(20.47f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 22.18f, 18f)
                lineTo(13.71f, 3.86f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 10.29f, 3.86f)
                close()
                moveTo(12f, 9f)
                verticalLineTo(13f)
                moveTo(12f, 17f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val UserPlus: ImageVector by lazy {
        outlineIcon("CricHubUserPlus") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12.5f, 7f)
                arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 5.5f, 7f)
                arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12.5f, 7f)
                close()
                moveTo(2.5f, 20f)
                verticalLineTo(18f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.5f, 14f)
                horizontalLineTo(11.5f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.5f, 18f)
                verticalLineTo(20f)
                moveTo(19f, 8f)
                verticalLineTo(14f)
                moveTo(16f, 11f)
                horizontalLineTo(22f)
            }
        }
    }

    val Explore: ImageVector by lazy {
        outlineIcon("CricHubExplore") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
                close()
                moveTo(15.6f, 8.4f)
                lineTo(13.8f, 13.8f)
                lineTo(8.4f, 15.6f)
                lineTo(10.2f, 10.2f)
                close()
            }
        }
    }

    val User: ImageVector by lazy {
        outlineIcon("CricHubUser") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.5f, 7.5f)
                arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8.5f, 7.5f)
                arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.5f, 7.5f)
                close()
                moveTo(4.5f, 20f)
                verticalLineTo(18.2f)
                arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9f, 13.7f)
                horizontalLineTo(15f)
                arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.5f, 18.2f)
                verticalLineTo(20f)
            }
        }
    }

    val Broadcast: ImageVector by lazy {
        outlineIcon("CricHubBroadcast") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Center dot
                moveTo(13.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.5f, 12f)
                close()
                // Inner arcs
                moveTo(8.5f, 8.5f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 8.5f, 15.5f)
                moveTo(15.5f, 8.5f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.5f, 15.5f)
                // Outer arcs
                moveTo(5.6f, 5.6f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = false, isPositiveArc = false, 5.6f, 18.4f)
                moveTo(18.4f, 5.6f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.4f, 18.4f)
            }
        }
    }

    val Pause: ImageVector by lazy {
        outlineIcon("CricHubPause") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 5f)
                verticalLineTo(19f)
                moveTo(15f, 5f)
                verticalLineTo(19f)
            }
        }
    }

    val CricketBall: ImageVector by lazy {
        outlineIcon("CricHubCricketBall") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20.5f, 12f)
                arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3.5f, 12f)
                arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20.5f, 12f)
                close()
                moveTo(6.2f, 6.2f)
                curveTo(9.8f, 9.6f, 14.2f, 14.4f, 17.8f, 17.8f)
            }
        }
    }

    val Bracket: ImageVector by lazy {
        outlineIcon("CricHubBracket") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6f)
                horizontalLineTo(10f)
                verticalLineTo(18f)
                horizontalLineTo(4f)
                moveTo(10f, 12f)
                horizontalLineTo(15f)
                moveTo(15f, 9f)
                horizontalLineTo(20f)
                moveTo(15f, 9f)
                verticalLineTo(15f)
                horizontalLineTo(20f)
            }
        }
    }

    val Shuffle: ImageVector by lazy {
        outlineIcon("CricHubShuffle") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(16f, 3f)
                horizontalLineTo(21f)
                verticalLineTo(8f)
                moveTo(4f, 20f)
                lineTo(21f, 3f)
                moveTo(21f, 16f)
                verticalLineTo(21f)
                horizontalLineTo(16f)
                moveTo(15f, 15f)
                lineTo(21f, 21f)
                moveTo(4f, 4f)
                lineTo(9f, 9f)
            }
        }
    }

    val Fullscreen: ImageVector by lazy {
        outlineIcon("CricHubFullscreen") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(9f)
                moveTo(14f, 10f)
                lineTo(20f, 4f)
                moveTo(9f, 20f)
                horizontalLineTo(4f)
                verticalLineTo(15f)
                moveTo(10f, 14f)
                lineTo(4f, 20f)
            }
        }
    }

    val FitScreen: ImageVector by lazy {
        outlineIcon("CricHubFitScreen") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 8f)
                verticalLineTo(5f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5f, 4f)
                horizontalLineTo(8f)
                moveTo(16f, 4f)
                horizontalLineTo(19f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 5f)
                verticalLineTo(8f)
                moveTo(20f, 16f)
                verticalLineTo(19f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19f, 20f)
                horizontalLineTo(16f)
                moveTo(8f, 20f)
                horizontalLineTo(5f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4f, 19f)
                verticalLineTo(16f)
                moveTo(9.5f, 12f)
                horizontalLineTo(14.5f)
            }
        }
    }

    val Minus: ImageVector by lazy {
        outlineIcon("CricHubMinus") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    private inline fun outlineIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
    }
}


