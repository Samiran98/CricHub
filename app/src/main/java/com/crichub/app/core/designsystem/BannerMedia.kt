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

@DrawableRes
fun resolveTournamentFallbackDrawable(
    category: TournamentCategory = TournamentCategory.CUSTOM,
    playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    ballType: BallType? = null,
): Int {
    // Priority 3: Playing format + ball type themed default
    when (playingFormat) {
        PlayingFormat.BOX_CRICKET -> return R.drawable.img_cat_turf_box
        PlayingFormat.FULL_FAIR_ACTION -> return R.drawable.img_cat_club_tournament
        PlayingFormat.SHORT_TO_LONG -> return R.drawable.img_cat_village_cricket
        PlayingFormat.CUSTOM, PlayingFormat.NOT_SPECIFIED -> Unit
    }
    if (ballType == BallType.LEATHER) {
        return R.drawable.img_cat_club_tournament
    }
    // Category / Priority 4 generic tournament fallback
    return when (category) {
        TournamentCategory.VILLAGE -> R.drawable.img_cat_village_cricket
        TournamentCategory.TURF -> R.drawable.img_cat_turf_box
        TournamentCategory.CLUB -> R.drawable.img_cat_club_tournament
        TournamentCategory.CORPORATE -> R.drawable.img_cat_corporate_cup
        TournamentCategory.SCHOOL_COLLEGE -> R.drawable.img_cricket_pitch_hero
        TournamentCategory.CUSTOM -> R.drawable.img_tournament_trophy
    }
}

fun TournamentPosterConfig.hasCustomPosterArtwork(): Boolean {
    val normHex = brandColorHex.trim().uppercase()
    val normMono = monogram.trim().uppercase()
    return template != PosterTemplateStyle.HERITAGE ||
        (normHex.isNotBlank() && normHex != "#103325") ||
        (normMono.isNotBlank() && normMono != "CH")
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

/**
 * Shared Tournament Banner renderer honoring strict priority:
 * 1. Custom uploaded bannerUrl (HTTPS normalized + Cloudinary width optimization)
 * 2. Custom generated PosterConfig artwork
 * 3. Format + BallType themed drawable fallback
 * 4. Category / Generic tournament drawable fallback
 */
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
) {
    val context = LocalContext.current
    val resolvedDisplayUrl = remember(bannerUrl, widthHintPx, context) {
        MediaUrlResolver.resolveBannerDisplayUrl(
            raw = bannerUrl,
            widthPx = widthHintPx,
            context = context,
        )
    }
    var showFullPreview by remember { mutableStateOf(false) }

    val clickModifier = if (enableFullScreenPreview && !resolvedDisplayUrl.isNullOrBlank()) {
        Modifier.clickable { showFullPreview = true }
    } else {
        Modifier
    }

    Box(modifier = modifier.then(clickModifier)) {
        if (!resolvedDisplayUrl.isNullOrBlank()) {
            val request = remember(resolvedDisplayUrl, context) {
                ImageRequest.Builder(context)
                    .data(resolvedDisplayUrl)
                    .memoryCacheKey(resolvedDisplayUrl)
                    .diskCacheKey(resolvedDisplayUrl)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = "$title banner",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    BannerShimmerPlaceholder(modifier = Modifier.fillMaxSize())
                },
                error = {
                    TournamentFallbackContent(
                        title = title,
                        category = category,
                        playingFormat = playingFormat,
                        ballType = ballType,
                        posterConfig = posterConfig,
                        contentScale = contentScale,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
            )
        } else {
            TournamentFallbackContent(
                title = title,
                category = category,
                playingFormat = playingFormat,
                ballType = ballType,
                posterConfig = posterConfig,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (showFullPreview && !bannerUrl.isNullOrBlank()) {
        FullScreenImagePreviewDialog(
            title = title,
            imageUrl = bannerUrl,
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
    enableFullScreenPreview: Boolean = false,
) {
    TournamentBannerMedia(
        title = title,
        bannerUrl = bannerUrl,
        category = TournamentCategory.CUSTOM,
        playingFormat = playingFormat,
        ballType = ballType,
        posterConfig = null,
        modifier = modifier,
        contentScale = contentScale,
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
    val previewUrl = remember(imageUrl, context) {
        MediaUrlResolver.resolveFullPreviewUrl(imageUrl, context) ?: imageUrl
    }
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
                        .data(previewUrl)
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
