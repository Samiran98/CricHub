package com.crichub.app.feature.tournaments

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.ManualResultType
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val BracketCardWidthDp: Dp = 208.dp
private val BracketCardHeightDp: Dp = 126.dp // 30dp header + 48dp Slot A + 48dp Slot B
private val BracketColumnGapDp: Dp = 42.dp
private val BracketRowGapDp: Dp = 14.dp
private val BracketPaddingDp: Dp = 16.dp
private val BracketColumnHeaderHeightDp: Dp = 28.dp

@Stable
internal class BracketViewportState(
    initialScale: Float = 1f,
    initialOffsetX: Float = 0f,
    initialOffsetY: Float = 0f,
) {
    var scale by mutableFloatStateOf(initialScale)
    var offsetX by mutableFloatStateOf(initialOffsetX)
    var offsetY by mutableFloatStateOf(initialOffsetY)
    var hintDismissed by mutableStateOf(false)
    var zoomPulseCounter by mutableIntStateOf(0)

    fun adjustZoom(delta: Float, viewportSize: IntSize, contentWidthPx: Float, contentHeightPx: Float) {
        hintDismissed = true
        val nextScale = (scale + delta).coerceIn(0.45f, 2.0f)
        scale = nextScale
        zoomPulseCounter++
        clampOffsets(viewportSize, contentWidthPx, contentHeightPx)
    }

    fun fitToScreen(viewportSize: IntSize, contentWidthPx: Float, contentHeightPx: Float) {
        hintDismissed = true
        if (viewportSize.width <= 0 || viewportSize.height <= 0 || contentWidthPx <= 0f || contentHeightPx <= 0f) {
            scale = 1f
            offsetX = 0f
            offsetY = 0f
            zoomPulseCounter++
            return
        }
        val fitX = (viewportSize.width * 0.94f) / contentWidthPx
        val fitY = (viewportSize.height * 0.88f) / contentHeightPx
        val targetScale = minOf(fitX, fitY, 1.05f).coerceIn(0.45f, 1.4f)
        scale = targetScale
        val scaledW = contentWidthPx * targetScale
        val scaledH = contentHeightPx * targetScale
        offsetX = ((viewportSize.width - scaledW) / 2f).coerceAtMost(24f).coerceAtLeast(minOf(0f, viewportSize.width - scaledW))
        offsetY = ((viewportSize.height - scaledH) * 0.25f).coerceIn(0f, 36f)
        zoomPulseCounter++
    }

    fun clampOffsets(viewportSize: IntSize, contentWidthPx: Float, contentHeightPx: Float) {
        val maxPanX = 140f
        val maxPanY = 140f
        val minPanX = if (viewportSize.width > 0) {
            minOf(-(contentWidthPx * scale) + viewportSize.width * 0.35f, -40f)
        } else {
            -1200f
        }
        val minPanY = if (viewportSize.height > 0) {
            minOf(-(contentHeightPx * scale) + viewportSize.height * 0.35f, -40f)
        } else {
            -1200f
        }
        offsetX = offsetX.coerceIn(minOf(minPanX, 0f), maxPanX)
        offsetY = offsetY.coerceIn(minOf(minPanY, 0f), maxPanY)
    }
}

internal data class BracketColumnHeader(
    val columnIndex: Int,
    val title: String,
    val xDp: Float,
)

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
    val columnHeaders: Map<Int, BracketColumnHeader>,
)

private fun formatBracketColumnTitle(rawTitle: String?, colIdx: Int): String {
    val cleaned = rawTitle
        ?.replace(Regex("\\s*\\(?\\d+\\)?$"), "")
        ?.trim()
        .orEmpty()
    return when {
        cleaned.equals("Quarter-Final", ignoreCase = true) || cleaned.equals("Quarter Final", ignoreCase = true) -> "QUARTER-FINALS"
        cleaned.equals("Semi-Final", ignoreCase = true) || cleaned.equals("Semi Final", ignoreCase = true) -> "SEMI-FINALS"
        cleaned.equals("Final", ignoreCase = true) -> "FINAL"
        cleaned.isNotBlank() -> cleaned.uppercase()
        else -> "ROUND ${colIdx + 1}"
    }
}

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

    val cardW = BracketCardWidthDp.value
    val cardH = BracketCardHeightDp.value
    val colGap = BracketColumnGapDp.value
    val rowGap = BracketRowGapDp.value
    val pad = BracketPaddingDp.value
    val topStartY = pad + BracketColumnHeaderHeightDp.value

    val positioned = linkedMapOf<String, BracketNodeLayout>()
    val columnHeaders = linkedMapOf<Int, BracketColumnHeader>()

    colKeys.forEachIndexed { visualCol, rawCol ->
        val rawList = colMap[rawCol].orEmpty()
        val ordered = rawList.sortedWith(
            compareBy<TournamentFixture> { it.dayNumber }
                .thenBy { it.bracketOrder }
                .thenBy { it.matchNumber }
        )
        val xDp = pad + visualCol * (cardW + colGap)
        val headerTitle = formatBracketColumnTitle(ordered.firstOrNull()?.roundName, visualCol)
        columnHeaders[visualCol] = BracketColumnHeader(
            columnIndex = visualCol,
            title = headerTitle,
            xDp = xDp,
        )

        var minNextY = topStartY
        ordered.forEachIndexed { rowIdx, fx ->
            val feederA = fx.teamASourceFixtureId?.let { positioned[it] }
            val feederB = fx.teamBSourceFixtureId?.let { positioned[it] }
            val desiredY = when {
                feederA != null && feederB != null -> (feederA.yDp + feederB.yDp) / 2f
                feederA != null -> feederA.yDp
                feederB != null -> feederB.yDp
                else -> topStartY + rowIdx * (cardH + rowGap)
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
                    startYDp = srcNode.yDp + cardH * 0.56f,
                    endXDp = targetNode.xDp,
                    endYDp = targetNode.yDp + 30f + 24f,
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
                    startYDp = srcNode.yDp + cardH * 0.56f,
                    endXDp = targetNode.xDp,
                    endYDp = targetNode.yDp + 30f + 72f,
                )
            }
        }
    }

    val totalW = (nodes.maxOfOrNull { it.xDp + cardW } ?: 300f) + pad
    val totalH = (nodes.maxOfOrNull { it.yDp + cardH } ?: 180f) + pad + 88f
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
    viewportState: BracketViewportState = remember { BracketViewportState() },
    selectedFixtureId: String? = null,
    onClearSelection: () -> Unit = {},
    onRemoveAssignedSlot: ((TournamentFixture, String) -> Unit)? = null,
    onPlayMatch: ((TournamentFixture) -> Unit)? = null,
    canPlayFixture: ((TournamentFixture, MatchOverview?) -> Boolean)? = null,
    contextualActionBar: (@Composable () -> Unit)? = null,
) {
    var showFullscreen by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tournament_bracket_container"),
    ) {
        InteractiveBracketCanvasBox(
            fixtures = fixtures,
            matchById = matchById,
            canEditSlots = canEditSlots,
            viewportState = viewportState,
            selectedFixtureId = selectedFixtureId,
            onClearSelection = onClearSelection,
            onTapMatch = onTapMatch,
            onTapSlot = onTapSlot,
            onRemoveAssignedSlot = onRemoveAssignedSlot,
            onPlayMatch = onPlayMatch,
            canPlayFixture = canPlayFixture,
            showFullscreenTrigger = allowFullscreenButton,
            isFullscreen = false,
            onToggleFullscreen = { showFullscreen = true },
            contextualActionBar = contextualActionBar,
            modifier = Modifier.fillMaxSize(),
        )
    }

    if (showFullscreen) {
        BracketFullscreenDialog(
            fixtures = fixtures,
            matchById = matchById,
            canEditSlots = canEditSlots,
            viewportState = viewportState,
            selectedFixtureId = selectedFixtureId,
            onClearSelection = onClearSelection,
            onDismiss = { showFullscreen = false },
            onTapMatch = onTapMatch,
            onTapSlot = onTapSlot,
            onRemoveAssignedSlot = onRemoveAssignedSlot,
            onPlayMatch = onPlayMatch?.let { cb ->
                { fx ->
                    showFullscreen = false
                    cb(fx)
                }
            },
            canPlayFixture = canPlayFixture,
            contextualActionBar = contextualActionBar,
        )
    }
}

@Composable
private fun BracketFullscreenDialog(
    fixtures: List<TournamentFixture>,
    matchById: Map<String, MatchOverview>,
    canEditSlots: Boolean,
    viewportState: BracketViewportState,
    selectedFixtureId: String?,
    onClearSelection: () -> Unit,
    onDismiss: () -> Unit,
    onTapMatch: (TournamentFixture) -> Unit,
    onTapSlot: (TournamentFixture, String) -> Unit,
    onRemoveAssignedSlot: ((TournamentFixture, String) -> Unit)?,
    onPlayMatch: ((TournamentFixture) -> Unit)?,
    canPlayFixture: ((TournamentFixture, MatchOverview?) -> Boolean)?,
    contextualActionBar: (@Composable () -> Unit)?,
) {
    val semantic = CricHubThemeTokens.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("bracket_fullscreen_dialog"),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.fixtures_toolbar_bracket),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("bracket_exit_fullscreen_button"),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Close,
                                    contentDescription = stringResource(R.string.fixtures_exit_fullscreen_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        HorizontalDivider(color = semantic.cardBorder, thickness = 0.8.dp)
                    }
                }
                InteractiveBracketCanvasBox(
                    fixtures = fixtures,
                    matchById = matchById,
                    canEditSlots = canEditSlots,
                    viewportState = viewportState,
                    selectedFixtureId = selectedFixtureId,
                    onClearSelection = onClearSelection,
                    onTapMatch = onTapMatch,
                    onTapSlot = onTapSlot,
                    onRemoveAssignedSlot = onRemoveAssignedSlot,
                    onPlayMatch = onPlayMatch,
                    canPlayFixture = canPlayFixture,
                    showFullscreenTrigger = true,
                    isFullscreen = true,
                    onToggleFullscreen = onDismiss,
                    contextualActionBar = contextualActionBar,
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
    viewportState: BracketViewportState,
    selectedFixtureId: String?,
    onClearSelection: () -> Unit,
    onTapMatch: (TournamentFixture) -> Unit,
    onTapSlot: (TournamentFixture, String) -> Unit,
    onRemoveAssignedSlot: ((TournamentFixture, String) -> Unit)?,
    onPlayMatch: ((TournamentFixture) -> Unit)?,
    canPlayFixture: ((TournamentFixture, MatchOverview?) -> Boolean)?,
    showFullscreenTrigger: Boolean,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    contextualActionBar: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val density = LocalDensity.current
    val graph = remember(fixtures) { computeBracketGraph(fixtures) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var showZoomPercent by remember { mutableStateOf(false) }

    val contentWidthPx = with(density) { graph.totalWidthDp.dp.toPx() }
    val contentHeightPx = with(density) { graph.totalHeightDp.dp.toPx() }

    LaunchedEffect(viewportState.zoomPulseCounter) {
        if (viewportState.zoomPulseCounter > 0) {
            showZoomPercent = true
            delay(1400L)
            showZoomPercent = false
        }
    }

    val canvasBg = MaterialTheme.colorScheme.background
    val dotColor = semantic.cardBorder.copy(alpha = 0.65f)
    val strokeColorPending = semantic.cardBorder
    val strokeColorDone = semantic.live
    val strokeColorLive = semantic.liveDot

    Box(
        modifier = modifier
            .background(canvasBg)
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(selectedFixtureId) {
                detectTapGestures(
                    onTap = {
                        if (selectedFixtureId != null) {
                            onClearSelection()
                        }
                    },
                )
            }
            .pointerInput(graph.totalWidthDp, graph.totalHeightDp, viewportSize) {
                detectTransformGestures { _, pan, zoom, _ ->
                    viewportState.hintDismissed = true
                    if (zoom != 1f) {
                        val nextScale = (viewportState.scale * zoom).coerceIn(0.45f, 2.0f)
                        viewportState.scale = nextScale
                        viewportState.zoomPulseCounter++
                    }
                    viewportState.offsetX += pan.x
                    viewportState.offsetY += pan.y
                    viewportState.clampOffsets(viewportSize, contentWidthPx, contentHeightPx)
                }
            },
    ) {
        // Subtle dot-grid pattern filling the canvas background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepPx = with(density) { 18.dp.toPx() }
            val radiusPx = with(density) { 1.15.dp.toPx() }
            var x = (viewportState.offsetX % stepPx).let { if (it < 0) it + stepPx else it }
            while (x < size.width) {
                var y = (viewportState.offsetY % stepPx).let { if (it < 0) it + stepPx else it }
                while (y < size.height) {
                    drawCircle(color = dotColor, radius = radiusPx, center = Offset(x, y))
                    y += stepPx
                }
                x += stepPx
            }
        }

        // Scaled & panned bracket graph layer
        Box(
            modifier = Modifier
                .width(graph.totalWidthDp.dp)
                .height(graph.totalHeightDp.dp)
                .graphicsLayer {
                    translationX = viewportState.offsetX
                    translationY = viewportState.offsetY
                    scaleX = viewportState.scale
                    scaleY = viewportState.scale
                    transformOrigin = TransformOrigin(0f, 0f)
                },
        ) {
            // Connector lines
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

            // Column headers (QUARTER-FINALS, SEMI-FINALS, FINAL)
            graph.columnHeaders.values.forEach { header ->
                val xPx = with(density) { header.xDp.dp.roundToPx() }
                val yPx = with(density) { (BracketPaddingDp * 0.55f).roundToPx() }
                Text(
                    text = header.title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset { IntOffset(xPx, yPx) }
                        .width(BracketCardWidthDp)
                        .testTag("bracket_col_header_${header.columnIndex}"),
                )
            }

            // Match cards
            graph.nodes.forEach { node ->
                val linkedMatch = node.fixture.linkedMatchId?.let { matchById[it] }
                val canPlayNode = onPlayMatch != null && (canPlayFixture?.invoke(node.fixture, linkedMatch) ?: true)
                val xPx = with(density) { node.xDp.dp.roundToPx() }
                val yPx = with(density) { node.yDp.dp.roundToPx() }
                BracketMatchNodeCard(
                    fixture = node.fixture,
                    linkedMatch = linkedMatch,
                    canEditSlots = canEditSlots,
                    isSelected = node.fixture.id == selectedFixtureId,
                    onTapMatch = { onTapMatch(node.fixture) },
                    onTapSlot = { slot -> onTapSlot(node.fixture, slot) },
                    onRemoveSlot = onRemoveAssignedSlot?.let { cb ->
                        { slot -> cb(node.fixture, slot) }
                    },
                    onPlayMatch = if (canPlayNode && onPlayMatch != null) {
                        { onPlayMatch(node.fixture) }
                    } else null,
                    modifier = Modifier
                        .offset { IntOffset(xPx, yPx) }
                        .width(BracketCardWidthDp)
                        .height(BracketCardHeightDp),
                )
            }
        }

        // Bottom overlay: floating zoom controls + dismissible hint + contextual match action sheet
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(
                    visible = showZoomPercent,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("bracket_zoom_percent_pill"),
                    ) {
                        Text(
                            text = "${(viewportState.scale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = ScoreMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    shadowElevation = 3.dp,
                    modifier = Modifier.testTag("bracket_floating_controls"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                viewportState.adjustZoom(-0.18f, viewportSize, contentWidthPx, contentHeightPx)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bracket_zoom_out_button"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Minus,
                                contentDescription = stringResource(R.string.fixtures_zoom_out_cd),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                viewportState.fitToScreen(viewportSize, contentWidthPx, contentHeightPx)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bracket_fit_button"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.FitScreen,
                                contentDescription = stringResource(R.string.fixtures_fit_screen_cd),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                viewportState.adjustZoom(0.18f, viewportSize, contentWidthPx, contentHeightPx)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bracket_zoom_in_button"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Plus,
                                contentDescription = stringResource(R.string.fixtures_zoom_in_cd),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (showFullscreenTrigger) {
                            IconButton(
                                onClick = onToggleFullscreen,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("bracket_fullscreen_button"),
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) CricHubIcons.Close else CricHubIcons.Fullscreen,
                                    contentDescription = stringResource(
                                        if (isFullscreen) R.string.fixtures_exit_fullscreen_cd else R.string.fixtures_fullscreen_cd,
                                    ),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (contextualActionBar != null) {
                AnimatedVisibility(
                    visible = selectedFixtureId != null,
                    enter = slideInVertically { it / 2 } + fadeIn(),
                    exit = slideOutVertically { it / 2 } + fadeOut(),
                ) {
                    contextualActionBar()
                }
            }

            AnimatedVisibility(
                visible = !viewportState.hintDismissed && selectedFixtureId == null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.testTag("bracket_canvas_hint"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.fixtures_canvas_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(
                                onClick = { viewportState.hintDismissed = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("bracket_dismiss_hint_button"),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Close,
                                    contentDescription = stringResource(R.string.fixtures_clear_selection_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun BracketMatchNodeCard(
    fixture: TournamentFixture,
    linkedMatch: MatchOverview?,
    canEditSlots: Boolean,
    isSelected: Boolean,
    onTapMatch: () -> Unit,
    onTapSlot: (String) -> Unit,
    onRemoveSlot: ((String) -> Unit)?,
    onPlayMatch: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val setupCompleted = linkedMatch?.entity?.setupCompleted
    val displayStatus = fixture.resolvedDisplayStatus(setupCompleted)
    val isUnstarted = !fixture.isCompleted && !fixture.isTerminalStatus && fixture.linkedMatchId.isNullOrBlank()
    val isFinalRound = fixture.roundName.equals("Final", ignoreCase = true)

    val statusPill: Triple<String, Color, Color>? = when {
        fixture.isManualResult -> when (fixture.manualResultType) {
            ManualResultType.WALKOVER -> Triple("W/O", semantic.gold, semantic.amberTint)
            ManualResultType.ABANDONED -> Triple("ABD", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
            ManualResultType.FORFEIT -> Triple("FFT", semantic.gold, semantic.amberTint)
            else -> Triple("DONE", semantic.live, semantic.mintTint)
        }
        displayStatus == FixtureStatus.LIVE -> Triple("LIVE", semantic.liveDot, semantic.wicketBg)
        displayStatus == FixtureStatus.SETUP_IN_PROGRESS -> Triple("SETUP", semantic.gold, semantic.amberTint)
        displayStatus == FixtureStatus.COMPLETED -> Triple("DONE", semantic.live, semantic.mintTint)
        displayStatus == FixtureStatus.POSTPONED -> Triple("POSTP", semantic.gold, semantic.amberTint)
        displayStatus == FixtureStatus.BYE -> Triple("BYE", MaterialTheme.colorScheme.primary, semantic.mintTint)
        displayStatus == FixtureStatus.WALKOVER -> Triple("W/O", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        displayStatus == FixtureStatus.ABANDONED || displayStatus == FixtureStatus.CANCELLED ->
            Triple("ABD", MaterialTheme.colorScheme.onSurfaceVariant, semantic.subtleSurface)
        else -> null
    }

    val headerBg = when {
        displayStatus == FixtureStatus.LIVE -> semantic.wicketBg
        isFinalRound -> semantic.amberTint
        else -> semantic.mintTint.copy(alpha = 0.7f)
    }

    val borderStroke = when {
        isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        displayStatus == FixtureStatus.LIVE -> BorderStroke(1.2.dp, semantic.liveDot)
        isFinalRound -> BorderStroke(1.dp, semantic.gold.copy(alpha = 0.55f))
        displayStatus == FixtureStatus.COMPLETED -> BorderStroke(1.dp, semantic.live.copy(alpha = 0.5f))
        else -> BorderStroke(1.dp, semantic.cardBorder)
    }

    val headerText = if (isFinalRound) {
        "M${fixture.matchNumber} · Final"
    } else {
        "M${fixture.matchNumber} · Day ${fixture.dayNumber.coerceAtLeast(1)}"
    }

    val liveTeamAScore = fixture.teamAScore ?: linkedMatch?.scoreState?.let { st ->
        if (st.innings1.battingTeamName.equals(fixture.teamAName, ignoreCase = true)) {
            "${st.innings1.totalRuns}-${st.innings1.wickets}"
        } else {
            st.innings2?.takeIf { it.battingTeamName.equals(fixture.teamAName, ignoreCase = true) }
                ?.let { "${it.totalRuns}-${it.wickets}" }
        }
    }
    val liveTeamBScore = fixture.teamBScore ?: linkedMatch?.scoreState?.let { st ->
        if (st.innings1.battingTeamName.equals(fixture.teamBName, ignoreCase = true)) {
            "${st.innings1.totalRuns}-${st.innings1.wickets}"
        } else {
            st.innings2?.takeIf { it.battingTeamName.equals(fixture.teamBName, ignoreCase = true) }
                ?.let { "${it.totalRuns}-${it.wickets}" }
        }
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = borderStroke,
        shadowElevation = if (isSelected) 4.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onTapMatch)
            .testTag("bracket_node_${fixture.id}"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val showPlayButton = onPlayMatch != null &&
                fixture.isStartable &&
                fixture.isTeamsResolved &&
                (isUnstarted || displayStatus == FixtureStatus.SETUP_IN_PROGRESS)

            // Compact Header strip (30dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .background(headerBg)
                    .padding(start = 8.dp, end = if (showPlayButton) 4.dp else 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = headerText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isFinalRound) semantic.amberInk else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (statusPill != null) {
                    Spacer(Modifier.width(4.dp))
                    Surface(shape = RoundedCornerShape(4.dp), color = statusPill.third) {
                        Text(
                            text = statusPill.first,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = statusPill.second,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                if (showPlayButton && onPlayMatch != null) {
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button, onClick = onPlayMatch)
                            .testTag("bracket_play_match_${fixture.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = 0.8.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            ),
                            modifier = Modifier.size(22.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CricHubIcons.Play,
                                    contentDescription = stringResource(
                                        if (displayStatus == FixtureStatus.SETUP_IN_PROGRESS) {
                                            R.string.fixtures_resume_setup_cd
                                        } else {
                                            R.string.fixtures_play_match_cd
                                        },
                                        fixture.matchNumber,
                                    ),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = semantic.cardBorder, thickness = 0.6.dp)

            BracketTeamSlotRow(
                teamName = fixture.teamAName,
                sourceLabel = fixture.teamASourceLabel,
                hasSourceDependency = !fixture.teamASourceFixtureId.isNullOrBlank(),
                score = liveTeamAScore,
                isWinner = !fixture.winnerName.isNullOrBlank() && fixture.winnerName.equals(fixture.teamAName, ignoreCase = true),
                isReentry = !fixture.teamAReentryEventId.isNullOrBlank(),
                canEditSlot = canEditSlots && isUnstarted && fixture.teamASourceFixtureId.isNullOrBlank(),
                isEditableDependencyMatch = false,
                onTapSlot = {
                    if (canEditSlots && isUnstarted && fixture.teamASourceFixtureId.isNullOrBlank()) {
                        onTapSlot("A")
                    } else {
                        onTapMatch()
                    }
                },
                onRemoveSlot = if (canEditSlots && isUnstarted && fixture.teamASourceFixtureId.isNullOrBlank() && onRemoveSlot != null) {
                    { onRemoveSlot("A") }
                } else null,
                removeButtonTestTag = "bracket_remove_slot_a_${fixture.id}",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("bracket_slot_a_${fixture.id}"),
            )
            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.7f), thickness = 0.5.dp)
            BracketTeamSlotRow(
                teamName = fixture.teamBName,
                sourceLabel = fixture.teamBSourceLabel,
                hasSourceDependency = !fixture.teamBSourceFixtureId.isNullOrBlank(),
                score = liveTeamBScore,
                isWinner = !fixture.winnerName.isNullOrBlank() && fixture.winnerName.equals(fixture.teamBName, ignoreCase = true),
                isReentry = !fixture.teamBReentryEventId.isNullOrBlank(),
                canEditSlot = canEditSlots && isUnstarted && fixture.teamBSourceFixtureId.isNullOrBlank(),
                isEditableDependencyMatch = !fixture.teamBSourceFixtureId.isNullOrBlank(),
                onTapSlot = {
                    if (canEditSlots && isUnstarted && fixture.teamBSourceFixtureId.isNullOrBlank()) {
                        onTapSlot("B")
                    } else {
                        onTapMatch()
                    }
                },
                onRemoveSlot = if (canEditSlots && isUnstarted && fixture.teamBSourceFixtureId.isNullOrBlank() && onRemoveSlot != null) {
                    { onRemoveSlot("B") }
                } else null,
                removeButtonTestTag = "bracket_remove_slot_b_${fixture.id}",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("bracket_slot_b_${fixture.id}"),
            )
        }
    }
}

@Composable
private fun BracketTeamSlotRow(
    teamName: String,
    sourceLabel: String?,
    hasSourceDependency: Boolean,
    score: String?,
    isWinner: Boolean,
    isReentry: Boolean,
    canEditSlot: Boolean,
    isEditableDependencyMatch: Boolean,
    onTapSlot: () -> Unit,
    onRemoveSlot: (() -> Unit)?,
    removeButtonTestTag: String,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val isPlaceholder = TournamentFixture.isSlotPlaceholderName(teamName, sourceLabel)
    val isManuallyAssignableEmpty = canEditSlot && isPlaceholder && !hasSourceDependency && sourceLabel.isNullOrBlank()
    val displayText = when {
        isManuallyAssignableEmpty -> stringResource(R.string.fixtures_assign_team_placeholder)
        teamName.isNotBlank() -> teamName
        !sourceLabel.isNullOrBlank() -> sourceLabel
        else -> stringResource(R.string.fixtures_assign_team_placeholder)
    }
    val rowBg = if (isWinner) semantic.mintTint.copy(alpha = 0.45f) else Color.Transparent

    Row(
        modifier = modifier
            .background(rowBg)
            .clickable(onClick = onTapSlot)
            .padding(start = 8.dp, end = if (!isPlaceholder && onRemoveSlot != null) 0.dp else 8.dp),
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
                text = displayText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = when {
                        isWinner -> FontWeight.Bold
                        !isPlaceholder -> FontWeight.SemiBold
                        isManuallyAssignableEmpty -> FontWeight.Medium
                        else -> FontWeight.Normal
                    },
                ),
                color = when {
                    isWinner -> MaterialTheme.colorScheme.primary
                    isManuallyAssignableEmpty -> MaterialTheme.colorScheme.primary
                    isPlaceholder || hasSourceDependency && isPlaceholder -> MaterialTheme.colorScheme.onSurfaceVariant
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
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.padding(end = 6.dp),
            )
        } else if (!isPlaceholder && onRemoveSlot != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onRemoveSlot)
                    .testTag(removeButtonTestTag),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CricHubIcons.Close,
                    contentDescription = stringResource(R.string.fixtures_remove_team_cd, teamName),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
