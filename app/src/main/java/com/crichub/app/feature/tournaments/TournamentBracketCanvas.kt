package com.crichub.app.feature.tournaments

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.ManualResultType
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlin.math.roundToInt

private val BracketCardWidthDp: Dp = 212.dp
private val BracketCardHeightDp: Dp = 110.dp
private val BracketColumnGapDp: Dp = 44.dp
private val BracketRowGapDp: Dp = 16.dp
private val BracketPaddingDp: Dp = 14.dp

internal data class BracketNodeLayout(
    val fixture: TournamentFixture,
    val columnIndex: Int,
    val xDp: Float,
    val yDp: Float,
)

internal data class BracketEdgeLayout(
    val fromFixture: TournamentFixture,
    val toFixtureId: String,
    val toSlot: String, // "A" or "B"
    val startXDp: Float,
    val startYDp: Float,
    val endXDp: Float,
    val endYDp: Float,
)

internal data class ComputedBracketGraph(
    val nodes: List<BracketNodeLayout>,
    val edges: List<BracketEdgeLayout>,
    val totalWidthDp: Float,
    val totalHeightDp: Float,
    val columnHeaders: Map<Int, String>,
)

internal fun computeBracketGraph(fixtures: List<TournamentFixture>): ComputedBracketGraph {
    if (fixtures.isEmpty()) {
        return ComputedBracketGraph(emptyList(), emptyList(), 320f, 180f, emptyMap())
    }
    val byId = fixtures.associateBy { it.id }

    // Topological column calculation so feeder matches are always strictly left of dependents
    val depthMemo = mutableMapOf<String, Int>()
    fun computeDepth(fx: TournamentFixture, visiting: MutableSet<String> = mutableSetOf()): Int {
        depthMemo[fx.id]?.let { return it }
        if (!visiting.add(fx.id)) return fx.roundIndex.coerceAtLeast(0)
        val feederA = fx.teamASourceFixtureId?.let { byId[it] }
        val feederB = fx.teamBSourceFixtureId?.let { byId[it] }
        val depDepth = listOfNotNull(feederA, feederB).maxOfOrNull { computeDepth(it, visiting) + 1 }
        val depth = maxOf(depDepth ?: 0, fx.bracketColumn.coerceAtLeast(0))
        visiting.remove(fx.id)
        depthMemo[fx.id] = depth
        return depth
    }

    val colMap = fixtures.groupBy { computeDepth(it) }.toSortedMap()
    val colKeys = colMap.keys.toList()
    val colIndexMap = colKeys.withIndex().associate { (idx, col) -> col to idx }

    val cardW = BracketCardWidthDp.value
    val cardH = BracketCardHeightDp.value
    val colGap = BracketColumnGapDp.value
    val rowGap = BracketRowGapDp.value
    val pad = BracketPaddingDp.value

    val positioned = linkedMapOf<String, BracketNodeLayout>()
    val columnHeaders = linkedMapOf<Int, String>()

    colKeys.forEachIndexed { visualCol, rawCol ->
        val rawList = colMap[rawCol].orEmpty()
        val ordered = rawList.sortedWith(
            compareBy<TournamentFixture> { it.dayNumber }
                .thenBy { it.bracketOrder }
                .thenBy { it.matchNumber }
        )
        val xDp = pad + visualCol * (cardW + colGap)
        columnHeaders[visualCol] = ordered.firstOrNull()?.roundName
            ?.replace(Regex("\\s*\\(?\\d+\\)?$"), "")
            ?.ifBlank { "Round ${visualCol + 1}" }
            ?: "Round ${visualCol + 1}"

        var minNextY = pad
        ordered.forEachIndexed { rowIdx, fx ->
            val feederA = fx.teamASourceFixtureId?.let { positioned[it] }
            val feederB = fx.teamBSourceFixtureId?.let { positioned[it] }
            val desiredY = when {
                feederA != null && feederB != null -> (feederA.yDp + feederB.yDp) / 2f
                feederA != null -> feederA.yDp
                feederB != null -> feederB.yDp
                else -> pad + rowIdx * (cardH + rowGap)
            }
            val finalY = maxOf(desiredY, minNextY)
            minNextY = finalY + cardH + rowGap
            positioned[fx.id] = BracketNodeLayout(
                fixture = fx,
                columnIndex = visualCol,
                xDp = xDp,
                yDp = finalY,
            )
        }
    }

    val nodes = positioned.values.toList()
    val edges = mutableListOf<BracketEdgeLayout>()
    nodes.forEach { targetNode ->
        val fx = targetNode.fixture
        fx.teamASourceFixtureId?.let { srcId ->
            positioned[srcId]?.let { srcNode ->
                edges += BracketEdgeLayout(
                    fromFixture = srcNode.fixture,
                    toFixtureId = fx.id,
                    toSlot = "A",
                    startXDp = srcNode.xDp + cardW,
                    startYDp = srcNode.yDp + cardH * 0.5f,
                    endXDp = targetNode.xDp,
                    endYDp = targetNode.yDp + cardH * 0.44f,
                )
            }
        }
        fx.teamBSourceFixtureId?.let { srcId ->
            positioned[srcId]?.let { srcNode ->
                edges += BracketEdgeLayout(
                    fromFixture = srcNode.fixture,
                    toFixtureId = fx.id,
                    toSlot = "B",
                    startXDp = srcNode.xDp + cardW,
                    startYDp = srcNode.yDp + cardH * 0.5f,
                    endXDp = targetNode.xDp,
                    endYDp = targetNode.yDp + cardH * 0.72f,
                )
            }
        }
    }

    val totalW = (nodes.maxOfOrNull { it.xDp + cardW } ?: 300f) + pad
    val totalH = (nodes.maxOfOrNull { it.yDp + cardH } ?: 160f) + pad
    return ComputedBracketGraph(
        nodes = nodes,
        edges = edges,
        totalWidthDp = totalW,
        totalHeightDp = totalH,
        columnHeaders = columnHeaders,
    )
}

@Composable
internal fun TournamentBracketView(
    fixtures: List<TournamentFixture>,
    matchById: Map<String, MatchOverview>,
    canEditSlots: Boolean,
    onTapMatch: (TournamentFixture) -> Unit,
    onTapSlot: (TournamentFixture, String) -> Unit,
    modifier: Modifier = Modifier,
    allowFullscreenButton: Boolean = true,
) {
    val semantic = CricHubThemeTokens.colors
    var showFullscreen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tournament_bracket_container"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InteractiveBracketCanvasBox(
            fixtures = fixtures,
            matchById = matchById,
            canEditSlots = canEditSlots,
            onTapMatch = onTapMatch,
            onTapSlot = onTapSlot,
            showFullscreenTrigger = allowFullscreenButton,
            onOpenFullscreen = { showFullscreen = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(430.dp),
        )
    }

    if (showFullscreen) {
        BracketFullscreenDialog(
            fixtures = fixtures,
            matchById = matchById,
            canEditSlots = canEditSlots,
            onDismiss = { showFullscreen = false },
            onTapMatch = onTapMatch,
            onTapSlot = onTapSlot,
        )
    }
}

@Composable
private fun BracketFullscreenDialog(
    fixtures: List<TournamentFixture>,
    matchById: Map<String, MatchOverview>,
    canEditSlots: Boolean,
    onDismiss: () -> Unit,
    onTapMatch: (TournamentFixture) -> Unit,
    onTapSlot: (TournamentFixture, String) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(CricHubIcons.Close, contentDescription = "Close fullscreen bracket", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tournament Bracket",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                            Text(
                                text = "Pinch or drag to zoom and inspect matches",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
                InteractiveBracketCanvasBox(
                    fixtures = fixtures,
                    matchById = matchById,
                    canEditSlots = canEditSlots,
                    onTapMatch = onTapMatch,
                    onTapSlot = onTapSlot,
                    showFullscreenTrigger = false,
                    onOpenFullscreen = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
        }
    }
}

@Composable
private fun InteractiveBracketCanvasBox(
    fixtures: List<TournamentFixture>,
    matchById: Map<String, MatchOverview>,
    canEditSlots: Boolean,
    onTapMatch: (TournamentFixture) -> Unit,
    onTapSlot: (TournamentFixture, String) -> Unit,
    showFullscreenTrigger: Boolean,
    onOpenFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val density = LocalDensity.current
    val graph = remember(fixtures) { computeBracketGraph(fixtures) }

    var scale by remember(fixtures.size) { mutableFloatStateOf(1f) }
    var offsetX by remember(fixtures.size) { mutableFloatStateOf(0f) }
    var offsetY by remember(fixtures.size) { mutableFloatStateOf(0f) }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact control bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(semantic.mintTint.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${fixtures.size} matches · Drag & pinch to zoom",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            scale = (scale - 0.15f).coerceIn(0.55f, 1.8f)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text("-", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp).testTag("bracket_fit_button"),
                    ) {
                        Text("Fit ${(scale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            scale = (scale + 0.15f).coerceIn(0.55f, 1.8f)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text("+", fontWeight = FontWeight.Bold)
                    }
                    if (showFullscreenTrigger) {
                        OutlinedButton(
                            onClick = onOpenFullscreen,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp).testTag("bracket_fullscreen_button"),
                        ) {
                            Text("Full", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            HorizontalDivider(color = semantic.cardBorder, thickness = 0.8.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .pointerInput(graph.totalWidthDp, graph.totalHeightDp) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(0.55f, 1.85f)
                            scale = nextScale
                            val maxPanX = 120f
                            val minPanX = -(graph.totalWidthDp * density.density * nextScale) + size.width * 0.4f
                            val maxPanY = 120f
                            val minPanY = -(graph.totalHeightDp * density.density * nextScale) + size.height * 0.4f
                            offsetX = (offsetX + pan.x).coerceIn(minOf(minPanX, 0f), maxPanX)
                            offsetY = (offsetY + pan.y).coerceIn(minOf(minPanY, 0f), maxPanY)
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .width(graph.totalWidthDp.dp)
                        .height(graph.totalHeightDp.dp)
                        .graphicsLayer {
                            translationX = offsetX
                            translationY = offsetY
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                        },
                ) {
                    val strokeColorPending = semantic.cardBorder
                    val strokeColorDone = semantic.live
                    val strokeColorLive = semantic.liveDot

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dpToPx = density.density
                        graph.edges.forEach { edge ->
                            val startX = edge.startXDp * dpToPx
                            val startY = edge.startYDp * dpToPx
                            val endX = edge.endXDp * dpToPx
                            val endY = edge.endYDp * dpToPx
                            val midX = (startX + endX) / 2f

                            val edgeStatus = edge.fromFixture.effectiveStatus
                            val lineColor = when {
                                edge.fromFixture.isCompleted || edgeStatus == FixtureStatus.BYE || edgeStatus == FixtureStatus.WALKOVER -> strokeColorDone
                                edgeStatus == FixtureStatus.LIVE -> strokeColorLive
                                else -> strokeColorPending
                            }
                            val path = Path().apply {
                                moveTo(startX, startY)
                                lineTo(midX, startY)
                                lineTo(midX, endY)
                                lineTo(endX, endY)
                            }
                            drawPath(
                                path = path,
                                color = lineColor,
                                style = Stroke(
                                    width = if (lineColor == strokeColorPending) 1.5f * dpToPx else 2.2f * dpToPx,
                                    cap = StrokeCap.Round,
                                ),
                            )
                        }
                    }

                    graph.nodes.forEach { node ->
                        val linkedMatch = node.fixture.linkedMatchId?.let { matchById[it] }
                        val xPx = with(density) { node.xDp.dp.roundToPx() }
                        val yPx = with(density) { node.yDp.dp.roundToPx() }
                        BracketMatchNodeCard(
                            fixture = node.fixture,
                            linkedMatch = linkedMatch,
                            canEditSlots = canEditSlots,
                            onTapMatch = { onTapMatch(node.fixture) },
                            onTapSlot = { slot -> onTapSlot(node.fixture, slot) },
                            modifier = Modifier
                                .offset { IntOffset(xPx, yPx) }
                                .width(BracketCardWidthDp)
                                .height(BracketCardHeightDp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BracketMatchNodeCard(
    fixture: TournamentFixture,
    linkedMatch: MatchOverview?,
    canEditSlots: Boolean,
    onTapMatch: () -> Unit,
    onTapSlot: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val setupCompleted = linkedMatch?.entity?.setupCompleted
    val displayStatus = fixture.resolvedDisplayStatus(setupCompleted)
    val isUnstarted = !fixture.isCompleted && !fixture.isTerminalStatus && fixture.linkedMatchId.isNullOrBlank()

    val (badgeText, badgeColor, badgeBg) = when {
        fixture.isManualResult -> when (fixture.manualResultType) {
            ManualResultType.WALKOVER -> Triple("W/O·M", semantic.gold, semantic.amberTint)
            ManualResultType.ABANDONED -> Triple("ABD·M", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
            ManualResultType.FORFEIT -> Triple("FFT·M", semantic.gold, semantic.amberTint)
            else -> Triple("MANUAL", semantic.gold, semantic.amberTint)
        }
        displayStatus == FixtureStatus.LIVE -> Triple("LIVE", semantic.liveDot, semantic.wicketBg)
        displayStatus == FixtureStatus.SETUP_IN_PROGRESS -> Triple("SETUP", semantic.gold, semantic.amberTint)
        displayStatus == FixtureStatus.COMPLETED -> Triple("DONE", semantic.live, semantic.mintTint)
        displayStatus == FixtureStatus.READY -> Triple("READY", MaterialTheme.colorScheme.primary, semantic.mintTint)
        displayStatus == FixtureStatus.UNASSIGNED -> Triple("ASSIGN", semantic.gold, semantic.amberTint)
        displayStatus == FixtureStatus.AWAITING_QUALIFICATION -> Triple("WAIT", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        FixtureStatus.BYE == displayStatus -> Triple("BYE", MaterialTheme.colorScheme.primary, semantic.mintTint)
        FixtureStatus.WALKOVER == displayStatus -> Triple("W/O", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        else -> Triple(displayStatus.label.uppercase().take(7), MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
    }

    val borderColor = when (displayStatus) {
        FixtureStatus.LIVE -> semantic.liveDot
        FixtureStatus.COMPLETED -> semantic.live.copy(alpha = 0.55f)
        FixtureStatus.READY -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        else -> semantic.cardBorder
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onTapMatch)
            .testTag("bracket_node_${fixture.id}"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(semantic.mintTint.copy(alpha = 0.5f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "M${fixture.matchNumber} · D${fixture.dayNumber.coerceAtLeast(1)} · ${fixture.roundName}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(4.dp))
                Surface(shape = RoundedCornerShape(4.dp), color = badgeBg) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            HorizontalDivider(color = semantic.cardBorder, thickness = 0.6.dp)

            BracketTeamSlotRow(
                teamName = fixture.teamAName,
                sourceLabel = fixture.teamASourceLabel,
                score = fixture.teamAScore,
                isWinner = !fixture.winnerName.isNullOrBlank() && fixture.winnerName.equals(fixture.teamAName, ignoreCase = true),
                isReentry = !fixture.teamAReentryEventId.isNullOrBlank(),
                canAssignSlot = canEditSlots && fixture.teamASourceFixtureId.isNullOrBlank(),
                showAssignPrompt = canEditSlots && isUnstarted && fixture.teamASourceFixtureId.isNullOrBlank(),
                onTapSlot = { onTapSlot("A") },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("bracket_slot_a_${fixture.id}"),
            )
            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.7f), thickness = 0.5.dp)
            BracketTeamSlotRow(
                teamName = fixture.teamBName,
                sourceLabel = fixture.teamBSourceLabel,
                score = fixture.teamBScore,
                isWinner = !fixture.winnerName.isNullOrBlank() && fixture.winnerName.equals(fixture.teamBName, ignoreCase = true),
                isReentry = !fixture.teamBReentryEventId.isNullOrBlank(),
                canAssignSlot = canEditSlots && fixture.teamBSourceFixtureId.isNullOrBlank(),
                showAssignPrompt = canEditSlots && isUnstarted && fixture.teamBSourceFixtureId.isNullOrBlank(),
                onTapSlot = { onTapSlot("B") },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("bracket_slot_b_${fixture.id}"),
            )
        }
    }
}

@Composable
private fun BracketTeamSlotRow(
    teamName: String,
    sourceLabel: String?,
    score: String?,
    isWinner: Boolean,
    isReentry: Boolean,
    canAssignSlot: Boolean,
    showAssignPrompt: Boolean,
    onTapSlot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val isPlaceholder = TournamentFixture.isSlotPlaceholderName(teamName, sourceLabel)
    val displayText = teamName.ifBlank { sourceLabel ?: "Assign Team" }
    val rowBg = if (isWinner) semantic.mintTint.copy(alpha = 0.45f) else Color.Transparent

    Row(
        modifier = modifier
            .background(rowBg)
            .let { if (canAssignSlot) it.clickable(onClick = onTapSlot) else it }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (isWinner) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(semantic.live),
                )
            }
            Text(
                text = if (isPlaceholder && showAssignPrompt && sourceLabel.isNullOrBlank()) "Assign Team" else displayText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = when {
                        isWinner -> FontWeight.Bold
                        !isPlaceholder -> FontWeight.SemiBold
                        else -> FontWeight.Medium
                    },
                ),
                color = when {
                    isWinner -> MaterialTheme.colorScheme.primary
                    isPlaceholder && showAssignPrompt && sourceLabel.isNullOrBlank() -> MaterialTheme.colorScheme.primary
                    isPlaceholder -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isReentry) {
                Surface(shape = RoundedCornerShape(4.dp), color = semantic.amberTint) {
                    Text(
                        text = "2nd",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                        color = semantic.gold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
        }
        if (!score.isNullOrBlank()) {
            Text(
                text = score,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
