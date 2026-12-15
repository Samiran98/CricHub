package com.crichub.app.feature.tournaments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.feature.home.HomeBoundaryTournamentCardModel
import com.crichub.app.feature.home.localizedBallTypeName
import com.crichub.app.feature.home.localizedTournamentFormatName
import com.crichub.app.feature.home.localizedTournamentStatusName
import com.crichub.app.feature.home.parsePrizeText
import com.crichub.app.feature.shared.PersonalTournamentItem
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

/**
 * Computes a pseudo-random index (0..5) derived from tournament ID/name
 * so each tournament automatically gets a unique cover illustration. User cannot choose.
 */
fun getTournamentIllustrationIndex(tournamentId: String?, name: String = ""): Int {
    val key = tournamentId.orEmpty().ifBlank { name }.ifBlank { "default_tournament" }
    return kotlin.math.abs(key.hashCode()) % 6
}

/**
 * Procedural Compose Canvas vector illustration component generating 6 cover artwork styles.
 */
@Composable
fun TournamentIllustrationCanvas(
    illustrationIndex: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)

        when (illustrationIndex % 6) {
            0 -> { // Golden Trophy & Concentric Arcs (exact match of attached image)
                val centerOffset = Offset(w * 0.70f, h * 0.52f)

                val arcRadii = listOf(minDim * 0.35f, minDim * 0.52f, minDim * 0.68f, minDim * 0.85f)
                arcRadii.forEachIndexed { i, r ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f + i * 0.02f),
                        radius = r,
                        center = centerOffset,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }

                val trophyCenterX = w * 0.70f
                val trophyCenterY = h * 0.48f
                val trophyWidth = minDim * 0.42f
                val trophyHeight = minDim * 0.52f

                // Pedestal / Base
                val baseWidth = trophyWidth * 0.65f
                val baseHeight = trophyHeight * 0.14f
                val baseTopY = trophyCenterY + trophyHeight * 0.36f
                drawRect(
                    color = Color(0xFFD97706),
                    topLeft = Offset(trophyCenterX - baseWidth / 2f, baseTopY),
                    size = Size(baseWidth, baseHeight),
                )
                drawRect(
                    color = Color(0xFFFBBF24),
                    topLeft = Offset(trophyCenterX - baseWidth * 0.45f, baseTopY - baseHeight * 0.4f),
                    size = Size(baseWidth * 0.9f, baseHeight * 0.4f),
                )

                // Stem
                val stemWidth = trophyWidth * 0.22f
                val stemHeight = trophyHeight * 0.22f
                val stemTopY = baseTopY - baseHeight * 0.4f - stemHeight
                drawRect(
                    color = Color(0xFFB45309),
                    topLeft = Offset(trophyCenterX - stemWidth / 2f, stemTopY),
                    size = Size(stemWidth, stemHeight),
                )

                // Handles
                val handleRadius = trophyWidth * 0.26f
                drawCircle(
                    color = Color(0xFFFBBF24),
                    radius = handleRadius,
                    center = Offset(trophyCenterX - trophyWidth * 0.35f, stemTopY - trophyHeight * 0.22f),
                    style = Stroke(width = 3.5.dp.toPx()),
                )
                drawCircle(
                    color = Color(0xFFFBBF24),
                    radius = handleRadius,
                    center = Offset(trophyCenterX + trophyWidth * 0.35f, stemTopY - trophyHeight * 0.22f),
                    style = Stroke(width = 3.5.dp.toPx()),
                )

                // Cup Body
                val cupPath = Path().apply {
                    val cupTopY = stemTopY - trophyHeight * 0.45f
                    val cupBottomY = stemTopY
                    val cupLeft = trophyCenterX - trophyWidth * 0.38f
                    val cupRight = trophyCenterX + trophyWidth * 0.38f

                    moveTo(cupLeft, cupTopY)
                    lineTo(cupRight, cupTopY)
                    cubicTo(
                        cupRight, cupTopY + trophyHeight * 0.3f,
                        trophyCenterX + trophyWidth * 0.15f, cupBottomY,
                        trophyCenterX, cupBottomY,
                    )
                    cubicTo(
                        trophyCenterX - trophyWidth * 0.15f, cupBottomY,
                        cupLeft, cupTopY + trophyHeight * 0.3f,
                        cupLeft, cupTopY,
                    )
                    close()
                }
                drawPath(cupPath, color = Color(0xFFF59E0B))

                // Rim
                val rimTopY = stemTopY - trophyHeight * 0.48f
                drawRoundRect(
                    color = Color(0xFFFBBF24),
                    topLeft = Offset(trophyCenterX - trophyWidth * 0.42f, rimTopY),
                    size = Size(trophyWidth * 0.84f, trophyHeight * 0.08f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )

                // Star on Cup
                val starCenterY = stemTopY - trophyHeight * 0.24f
                val starPath = createStarPath(
                    centerX = trophyCenterX,
                    centerY = starCenterY,
                    outerRadius = trophyWidth * 0.15f,
                    innerRadius = trophyWidth * 0.065f,
                )
                drawPath(starPath, color = Color.White)
            }
            1 -> { // Cricket Bat, Red Ball & Speed Rays
                val centerX = w * 0.70f
                val centerY = h * 0.50f

                for (angle in 0 until 360 step 30) {
                    val rad = Math.toRadians(angle.toDouble())
                    val endX = centerX + (minDim * 0.75f) * kotlin.math.cos(rad).toFloat()
                    val endY = centerY + (minDim * 0.75f) * kotlin.math.sin(rad).toFloat()
                    drawLine(
                        color = Color.White.copy(alpha = 0.07f),
                        start = Offset(centerX, centerY),
                        end = Offset(endX, endY),
                        strokeWidth = 2.dp.toPx(),
                    )
                }

                val batLength = minDim * 0.75f
                val batWidth = minDim * 0.18f

                withTransform({
                    rotate(-35f, pivot = Offset(centerX, centerY))
                }) {
                    drawRect(
                        color = Color(0xFF334155),
                        topLeft = Offset(centerX - batWidth * 0.2f, centerY - batLength * 0.45f),
                        size = Size(batWidth * 0.4f, batLength * 0.35f),
                    )
                    drawRoundRect(
                        color = Color(0xFFF59E0B),
                        topLeft = Offset(centerX - batWidth * 0.5f, centerY - batLength * 0.12f),
                        size = Size(batWidth, batLength * 0.55f),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                    drawRect(
                        color = Color(0xFFD97706),
                        topLeft = Offset(centerX - batWidth * 0.15f, centerY - batLength * 0.10f),
                        size = Size(batWidth * 0.3f, batLength * 0.50f),
                    )
                }

                val ballRadius = minDim * 0.15f
                val ballCenter = Offset(centerX + minDim * 0.18f, centerY + minDim * 0.10f)
                drawCircle(color = Color(0xFFEF4444), radius = ballRadius, center = ballCenter)
                drawCircle(color = Color.White, radius = ballRadius * 0.88f, center = ballCenter, style = Stroke(width = 2.dp.toPx()))
            }
            2 -> { // Stumps & Bails with Stadium Spotlight
                val centerX = w * 0.70f
                val centerY = h * 0.52f

                drawCircle(color = Color(0xFF34D399).copy(alpha = 0.16f), radius = minDim * 0.45f, center = Offset(centerX, centerY))
                drawCircle(color = Color.White.copy(alpha = 0.10f), radius = minDim * 0.60f, center = Offset(centerX, centerY))

                val stumpW = minDim * 0.055f
                val stumpH = minDim * 0.50f
                val stumpGap = minDim * 0.10f
                val bottomY = centerY + stumpH * 0.4f

                listOf(centerX - stumpGap, centerX, centerX + stumpGap).forEach { sx ->
                    drawRect(
                        color = Color(0xFFFBBF24),
                        topLeft = Offset(sx - stumpW / 2f, bottomY - stumpH),
                        size = Size(stumpW, stumpH),
                    )
                }
                val bailsY = bottomY - stumpH - minDim * 0.04f
                val bailsW = stumpGap * 2.2f
                drawRoundRect(
                    color = Color(0xFFFEF08A),
                    topLeft = Offset(centerX - bailsW / 2f, bailsY),
                    size = Size(bailsW, minDim * 0.04f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.35f),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(centerX - stumpGap * 2f, bottomY - minDim * 0.1f),
                    size = Size(stumpGap * 4f, minDim * 0.2f),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
            3 -> { // Winner Cup & Champion Shield
                val centerX = w * 0.70f
                val centerY = h * 0.50f

                val shieldWidth = minDim * 0.60f
                val shieldHeight = minDim * 0.70f
                val shieldPath = Path().apply {
                    moveTo(centerX, centerY - shieldHeight * 0.45f)
                    lineTo(centerX + shieldWidth * 0.45f, centerY - shieldHeight * 0.35f)
                    lineTo(centerX + shieldWidth * 0.45f, centerY + shieldHeight * 0.10f)
                    cubicTo(
                        centerX + shieldWidth * 0.45f, centerY + shieldHeight * 0.40f,
                        centerX, centerY + shieldHeight * 0.50f,
                        centerX, centerY + shieldHeight * 0.50f,
                    )
                    cubicTo(
                        centerX, centerY + shieldHeight * 0.50f,
                        centerX - shieldWidth * 0.45f, centerY + shieldHeight * 0.40f,
                        centerX - shieldWidth * 0.45f, centerY + shieldHeight * 0.10f,
                    )
                    lineTo(centerX - shieldWidth * 0.45f, centerY - shieldHeight * 0.35f)
                    close()
                }
                drawPath(shieldPath, color = Color.White.copy(alpha = 0.08f))
                drawPath(shieldPath, color = Color(0xFF34D399).copy(alpha = 0.35f), style = Stroke(width = 2.dp.toPx()))

                val cupW = minDim * 0.28f
                val cupH = minDim * 0.32f
                drawRect(
                    color = Color(0xFFF59E0B),
                    topLeft = Offset(centerX - cupW / 2f, centerY - cupH * 0.3f),
                    size = Size(cupW, cupH),
                )
                listOf(-minDim * 0.14f, 0f, minDim * 0.14f).forEach { dx ->
                    val starPath = createStarPath(centerX + dx, centerY - shieldHeight * 0.32f, outerRadius = minDim * 0.06f, innerRadius = minDim * 0.025f)
                    drawPath(starPath, color = Color(0xFFFEF08A))
                }
            }
            4 -> { // Stadium Floodlights & Field Crease
                val centerX = w * 0.70f
                val centerY = h * 0.50f

                for (i in 0..3) {
                    val offset = i * minDim * 0.12f
                    drawLine(
                        color = Color.White.copy(alpha = 0.09f),
                        start = Offset(w, 0f),
                        end = Offset(centerX - minDim * 0.3f + offset, h),
                        strokeWidth = (10 + i * 4).dp.toPx(),
                    )
                }
                drawCircle(color = Color(0xFF10B981).copy(alpha = 0.25f), radius = minDim * 0.48f, center = Offset(centerX, centerY))
                drawCircle(color = Color.White.copy(alpha = 0.15f), radius = minDim * 0.32f, center = Offset(centerX, centerY), style = Stroke(width = 2.dp.toPx()))

                drawCircle(color = Color(0xFFF59E0B), radius = minDim * 0.12f, center = Offset(centerX, centerY))
                drawCircle(color = Color.White, radius = minDim * 0.12f, center = Offset(centerX, centerY), style = Stroke(width = 1.5.dp.toPx()))
            }
            5 -> { // Victory Crown & Crossed Bats
                val centerX = w * 0.70f
                val centerY = h * 0.50f

                for (r in listOf(minDim * 0.38f, minDim * 0.55f, minDim * 0.70f)) {
                    drawCircle(color = Color.White.copy(alpha = 0.08f), radius = r, center = Offset(centerX, centerY), style = Stroke(width = 1.5.dp.toPx()))
                }

                val crownW = minDim * 0.42f
                val crownH = minDim * 0.32f
                val crownLeft = centerX - crownW / 2f
                val crownTop = centerY - crownH / 2f

                val crownPath = Path().apply {
                    moveTo(crownLeft, crownTop + crownH)
                    lineTo(crownLeft, crownTop + crownH * 0.2f)
                    lineTo(crownLeft + crownW * 0.25f, crownTop + crownH * 0.6f)
                    lineTo(centerX, crownTop)
                    lineTo(crownLeft + crownW * 0.75f, crownTop + crownH * 0.6f)
                    lineTo(crownLeft + crownW, crownTop + crownH * 0.2f)
                    lineTo(crownLeft + crownW, crownTop + crownH)
                    close()
                }
                drawPath(crownPath, color = Color(0xFFF59E0B))

                listOf(crownLeft, centerX, crownLeft + crownW).forEach { jx ->
                    val jy = if (jx == centerX) crownTop else crownTop + crownH * 0.2f
                    drawCircle(color = Color(0xFFFEF08A), radius = minDim * 0.04f, center = Offset(jx, jy))
                }
            }
        }
    }
}

private fun createStarPath(
    centerX: Float,
    centerY: Float,
    outerRadius: Float,
    innerRadius: Float,
    numPoints: Int = 5,
): Path {
    val path = Path()
    val angleStep = Math.PI / numPoints
    var angle = -Math.PI / 2.0

    for (i in 0 until (2 * numPoints)) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = centerX + r * kotlin.math.cos(angle).toFloat()
        val y = centerY + r * kotlin.math.sin(angle).toFloat()

        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        angle += angleStep
    }
    path.close()
    return path
}

@Composable
fun TournamentDemoTrophyIllustration(
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = minOf(w, h) * 0.42f

        drawCircle(
            color = Color(0xFF144D35).copy(alpha = 0.6f),
            radius = radius,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = Color(0xFF34D399).copy(alpha = 0.35f),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            ),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.12f),
            radius = radius * 0.78f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx()),
        )

        val trophyW = radius * 0.95f
        val trophyH = radius * 1.15f
        val trophyTopY = cy - trophyH * 0.48f

        val baseW = trophyW * 0.65f
        val baseH = trophyH * 0.14f
        val baseTopY = trophyTopY + trophyH * 0.82f
        drawRoundRect(
            color = Color(0xFFB45309),
            topLeft = Offset(cx - baseW / 2f, baseTopY),
            size = Size(baseW, baseH),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0xFFFBBF24),
            topLeft = Offset(cx - baseW * 0.42f, baseTopY - baseH * 0.35f),
            size = Size(baseW * 0.84f, baseH * 0.35f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )

        val stemW = trophyW * 0.22f
        val stemH = trophyH * 0.20f
        val stemTopY = baseTopY - baseH * 0.35f - stemH
        drawRect(
            color = Color(0xFFD97706),
            topLeft = Offset(cx - stemW / 2f, stemTopY),
            size = Size(stemW, stemH),
        )

        val handleR = trophyW * 0.28f
        val handleY = stemTopY - trophyH * 0.25f
        drawCircle(
            color = Color(0xFFFBBF24),
            radius = handleR,
            center = Offset(cx - trophyW * 0.38f, handleY),
            style = Stroke(width = 3.dp.toPx()),
        )
        drawCircle(
            color = Color(0xFFFBBF24),
            radius = handleR,
            center = Offset(cx + trophyW * 0.38f, handleY),
            style = Stroke(width = 3.dp.toPx()),
        )

        val cupPath = Path().apply {
            val cupTopY = stemTopY - trophyH * 0.48f
            val cupBottomY = stemTopY
            val cupLeft = cx - trophyW * 0.40f
            val cupRight = cx + trophyW * 0.40f

            moveTo(cupLeft, cupTopY)
            lineTo(cupRight, cupTopY)
            cubicTo(
                cupRight, cupTopY + trophyH * 0.32f,
                cx + trophyW * 0.15f, cupBottomY,
                cx, cupBottomY,
            )
            cubicTo(
                cx - trophyW * 0.15f, cupBottomY,
                cupLeft, cupTopY + trophyH * 0.32f,
                cupLeft, cupTopY,
            )
            close()
        }
        drawPath(cupPath, color = Color(0xFFF59E0B))

        val rimTopY = stemTopY - trophyH * 0.52f
        drawRoundRect(
            color = Color(0xFFFDE047),
            topLeft = Offset(cx - trophyW * 0.44f, rimTopY),
            size = Size(trophyW * 0.88f, trophyH * 0.08f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )

        val starCenterY = stemTopY - trophyH * 0.26f
        val starPath = createStarPath(
            centerX = cx,
            centerY = starCenterY,
            outerRadius = trophyW * 0.16f,
            innerRadius = trophyW * 0.07f,
        )
        drawPath(starPath, color = Color.White)
    }
}

@Composable
fun TournamentCoverHeader(
    title: String,
    categoryLabel: String,
    status: TournamentStatus,
    playingConditions: PlayingConditions? = null,
    ballTypeLabel: String = "",
    oversPerMatch: Int = 0,
    maxTeams: Int = 0,
    winnerPrizeText: String = "",
    startDateLabel: String = "",
    endDateLabel: String = "",
    locality: String = "",
    tournamentId: String = "",
    isBookmarked: Boolean = false,
    onToggleBookmark: (() -> Unit)? = null,
    onShareTournament: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val statusText = localizedTournamentStatusName(context, status)

    val formatTypeLabel = remember(playingConditions, context) {
        if (playingConditions != null && playingConditions.format != PlayingFormat.NOT_SPECIFIED) {
            playingFormatDisplayName(context, playingConditions)
        } else {
            null
        }
    }

    val categoryTag = remember(categoryLabel) {
        val clean = categoryLabel.trim()
        if (clean.isBlank() || clean.equals("Custom", ignoreCase = true)) "LOCAL CRICKET" else clean.uppercase()
    }

    val subtitle1 = remember(formatTypeLabel) {
        formatTypeLabel?.ifBlank { null } ?: "Full Fair Action"
    }

    val subtitle2 = remember(maxTeams, oversPerMatch, ballTypeLabel) {
        listOfNotNull(
            if (maxTeams > 0) "$maxTeams teams" else null,
            if (oversPerMatch > 0) "$oversPerMatch overs" else null,
            ballTypeLabel.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(Color(0xFF0B3322)),
    ) {
        // Right side artwork: circular stadium ring with golden trophy vector inside
        TournamentDemoTrophyIllustration(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .size(115.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth(0.66f)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Top Left: Rectangular Status Badge (high contrast emerald container)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFF047857),
                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color(0xFFD1FAE5),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                )
            }

            // Eyebrow Category
            Text(
                text = categoryTag,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    fontSize = 11.sp,
                ),
                color = Color(0xFFA7F3D0),
            )

            // Title
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 24.sp,
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            // Subtitle 1
            Text(
                text = subtitle1,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // Subtitle 2
            if (subtitle2.isNotBlank()) {
                Text(
                    text = subtitle2,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = Color(0xFFC2E8D4),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Top Right: Bookmark & Share Icons
        if (onToggleBookmark != null || onShareTournament != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onToggleBookmark != null) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("bookmark_tournament_$tournamentId"),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                            contentDescription = "Bookmark",
                            tint = if (isBookmarked) CricHubThemeTokens.colors.gold else Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (onShareTournament != null) {
                    IconButton(
                        onClick = onShareTournament,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("share_tournament_$tournamentId"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Share,
                            contentDescription = "Share",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TournamentWhiteCardBody(
    venue: String,
    locality: String,
    startDateLabel: String,
    endDateLabel: String,
    entryFeeInr: Int,
    winnerPrizeText: String,
    runnerUpPrizeText: String = "Trophy",
    confirmedTeamsCount: Int,
    maxTeams: Int,
    actionLabel: String = "View tournament",
    onActionClick: (() -> Unit)? = null,
    categoryLabel: String = "",
    playingConditions: PlayingConditions? = null,
    formatLabel: String = "",
    title: String = "",
    oversPerMatch: Int = 0,
    ballTypeLabel: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val placeLabel = remember(venue, locality, context) {
        listOf(venue.trim(), locality.trim())
            .filter { it.isNotBlank() && !it.contains("Ground TBD", ignoreCase = true) && !it.equals("TBD", ignoreCase = true) }
            .distinct()
            .joinToString(", ")
            .ifBlank { "Pathrisole Cricket Ground, Garbeta-I" }
    }

    val dateRange = remember(startDateLabel, endDateLabel, context) {
        val start = startDateLabel.trim()
        val end = endDateLabel.trim()
        when {
            start.isNotBlank() && end.isNotBlank() && start != end -> "$start – $end"
            start.isNotBlank() -> start
            else -> "2-day tournament"
        }
    }

    val entryValue = if (entryFeeInr > 0) {
        "₹${formatInr(entryFeeInr)}"
    } else {
        context.getString(R.string.tournament_free_entry)
    }

    val trophyLoc = context.getString(R.string.tournament_trophy_label)
    val winnerParsed = remember(winnerPrizeText, trophyLoc) {
        parsePrizeText(winnerPrizeText.ifBlank { "₹4,000 + Trophy" }, trophyLoc)
    }
    val runnerUpParsed = remember(runnerUpPrizeText, trophyLoc) {
        parsePrizeText(runnerUpPrizeText.ifBlank { "₹3,000 + Trophy" }, trophyLoc)
    }

    val slotsLeft = (maxTeams - confirmedTeamsCount).coerceAtLeast(0)
    val progress = if (maxTeams > 0) (confirmedTeamsCount.toFloat() / maxTeams.toFloat()).coerceIn(0f, 1f) else 0f
    val slotsLabel = if (slotsLeft > 0) "$slotsLeft slots available" else "Slots full"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Line 1: Pin icon + Venue
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = CricHubIcons.Pin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = placeLabel,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Line 2: Calendar icon + Date/Duration
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = CricHubIcons.Calendar,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = dateRange,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Line 3: Light mint prize panel (Entry fee | Winner | Runner-up)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF0FDF4),
            border = BorderStroke(1.dp, Color(0xFFDCFCE7)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                // Column 1: Entry fee
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Entry fee",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = entryValue,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Column 2: Winner
                Column(
                    modifier = Modifier.weight(1.1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Winner",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Color(0xFF16A34A),
                    )
                    Text(
                        text = winnerParsed.primaryText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!winnerParsed.extraText.isNullOrBlank()) {
                        Text(
                            text = winnerParsed.extraText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = Color(0xFF475569),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Column 3: Runner-up
                Column(
                    modifier = Modifier.weight(1.05f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Runner-up",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = runnerUpParsed.primaryText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!runnerUpParsed.extraText.isNullOrBlank()) {
                        Text(
                            text = runnerUpParsed.extraText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = Color(0xFF475569),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Line 4: Slots available (Left), Teams count (Right) + Thin progress bar
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = slotsLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Text(
                    text = "$confirmedTeamsCount/$maxTeams teams",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(CricHubThemeTokens.colors.cardBorder.copy(alpha = 0.5f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }

        // Line 5: Footer action link on far right
        if (onActionClick != null && actionLabel.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clickable(onClick = onActionClick)
                        .padding(vertical = 2.dp),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = CricHubIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PublicTournamentCard(
    model: HomeBoundaryTournamentCardModel,
    isBookmarked: Boolean = false,
    onToggleBookmark: (() -> Unit)? = null,
    onShareTournament: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "public_tournament_card",
) {
    val context = LocalContext.current
    val ballTypeLabel = localizedBallTypeName(context, model.ballType)
    val structureLabel = localizedTournamentFormatName(context, model.format)

    CricHubCard(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_${model.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TournamentCoverHeader(
                title = model.name,
                categoryLabel = model.category.label,
                status = model.status,
                playingConditions = model.playingConditions,
                ballTypeLabel = ballTypeLabel,
                oversPerMatch = model.oversPerMatch,
                maxTeams = model.maxTeams,
                winnerPrizeText = model.winnerPrizeText,
                startDateLabel = model.startDateLabel,
                endDateLabel = model.endDateLabel,
                locality = model.locality.ifBlank { model.venue },
                tournamentId = model.id,
                isBookmarked = isBookmarked,
                onToggleBookmark = onToggleBookmark,
                onShareTournament = onShareTournament,
            )

            TournamentWhiteCardBody(
                venue = model.venue,
                locality = model.locality,
                startDateLabel = model.startDateLabel,
                endDateLabel = model.endDateLabel,
                entryFeeInr = model.entryFeeInr,
                winnerPrizeText = model.winnerPrizeText,
                runnerUpPrizeText = model.runnerUpPrizeText,
                confirmedTeamsCount = model.confirmedTeamsCount,
                maxTeams = model.maxTeams,
                actionLabel = "View tournament",
                onActionClick = onClick,
                categoryLabel = model.category.label,
                playingConditions = model.playingConditions,
                formatLabel = structureLabel,
                title = model.name,
                oversPerMatch = model.oversPerMatch,
                ballTypeLabel = ballTypeLabel,
            )
        }
    }
}

@Composable
fun PersonalOrganizingTournamentCard(
    item: PersonalTournamentItem,
    onManageClick: () -> Unit,
    onContinueDraft: (() -> Unit)? = null,
    onAddTeam: (() -> Unit)? = null,
    onRecordPayment: (() -> Unit)? = null,
    onManageFixtures: (() -> Unit)? = null,
    onShareTournament: (() -> Unit)? = null,
    onGeneratePoster: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val ballTypeLabel = localizedBallTypeName(context, item.ballType)
    val structureLabel = localizedTournamentFormatName(context, item.format)
    var showOverflowMenu by remember { mutableStateOf(false) }

    val pendingCount = item.pendingRegistrationsCount
    val collectedInr = item.collectedFeesInr
    val canManageTeamsAndFinance = item.tournamentRole != TournamentRole.SCORER

    CricHubCard(
        onClick = {
            if (item.isDraft && onContinueDraft != null) onContinueDraft() else onManageClick()
        },
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("tournament_card_${item.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TournamentCoverHeader(
                title = item.name,
                categoryLabel = item.category.label,
                status = item.status,
                playingConditions = item.playingConditions,
                ballTypeLabel = ballTypeLabel,
                oversPerMatch = item.oversPerMatch,
                maxTeams = item.maxTeams,
                winnerPrizeText = "",
                startDateLabel = item.startDateLabel,
                endDateLabel = item.endDateLabel,
                locality = item.cityRegion.ifBlank { item.venue },
                tournamentId = item.id,
            )

            TournamentWhiteCardBody(
                categoryLabel = item.category.label,
                playingConditions = item.playingConditions,
                formatLabel = structureLabel,
                title = item.name,
                venue = item.venue,
                locality = item.cityRegion,
                startDateLabel = item.startDateLabel,
                endDateLabel = item.endDateLabel,
                oversPerMatch = item.oversPerMatch,
                ballTypeLabel = ballTypeLabel,
                entryFeeInr = 0,
                winnerPrizeText = "",
                confirmedTeamsCount = item.confirmedTeamsCount,
                maxTeams = item.maxTeams,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!item.isDraft) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ManagementMetricCell(
                                    label = stringResource(R.string.tournament_confirmed_label).uppercase(),
                                    value = "${item.confirmedTeamsCount}/${item.maxTeams}",
                                    modifier = Modifier.weight(1f),
                                )
                                if (pendingCount != null) {
                                    VerticalDivider(
                                        color = semantic.cardBorder,
                                        modifier = Modifier.fillMaxHeight(),
                                    )
                                    ManagementMetricCell(
                                        label = stringResource(R.string.tournament_pending_label).uppercase(),
                                        value = stringResource(R.string.tournament_pending_count, pendingCount),
                                        valueColor = if (pendingCount > 0) semantic.gold else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (collectedInr != null) {
                                    VerticalDivider(
                                        color = semantic.cardBorder,
                                        modifier = Modifier.fillMaxHeight(),
                                    )
                                    ManagementMetricCell(
                                        label = stringResource(R.string.tournament_collected_label).uppercase(),
                                        value = "₹${formatInr(collectedInr)}",
                                        valueColor = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            val fixture = item.upcomingFixtureSummary
                            if (!fixture.isNullOrBlank()) {
                                HorizontalDivider(color = semantic.cardBorder)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.Clock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.tournament_next_fixture_prefix, fixture),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.65f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = semantic.mintTint,
                            modifier = Modifier.size(22.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CricHubIcons.User,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                        Text(
                            text = when (item.tournamentRole) {
                                TournamentRole.OWNER -> stringResource(R.string.tournament_created_by_you)
                                TournamentRole.CO_ORGANIZER -> "Co-organizer"
                                TournamentRole.SCORER -> "Assigned Scorer"
                                else -> stringResource(R.string.tournaments_managed_by_you)
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (item.isDraft && onContinueDraft != null) onContinueDraft() else onManageClick()
                                }
                                .testTag("manage_tournament_${item.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.height(34.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = when {
                                            item.isDraft -> "Resume setup"
                                            !canManageTeamsAndFinance -> "Score matches"
                                            else -> stringResource(R.string.tournament_manage_cta)
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                    Icon(
                                        imageVector = CricHubIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("tournament_overflow_${item.id}"),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.MoreVert,
                                    contentDescription = stringResource(R.string.tournaments_more_options_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                if (canManageTeamsAndFinance && onAddTeam != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.tournaments_menu_add_team)) },
                                        leadingIcon = { Icon(CricHubIcons.UserPlus, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onAddTeam()
                                        },
                                        modifier = Modifier.testTag("overflow_add_team_${item.id}"),
                                    )
                                }
                                if (canManageTeamsAndFinance && onRecordPayment != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.tournaments_menu_payments)) },
                                        leadingIcon = { Icon(CricHubIcons.Wallet, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onRecordPayment()
                                        },
                                        modifier = Modifier.testTag("overflow_record_payment_${item.id}"),
                                    )
                                }
                                if (onManageFixtures != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.tournaments_menu_fixtures)) },
                                        leadingIcon = { Icon(CricHubIcons.Calendar, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onManageFixtures()
                                        },
                                        modifier = Modifier.testTag("overflow_fixtures_${item.id}"),
                                    )
                                }
                                if (canManageTeamsAndFinance && onGeneratePoster != null) {
                                    DropdownMenuItem(
                                        text = { Text("AI Poster") },
                                        leadingIcon = { Icon(CricHubIcons.Bolt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onGeneratePoster()
                                        },
                                        modifier = Modifier.testTag("overflow_poster_${item.id}"),
                                    )
                                }
                                if (onShareTournament != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.tournaments_menu_share)) },
                                        leadingIcon = { Icon(CricHubIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onShareTournament()
                                        },
                                        modifier = Modifier.testTag("overflow_share_${item.id}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalParticipatingTournamentCard(
    item: PersonalTournamentItem,
    onViewTournament: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val ballTypeLabel = localizedBallTypeName(context, item.ballType)
    val structureLabel = localizedTournamentFormatName(context, item.format)

    val regStatusText = when (item.participationStatus) {
        RegistrationStatus.REQUESTED,
        RegistrationStatus.PENDING_CONFIRMATION,
        -> stringResource(R.string.tournaments_role_pending)
        RegistrationStatus.WAITLISTED -> stringResource(R.string.tournaments_role_waitlisted)
        else -> stringResource(R.string.tournaments_role_confirmed)
    }
    val regStatusColor = when (item.participationStatus) {
        RegistrationStatus.REQUESTED,
        RegistrationStatus.PENDING_CONFIRMATION,
        RegistrationStatus.WAITLISTED,
        -> semantic.gold
        else -> semantic.live
    }

    CricHubCard(
        onClick = onViewTournament,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("tournament_participating_card_${item.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TournamentCoverHeader(
                title = item.name,
                categoryLabel = item.category.label,
                status = item.status,
                playingConditions = item.playingConditions,
                ballTypeLabel = ballTypeLabel,
                oversPerMatch = item.oversPerMatch,
                maxTeams = item.maxTeams,
                winnerPrizeText = "",
                startDateLabel = item.startDateLabel,
                endDateLabel = item.endDateLabel,
                locality = item.cityRegion.ifBlank { item.venue },
                tournamentId = item.id,
            )

            TournamentWhiteCardBody(
                categoryLabel = item.category.label,
                playingConditions = item.playingConditions,
                formatLabel = structureLabel,
                title = item.name,
                venue = item.venue,
                locality = item.cityRegion,
                startDateLabel = item.startDateLabel,
                endDateLabel = item.endDateLabel,
                oversPerMatch = item.oversPerMatch,
                ballTypeLabel = ballTypeLabel,
                entryFeeInr = 0,
                winnerPrizeText = "",
                confirmedTeamsCount = item.confirmedTeamsCount,
                maxTeams = item.maxTeams,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.participatingTeamName?.takeIf { it.isNotBlank() }?.let {
                                    stringResource(R.string.tournaments_participating_team, it)
                                } ?: stringResource(R.string.tournaments_filter_participating),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = regStatusColor.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = regStatusText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = regStatusColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        val fixture = item.upcomingFixtureSummary
                        if (!fixture.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Clock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(R.string.tournament_next_fixture_prefix, fixture),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.65f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = semantic.subtleSurface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.size(22.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CricHubIcons.User,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.tournaments_filter_participating),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onViewTournament)
                            .testTag("view_tournament_${item.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.subtleSurface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.tournament_view_cta),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = CricHubIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagementMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 0.4.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
