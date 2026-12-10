package com.crichub.app.core.designsystem

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.crichub.app.R
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.PosterTemplateStyle
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentPosterConfig
import com.crichub.app.ui.theme.CoinGold
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.DisplayFontFamily

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha

data class BannerPresetOption(
    val uri: String,
    val label: String,
    @DrawableRes val drawableRes: Int,
)

val DefaultBannerPresets: List<BannerPresetOption> = listOf(
    BannerPresetOption(MediaUrlResolver.PRESET_VILLAGE_CRICKET, "Village Ground", R.drawable.img_cat_village_cricket),
    BannerPresetOption(MediaUrlResolver.PRESET_CLUB_TOURNAMENT, "Club Arena", R.drawable.img_cat_club_tournament),
    BannerPresetOption(MediaUrlResolver.PRESET_TURF_BOX, "Turf & Box", R.drawable.img_cat_turf_box),
    BannerPresetOption(MediaUrlResolver.PRESET_CORPORATE_CUP, "Floodlights", R.drawable.img_cat_corporate_cup),
    BannerPresetOption(MediaUrlResolver.PRESET_CRICKET_PITCH, "Main Pitch", R.drawable.img_cricket_pitch_hero),
    BannerPresetOption(MediaUrlResolver.PRESET_TOURNAMENT_TROPHY, "Trophy Stage", R.drawable.img_tournament_trophy),
)

@DrawableRes
fun resolvePresetBannerDrawableOrNull(bannerUrl: String?): Int? =
    when (MediaUrlResolver.presetKeyOrNull(bannerUrl)) {
        "village_cricket" -> R.drawable.img_cat_village_cricket
        "club_tournament" -> R.drawable.img_cat_club_tournament
        "turf_box" -> R.drawable.img_cat_turf_box
        "corporate_cup" -> R.drawable.img_cat_corporate_cup
        "cricket_pitch" -> R.drawable.img_cricket_pitch_hero
        "tournament_trophy" -> R.drawable.img_tournament_trophy
        "scoring_ground" -> R.drawable.img_onboarding_scoring
        else -> null
    }

@DrawableRes
fun resolveTournamentFallbackDrawable(
    category: TournamentCategory = TournamentCategory.CUSTOM,
    playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    ballType: BallType? = null,
): Int {
    val presetUri = MediaUrlResolver.defaultTournamentPresetUri(
        category = category,
        playingFormat = playingFormat,
        ballType = ballType,
    )
    return resolvePresetBannerDrawableOrNull(presetUri) ?: R.drawable.img_tournament_trophy
}

fun TournamentPosterConfig.hasCustomPosterArtwork(): Boolean {
    val normHex = brandColorHex.trim().uppercase()
    val normMono = monogram.trim().uppercase()
    return template != PosterTemplateStyle.HERITAGE ||
        (normHex.isNotBlank() && normHex != "#103325") ||
        (normMono.isNotBlank() && normMono != "CH")
}

@Composable
fun DefaultBannerPresetPicker(
    selectedBannerUrl: String?,
    effectiveDefaultUri: String,
    onSelectPreset: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeNormalized = MediaUrlResolver.normalizeUrl(selectedBannerUrl) ?: effectiveDefaultUri
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Choose default banner",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(DefaultBannerPresets, key = { _, item -> item.uri }) { index, preset ->
                val isSelected = activeNormalized.equals(preset.uri, ignoreCase = true)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectPreset(preset.uri) }
                        .testTag("banner_preset_$index"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 82.dp, height = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    CricHubThemeTokens.colors.cardBorder
                                },
                                shape = RoundedCornerShape(10.dp),
                            ),
                    ) {
                        Image(
                            painter = painterResource(preset.drawableRes),
                            contentDescription = preset.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (isSelected) 1f else 0.85f),
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun BannerShimmerPlaceholder(
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val infiniteTransition = rememberInfiniteTransition(label = "bannerShimmer")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmerAlpha",
    )
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        semantic.subtleSurface.copy(alpha = alpha),
                        semantic.mintTint.copy(alpha = alpha),
                        semantic.subtleSurface.copy(alpha = alpha),
                    ),
                )
            ),
    )
}

@Composable
fun TournamentPosterFallbackArt(
    title: String,
    posterConfig: TournamentPosterConfig,
    modifier: Modifier = Modifier,
) {
    val baseColor = remember(posterConfig.brandColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(posterConfig.brandColorHex)) }
            .getOrElse { Color(0xFF103325) }
    }
    val gradientColors = when (posterConfig.template) {
        PosterTemplateStyle.HERITAGE -> listOf(baseColor, Color(0xFF0A2419))
        PosterTemplateStyle.FLOODLIGHTS -> listOf(Color(0xFF0C1F1A), baseColor, Color(0xFF134B35))
        PosterTemplateStyle.CLUB_CLASSIC -> listOf(baseColor, Color(0xFF194A35))
    }

    Box(
        modifier = modifier.background(Brush.linearGradient(gradientColors)),
    ) {
        if (posterConfig.showGroundArt) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = CoinGold.copy(alpha = 0.14f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.84f, size.height * 0.24f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.minDimension * 0.6f,
                    center = Offset(size.width * 0.14f, size.height * 0.88f),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CoinGold.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, CoinGold.copy(alpha = 0.5f)),
            ) {
                Text(
                    text = posterConfig.monogram.ifBlank { "CH" }.uppercase().take(4),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    ),
                    color = CoinGold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
fun TournamentBannerMedia(
    title: String,
    bannerUrl: String?,
    category: TournamentCategory = TournamentCategory.VILLAGE,
    playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    ballType: BallType? = null,
    posterConfig: TournamentPosterConfig? = null,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    widthHintPx: Int = 900,
    enableFullScreenPreview: Boolean = false,
    preserveAspectRatio: Boolean = false,
) {
    val context = LocalContext.current
    val presetDrawableRes = remember(bannerUrl) { resolvePresetBannerDrawableOrNull(bannerUrl) }
    val rawNormalizedUrl = remember(bannerUrl, presetDrawableRes, context) {
        if (presetDrawableRes != null) {
            null
        } else {
            MediaUrlResolver.normalizeUrl(bannerUrl)
                ?.takeIf { MediaUrlResolver.isRenderableLocalOrRemote(it, context) }
        }
    }
    val resolvedDisplayUrl = remember(bannerUrl, presetDrawableRes, widthHintPx, preserveAspectRatio, context) {
        if (presetDrawableRes != null) {
            null
        } else if (preserveAspectRatio) {
            MediaUrlResolver.resolveFullPreviewUrl(raw = bannerUrl, context = context)
        } else {
            MediaUrlResolver.resolveBannerDisplayUrl(
                raw = bannerUrl,
                widthPx = widthHintPx,
                context = context,
            )
        }
    }
    var useRawUrlFallback by remember(resolvedDisplayUrl, rawNormalizedUrl) { mutableStateOf(false) }
    var showFullPreview by remember { mutableStateOf(false) }

    val activeUrl = when {
        useRawUrlFallback && !rawNormalizedUrl.isNullOrBlank() -> rawNormalizedUrl
        else -> resolvedDisplayUrl
    }

    val clickModifier = if (enableFullScreenPreview && !rawNormalizedUrl.isNullOrBlank()) {
        Modifier.clickable { showFullPreview = true }
    } else {
        Modifier
    }

    val effectiveContentScale = if (preserveAspectRatio) ContentScale.FillWidth else contentScale
    val imageModifier = if (preserveAspectRatio) {
        Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp, max = 520.dp)
    } else {
        Modifier.fillMaxSize()
    }
    val placeholderModifier = if (preserveAspectRatio) {
        Modifier
            .fillMaxWidth()
            .height(210.dp)
    } else {
        Modifier.fillMaxSize()
    }

    Box(modifier = modifier.then(clickModifier)) {
        when {
            !activeUrl.isNullOrBlank() -> {
                val request = remember(activeUrl, context) {
                    ImageRequest.Builder(context)
                        .data(activeUrl)
                        .memoryCacheKey(activeUrl)
                        .diskCacheKey(activeUrl)
                        .crossfade(true)
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = "$title banner",
                    contentScale = effectiveContentScale,
                    modifier = imageModifier,
                    loading = {
                        BannerShimmerPlaceholder(modifier = placeholderModifier)
                    },
                    error = {
                        val canRetryRaw = !useRawUrlFallback &&
                            !rawNormalizedUrl.isNullOrBlank() &&
                            rawNormalizedUrl != activeUrl
                        if (canRetryRaw) {
                            androidx.compose.runtime.LaunchedEffect(activeUrl, rawNormalizedUrl) {
                                useRawUrlFallback = true
                            }
                            BannerShimmerPlaceholder(modifier = placeholderModifier)
                        } else if (presetDrawableRes != null) {
                            Image(
                                painter = painterResource(presetDrawableRes),
                                contentDescription = "$title banner",
                                contentScale = contentScale,
                                modifier = placeholderModifier,
                            )
                        } else {
                            TournamentFallbackContent(
                                title = title,
                                category = category,
                                playingFormat = playingFormat,
                                ballType = ballType,
                                posterConfig = posterConfig,
                                contentScale = contentScale,
                                modifier = placeholderModifier,
                            )
                        }
                    },
                )
            }
            presetDrawableRes != null -> {
                val presetModifier = if (preserveAspectRatio) {
                    Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                } else {
                    Modifier.fillMaxSize()
                }
                Image(
                    painter = painterResource(presetDrawableRes),
                    contentDescription = "$title banner",
                    contentScale = contentScale,
                    modifier = presetModifier,
                )
            }
            else -> {
                val fallbackModifier = if (preserveAspectRatio) {
                    Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                } else {
                    Modifier.fillMaxSize()
                }
                TournamentFallbackContent(
                    title = title,
                    category = category,
                    playingFormat = playingFormat,
                    ballType = ballType,
                    posterConfig = posterConfig,
                    contentScale = contentScale,
                    modifier = fallbackModifier,
                )
            }
        }
    }

    if (showFullPreview && !rawNormalizedUrl.isNullOrBlank()) {
        FullScreenImagePreviewDialog(
            title = title,
            imageUrl = rawNormalizedUrl,
            onDismiss = { showFullPreview = false },
        )
    }
}

@Composable
private fun TournamentFallbackContent(
    title: String,
    category: TournamentCategory,
    playingFormat: PlayingFormat,
    ballType: BallType?,
    posterConfig: TournamentPosterConfig?,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
) {
    if (posterConfig != null && posterConfig.hasCustomPosterArtwork()) {
        TournamentPosterFallbackArt(
            title = title,
            posterConfig = posterConfig,
            modifier = modifier,
        )
    } else {
        val drawableRes = resolveTournamentFallbackDrawable(
            category = category,
            playingFormat = playingFormat,
            ballType = ballType,
        )
        Image(
            painter = painterResource(drawableRes),
            contentDescription = "$title banner",
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

@Composable
fun MatchBannerMedia(
    title: String,
    bannerUrl: String?,
    playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    ballType: BallType? = null,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    widthHintPx: Int = 900,
    enableFullScreenPreview: Boolean = false,
) {
    val effectiveBannerUrl = MediaUrlResolver.normalizeUrl(bannerUrl)
        ?: MediaUrlResolver.defaultMatchPresetUri(playingFormat = playingFormat, ballType = ballType)
    TournamentBannerMedia(
        title = title,
        bannerUrl = effectiveBannerUrl,
        category = TournamentCategory.CUSTOM,
        playingFormat = playingFormat,
        ballType = ballType,
        posterConfig = null,
        modifier = modifier,
        contentScale = contentScale,
        widthHintPx = widthHintPx,
        enableFullScreenPreview = enableFullScreenPreview,
    )
}

@Composable
fun FullScreenImagePreviewDialog(
    title: String,
    imageUrl: String,
    onDismiss: () -> Unit,
    context: Context = LocalContext.current,
) {
    val rawNormalized = remember(imageUrl) { MediaUrlResolver.normalizeUrl(imageUrl) ?: imageUrl }
    val previewUrl = remember(imageUrl, context) {
        MediaUrlResolver.resolveFullPreviewUrl(imageUrl, context) ?: rawNormalized
    }
    var useRawFallback by remember(previewUrl, rawNormalized) { mutableStateOf(false) }
    val activePreviewUrl = if (useRawFallback) rawNormalized else previewUrl

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = Color.Black.copy(alpha = 0.94f),
            modifier = Modifier
                .fillMaxSize()
                .testTag("banner_full_preview_dialog"),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(activePreviewUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = "$title full poster preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    loading = {
                        BannerShimmerPlaceholder(modifier = Modifier.fillMaxSize())
                    },
                    error = {
                        if (!useRawFallback && rawNormalized != activePreviewUrl) {
                            androidx.compose.runtime.LaunchedEffect(activePreviewUrl) {
                                useRawFallback = true
                            }
                            BannerShimmerPlaceholder(modifier = Modifier.fillMaxSize())
                        }
                    },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("banner_full_preview_close"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Close,
                                contentDescription = "Close preview",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
