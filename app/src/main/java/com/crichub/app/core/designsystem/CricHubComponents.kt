package com.crichub.app.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.DisplayFontFamily
import com.crichub.app.ui.theme.LimePitch
import com.crichub.app.ui.theme.PitchEmerald
import com.crichub.app.ui.theme.ScoreMonoFontFamily

enum class SyncVisualState {
    OFFLINE_DEVICE,
    WAITING_SYNC,
    SYNCING,
    SYNCED,
    FAILED,
}

@Composable
fun CricHubBrandMark(
    modifier: Modifier = Modifier,
    darkBackground: Boolean = false,
    iconSize: Dp = 32.dp,
    fontSizeSp: Float = 21f,
) {
    val wordColor = if (darkBackground) Color.White else MaterialTheme.colorScheme.onBackground
    val dotColor = if (darkBackground) PitchEmerald else MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(iconSize * 0.28f))
                .background(PitchEmerald),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(iconSize * 0.68f)) {
                val stroke = size.minDimension * 0.135f
                // Outer crisp white C-arc open at top-right (around -40 deg)
                drawArc(
                    color = Color.White,
                    startAngle = -14f,
                    sweepAngle = 302f,
                    useCenter = false,
                    topLeft = Offset(stroke * 0.5f, stroke * 0.5f),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                // Twin parallel diagonal white pitch lines inside the C
                val innerStroke = stroke * 0.78f
                val sep = stroke * 0.85f
                drawLine(
                    color = Color.White,
                    start = Offset(size.width * 0.34f - sep * 0.35f, size.height * 0.61f - sep * 0.35f),
                    end = Offset(size.width * 0.60f - sep * 0.35f, size.height * 0.35f - sep * 0.35f),
                    strokeWidth = innerStroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White,
                    start = Offset(size.width * 0.43f + sep * 0.35f, size.height * 0.70f + sep * 0.35f),
                    end = Offset(size.width * 0.69f + sep * 0.35f, size.height * 0.44f + sep * 0.35f),
                    strokeWidth = innerStroke,
                    cap = StrokeCap.Round,
                )
                // Lime cricket ball dot in top-right opening of the C
                drawCircle(
                    color = Color(0xFFA3E635),
                    radius = stroke * 0.88f,
                    center = Offset(size.width * 0.80f, size.height * 0.24f),
                )
            }
        }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = wordColor)) {
                    append("CricHub")
                }
                withStyle(SpanStyle(color = dotColor)) {
                    append(".")
                }
            },
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSizeSp.sp,
                letterSpacing = (-0.6).sp,
            ),
            maxLines = 1,
        )
    }
}

@Composable
fun CricHubPeriodTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.headlineMedium,
    color: Color = MaterialTheme.colorScheme.onBackground,
    dotColor: Color = MaterialTheme.colorScheme.primary,
) {
    val clean = text.trimEnd()
    val hasPeriod = clean.endsWith(".")
    Text(
        text = buildAnnotatedString {
            if (hasPeriod) {
                withStyle(SpanStyle(color = color)) {
                    append(clean.dropLast(1))
                }
                withStyle(SpanStyle(color = dotColor)) {
                    append(".")
                }
            } else {
                withStyle(SpanStyle(color = color)) {
                    append(clean)
                }
            }
        },
        style = style,
        modifier = modifier,
    )
}

@Composable
fun CricHubHomeTopBar(
    region: String,
    syncState: SyncVisualState,
    pendingCount: Int,
    onRegionClick: () -> Unit,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier,
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: (() -> Unit)? = null,
    displayName: String = "",
    photoUrl: String? = null,
    onProfileClick: (() -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val shortRegion = region.substringBefore(',').trim()
        .ifBlank { androidx.compose.ui.res.stringResource(com.crichub.app.R.string.home_location_not_set) }
    val bellClick = onNotificationsClick ?: onSyncClick

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CricHubBrandMark(
                    iconSize = 32.dp,
                    fontSizeSp = 19.5f,
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    // Clean borderless Location selector matching Figma export 1, 2, 3
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onRegionClick)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("home_region_selector"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Pin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = shortRegion,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = CricHubIcons.ChevronDown,
                            contentDescription = androidx.compose.ui.res.stringResource(com.crichub.app.R.string.home_location_dialog_title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }

                    // Notification Bell Button (Borderless clean icon button matching Figma)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = bellClick)
                            .testTag("home_notifications_bell"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = CricHubIcons.Bell,
                                contentDescription = if (unreadNotificationsCount > 0) {
                                    androidx.compose.ui.res.stringResource(
                                        com.crichub.app.R.string.notifications_bell_unread_cd,
                                        unreadNotificationsCount,
                                    )
                                } else {
                                    androidx.compose.ui.res.stringResource(
                                        com.crichub.app.R.string.notifications_bell_cd,
                                    )
                                },
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp),
                            )
                            if (unreadNotificationsCount > 0) {
                                val badgeText = if (unreadNotificationsCount > 99) "99+" else unreadNotificationsCount.toString()
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 2.dp, y = (-2).dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MaterialTheme.colorScheme.error)
                                        .padding(horizontal = if (unreadNotificationsCount >= 10) 4.dp else 0.dp)
                                        .then(
                                            if (unreadNotificationsCount < 10) {
                                                Modifier.size(16.dp)
                                            } else {
                                                Modifier.height(16.dp)
                                            }
                                        )
                                        .testTag("home_notifications_unread_badge"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            lineHeight = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onError,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Profile Avatar (Warm Beige circle with dark initials like RD in Figma, initials only in header)
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .then(
                                if (onProfileClick != null) {
                                    Modifier.clickable(onClick = onProfileClick)
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("home_profile_avatar"),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProfileAvatar(
                            name = displayName,
                            photoUrl = null,
                            size = 26.dp,
                            accentColor = Color(0xFF4A3E2C),
                            containerColor = Color(0xFFEBE6D8),
                            contentDescription = androidx.compose.ui.res.stringResource(com.crichub.app.R.string.nav_profile),
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        }
    }
}

@Composable
fun ProfileAvatar(
    name: String,
    photoUrl: String? = null,
    size: Dp = 34.dp,
    contentDescription: String? = null,
    accentColor: Color = Color(0xFF4A3E2C),
    containerColor: Color = Color(0xFFEBE6D8),
) {
    val context = LocalContext.current
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "CH"
        }
    }
    val resolvedUrl = remember(photoUrl, context) {
        MediaUrlResolver.resolveLogoDisplayUrl(photoUrl, sizePx = 180, context = context)
    }

    @Composable
    fun InitialsCircle() {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(containerColor)
                .border(1.dp, CricHubThemeTokens.colors.cardBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (size <= 28.dp) 10.sp else 12.sp,
                ),
                color = accentColor,
                maxLines = 1,
            )
        }
    }

    if (!resolvedUrl.isNullOrBlank()) {
        val request = remember(resolvedUrl, context) {
            ImageRequest.Builder(context)
                .data(resolvedUrl)
                .memoryCacheKey(resolvedUrl)
                .diskCacheKey(resolvedUrl)
                .crossfade(true)
                .build()
        }
        SubcomposeAsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(1.dp, CricHubThemeTokens.colors.cardBorder, CircleShape),
            loading = { InitialsCircle() },
            error = { InitialsCircle() },
        )
    } else {
        InitialsCircle()
    }
}

@Composable
fun OrganizerIdentityRow(
    avatarName: String,
    identityText: String,
    modifier: Modifier = Modifier,
) {
    if (identityText.isBlank()) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProfileAvatar(
            name = avatarName.ifBlank { identityText },
            photoUrl = null,
            size = 22.dp,
            contentDescription = null,
        )
        Text(
            text = identityText,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
fun DiscoveryEntryBanner(
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionTestTag: String = "",
) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard(
        onClick = onClick,
        containerColor = semantic.subtleSurface,
        modifier = modifier
            .fillMaxWidth()
            .then(if (actionTestTag.isNotBlank()) Modifier.testTag(actionTestTag) else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(semantic.mintTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CricHubIcons.Explore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = CricHubIcons.ArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun CricHubFlowTopBar(
    onBack: () -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .minimumInteractiveComponentSize()
                        .testTag("flow_back_button"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.ChevronLeft,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }

                CricHubBrandMark(
                    modifier = Modifier.align(Alignment.Center),
                    iconSize = 30.dp,
                    fontSizeSp = 20f,
                )

                if (onClose != null) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .minimumInteractiveComponentSize()
                            .testTag("flow_close_button"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        }
    }
}

@Composable
fun CricHubEyebrowHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    stepLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = eyebrow.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                ),
                color = MaterialTheme.colorScheme.primary,
            )
            if (!stepLabel.isNullOrBlank()) {
                Text(
                    text = stepLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 27.sp,
                lineHeight = 32.sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun CricHubBottomSheetHeader(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("sheet_close_button"),
        ) {
            Icon(
                imageVector = CricHubIcons.Close,
                contentDescription = "Close",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun CricHubChipTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCheckmark: Boolean = true,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) semantic.mintTint else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
        ),
        modifier = modifier.minimumInteractiveComponentSize(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            if (selected && showCheckmark) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = CricHubIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun CricHubCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = CricHubThemeTokens.colors.cardBorder,
    borderWidth: Dp = 1.dp,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardColors = CardDefaults.cardColors(containerColor = containerColor)
    val border = BorderStroke(borderWidth, borderColor)
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = cardColors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = cardColors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            content = content,
        )
    }
}

@Composable
fun <T> CricHubFilterChipRow(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    labelProvider: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    isLiveOption: ((T) -> Boolean)? = null,
    testTagProvider: ((T) -> String)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = semantic.subtleSurface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                val selected = option == selectedOption
                val isLive = isLiveOption?.invoke(option) == true
                val tag = testTagProvider?.invoke(option)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (selected) semantic.scoreboardBg else Color.Transparent
                        )
                        .then(if (!tag.isNullOrBlank()) Modifier.testTag(tag) else Modifier)
                        .clickable { onOptionSelected(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (isLive) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(semantic.liveDot),
                            )
                        }
                        Text(
                            text = labelProvider(option),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                            ),
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CricHubPrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val semantic = CricHubThemeTokens.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = semantic.scoreboardBg,
            contentColor = Color.White,
            disabledContainerColor = semantic.scoreboardBg.copy(alpha = 0.5f),
            disabledContentColor = Color.White.copy(alpha = 0.7f),
        ),
        modifier = modifier.height(44.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
fun CricHubLimePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showArrow: Boolean = true,
) {
    val semantic = CricHubThemeTokens.colors
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = semantic.limeAccent,
            contentColor = semantic.limeInk,
        ),
        modifier = modifier.height(44.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
            if (showArrow) {
                Icon(
                    imageVector = CricHubIcons.ArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CricHubTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("topbar_back_button"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.ChevronLeft,
                        contentDescription = "Back",
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

@Composable
fun CricHubGreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = "Back",
    applyStatusBarsPadding: Boolean = true,
    actions: @Composable () -> Unit = {},
) {
    val semantic = CricHubThemeTokens.colors
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val headerBg = if (isDarkTheme) semantic.scoreboardBg else PitchEmerald
    val headerFg = if (isDarkTheme) semantic.scoreboardText else Color.White

    Surface(
        color = headerBg,
        contentColor = headerFg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (applyStatusBarsPadding) Modifier.statusBarsPadding() else Modifier)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("topbar_back_button"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.ChevronLeft,
                        contentDescription = backContentDescription,
                        tint = headerFg,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = headerFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = headerFg.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                actions()
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    actionTestTag: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = CricHubThemeTokens.colors.mintTint,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .minimumInteractiveComponentSize()
                    .then(if (!actionTestTag.isNullOrBlank()) Modifier.testTag(actionTestTag) else Modifier)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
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

@Composable
fun MatchStatusBadge(
    status: MatchStatus,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val (label, dotColor, textColor) = when (status) {
        MatchStatus.LIVE -> Triple("LIVE", semantic.liveDot, semantic.liveDot)
        MatchStatus.INNINGS_BREAK -> Triple("BREAK", semantic.gold, semantic.gold)
        MatchStatus.SCHEDULED -> Triple("UPCOMING", semantic.four, semantic.four)
        MatchStatus.INTERRUPTED -> Triple("PAUSED", semantic.gold, semantic.gold)
        MatchStatus.COMPLETED -> Triple("COMPLETED", semantic.live, MaterialTheme.colorScheme.onSurfaceVariant)
        MatchStatus.ABANDONED -> Triple("ABANDONED", semantic.wicket, semantic.wicket)
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            ),
            color = textColor,
        )
    }
}

@Composable
fun SyncStatusBadge(
    syncState: SyncVisualState,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val (icon, tint) = when (syncState) {
        SyncVisualState.OFFLINE_DEVICE -> Icons.Rounded.CloudOff to MaterialTheme.colorScheme.onSurfaceVariant
        SyncVisualState.WAITING_SYNC -> Icons.Rounded.CloudSync to semantic.gold
        SyncVisualState.SYNCING -> Icons.Rounded.CloudSync to semantic.four
        SyncVisualState.SYNCED -> Icons.Rounded.CloudDone to semantic.live
        SyncVisualState.FAILED -> Icons.Rounded.ErrorOutline to semantic.wicket
    }
    Surface(
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.18f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DeliveryBallPill(
    label: String,
    isWicket: Boolean = false,
    isFour: Boolean = false,
    isSix: Boolean = false,
    isExtra: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val targetBg = when {
        isWicket -> semantic.wicketBg
        isSix || isFour -> semantic.mintTint
        isExtra -> semantic.gold.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surface
    }
    val fg = when {
        isWicket -> semantic.wicket
        isSix || isFour -> MaterialTheme.colorScheme.primary
        isExtra -> semantic.gold
        else -> MaterialTheme.colorScheme.onSurface
    }
    val border = when {
        isWicket -> semantic.wicketBorder
        isSix || isFour -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        isExtra -> semantic.gold.copy(alpha = 0.35f)
        else -> semantic.cardBorder
    }
    val bg by animateColorAsState(targetValue = targetBg, label = "ballPillBg")
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun TeamCrest(
    name: String,
    shortName: String = "",
    logoUrl: String? = null,
    size: Dp = 42.dp,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    filledBackground: Color? = null,
) {
    val context = LocalContext.current
    val initials = remember(name, shortName) {
        if (shortName.isNotBlank()) {
            shortName.take(3).uppercase()
        } else {
            name.trim().split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifEmpty { "XI" }
        }
    }
    val resolvedLogoUrl = remember(logoUrl, context) {
        MediaUrlResolver.resolveLogoDisplayUrl(logoUrl, sizePx = 200, context = context)
    }

    @Composable
    fun InitialsCrest() {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(filledBackground ?: CricHubThemeTokens.colors.mintTint)
                .border(1.dp, CricHubThemeTokens.colors.cardBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = ScoreMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (size <= 32.dp) 10.sp else 12.sp,
                ),
                color = accentColor,
                maxLines = 1,
            )
        }
    }

    if (!resolvedLogoUrl.isNullOrBlank()) {
        val request = remember(resolvedLogoUrl, context) {
            ImageRequest.Builder(context)
                .data(resolvedLogoUrl)
                .memoryCacheKey(resolvedLogoUrl)
                .diskCacheKey(resolvedLogoUrl)
                .crossfade(true)
                .build()
        }
        SubcomposeAsyncImage(
            model = request,
            contentDescription = "$name crest",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(1.dp, accentColor.copy(alpha = 0.25f), CircleShape),
            loading = { InitialsCrest() },
            error = { InitialsCrest() },
        )
    } else {
        InitialsCrest()
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    description: String,
    icon: ImageVector = CricHubIcons.Matches,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    primaryActionTestTag: String? = null,
    secondaryActionTestTag: String? = null,
) {
    CricHubCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(CricHubThemeTokens.colors.mintTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onAction,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .then(if (!primaryActionTestTag.isNullOrBlank()) Modifier.testTag(primaryActionTestTag) else Modifier),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSecondaryAction,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, CricHubThemeTokens.colors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .then(if (!secondaryActionTestTag.isNullOrBlank()) Modifier.testTag(secondaryActionTestTag) else Modifier),
                ) {
                    Text(
                        text = secondaryActionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

data class CricHubPlayerOption(
    val name: String,
    val badgeText: String? = null,
    val enabled: Boolean = true,
    val id: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CricHubPlayerDropdownSelector(
    label: String,
    selectedPlayer: String,
    options: List<String>,
    onPlayerSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Select player",
    testTag: String = "",
    compact: Boolean = false,
) {
    CricHubPlayerDropdownSelectorWithStatus(
        label = label,
        selectedPlayer = selectedPlayer,
        options = options.filter { it.isNotBlank() }.map { CricHubPlayerOption(name = it) },
        onPlayerSelected = onPlayerSelected,
        modifier = modifier,
        placeholder = placeholder,
        testTag = testTag,
        compact = compact,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CricHubPlayerDropdownSelectorWithStatus(
    label: String,
    selectedPlayer: String,
    options: List<CricHubPlayerOption>,
    onPlayerSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Select player",
    testTag: String = "",
    compact: Boolean = false,
    selectedPlayerId: String? = null,
    onOptionSelected: ((CricHubPlayerOption) -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = (if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge)
                    .copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (selectedPlayer.isNotBlank()) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 46.dp else 52.dp)
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .testTag(testTag),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (compact) 12.dp else 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedPlayer.ifBlank { placeholder },
                        style = (if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge).copy(
                            fontWeight = if (selectedPlayer.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (selectedPlayer.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = CricHubIcons.ChevronDown,
                        contentDescription = "Select $label",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .exposedDropdownSize(matchTextFieldWidth = true)
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                val filtered = options.filter { it.name.isNotBlank() }
                if (filtered.isEmpty()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "No available players",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        onClick = { expanded = false },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                } else {
                    filtered.forEach { option ->
                        val isOptionSelected = if (!selectedPlayerId.isNullOrBlank() && !option.id.isNullOrBlank()) {
                            option.id == selectedPlayerId
                        } else {
                            option.name == selectedPlayer
                        }
                        DropdownMenuItem(
                            enabled = option.enabled,
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = option.name,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (isOptionSelected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = when {
                                            !option.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            isOptionSelected -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!option.badgeText.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = option.badgeText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (!option.enabled) semantic.wicket.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            onClick = {
                                if (option.enabled) {
                                    onPlayerSelected(option.name)
                                    onOptionSelected?.invoke(option)
                                    expanded = false
                                }
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                        )
                    }
                }
            }
        }
    }
}


