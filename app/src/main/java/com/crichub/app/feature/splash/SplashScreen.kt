package com.crichub.app.feature.splash

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubBrandMark
import com.crichub.app.ui.theme.ForestHero
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    reducedMotion: Boolean,
    onAnimationFinished: () -> Unit,
) {
    val ringProgress = remember { Animatable(if (reducedMotion) 1f else 0.35f) }
    var showLogo by remember { mutableStateOf(reducedMotion) }
    var showTagline by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            delay(450)
            onAnimationFinished()
        } else {
            showLogo = true
            ringProgress.animateTo(1f, animationSpec = tween(750, easing = FastOutSlowInEasing))
            showTagline = true
            delay(750)
            onAnimationFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ForestHero)
            .systemBarsPadding(),
    ) {
        // Subtle concentric oval boundary rings inspired by the Figma splash screen
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = ringProgress.value
            val outerW = size.width * 0.94f * scale
            val outerH = size.height * 0.72f * scale
            drawOval(
                color = Color.White.copy(alpha = 0.06f),
                topLeft = Offset((size.width - outerW) / 2f, (size.height - outerH) / 2f),
                size = Size(outerW, outerH),
                style = Stroke(width = 1.2.dp.toPx()),
            )
            val innerW = size.width * 0.78f * scale
            val innerH = size.height * 0.56f * scale
            drawOval(
                color = Color.White.copy(alpha = 0.06f),
                topLeft = Offset((size.width - innerW) / 2f, (size.height - innerH) / 2f),
                size = Size(innerW, innerH),
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AnimatedVisibility(
                visible = showLogo,
                enter = fadeIn(tween(420)) + scaleIn(tween(420), initialScale = 0.92f),
            ) {
                CricHubBrandMark(
                    darkBackground = true,
                    iconSize = 44.dp,
                    fontSizeSp = 30f,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedVisibility(
                visible = showTagline,
                enter = fadeIn(tween(380)),
            ) {
                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 1.4.sp),
                    color = Color.White.copy(alpha = 0.78f),
                )
            }
        }

        Text(
            text = "Built by cricketers, for cricketers.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.52f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp),
        )
    }
}

