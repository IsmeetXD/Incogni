package com.ismeetxd.turbo.ui.component

import android.content.Context
import android.graphics.Matrix
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.ismeetxd.turbo.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val ShimmerEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

private fun resolveDeviceIconShape(context: Context): Shape {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val drawable =
            runCatching { context.packageManager.getApplicationIcon(context.applicationInfo) }
                .getOrNull() ?: ContextCompat.getDrawable(context, R.mipmap.ic_launcher)

        if (drawable is AdaptiveIconDrawable) {
            val maskPath = drawable.iconMask
            val bounds = android.graphics.RectF()
            maskPath.computeBounds(bounds, true)
            if (bounds.width() > 0f && bounds.height() > 0f) {
                return object : Shape {
                    override fun createOutline(
                        size: Size,
                        layoutDirection: LayoutDirection,
                        density: Density,
                    ): Outline {
                        val scaled = android.graphics.Path(maskPath)
                        val matrix = Matrix()
                        matrix.setRectToRect(
                            bounds,
                            android.graphics.RectF(0f, 0f, size.width, size.height),
                            Matrix.ScaleToFit.FILL,
                        )
                        scaled.transform(matrix)
                        return Outline.Generic(scaled.asComposePath())
                    }
                }
            }
        }
        return RectangleShape
    }
    return RoundedCornerShape(22.dp)
}

@Composable
fun IncogniSplashOverlay(onFinished: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val iconShape = remember { resolveDeviceIconShape(context) }

    val iconBitmap = remember {
        val drawable =
            runCatching { context.packageManager.getApplicationIcon(context.applicationInfo) }
                .getOrNull() ?: ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        drawable?.toBitmap(width = 192, height = 192)?.asImageBitmap()
    }

    val startOffsetX = with(density) { 40.dp.toPx() }
    val startOffsetY = with(density) { -56.dp.toPx() }

    val logoOffsetX = remember { Animatable(startOffsetX) }
    val logoOffsetY = remember { Animatable(startOffsetY) }
    val logoScale = remember { Animatable(0.86f) }
    val logoRotation = remember { Animatable(5f) }
    val logoAlpha = remember { Animatable(0f) }

    val glowAlpha = remember { Animatable(0f) }
    val shimmerProgress = remember { Animatable(-0.6f) }

    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(with(density) { 10.dp.toPx() }) }

    val overlayAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Phase 1: Smooth bat-logo swoop into place
        launch { logoAlpha.animateTo(1f, tween(110, easing = EaseOutExpo)) }
        launch { logoOffsetX.animateTo(0f, tween(250, easing = EaseOutExpo)) }
        launch { logoOffsetY.animateTo(0f, tween(250, easing = EaseOutExpo)) }
        launch { logoScale.animateTo(1f, tween(250, easing = EaseOutExpo)) }
        launch { logoRotation.animateTo(0f, tween(250, easing = EaseOutExpo)) }

        // Phase 2: Ambient glow + Amazon-style glossy diagonal shimmer sweep + title
        delay(120)
        launch { glowAlpha.animateTo(0.28f, tween(220, easing = EaseOutExpo)) }
        launch { titleAlpha.animateTo(1f, tween(200, easing = EaseOutExpo)) }
        launch { titleOffsetY.animateTo(0f, tween(200, easing = EaseOutExpo)) }
        shimmerProgress.animateTo(1.6f, tween(360, easing = ShimmerEase))

        // Phase 3: Clean crossfade into app
        delay(60)
        overlayAlpha.animateTo(0f, tween(140, easing = EaseOutExpo))
        onFinished()
    }

    Box(
        modifier =
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = overlayAlpha.value }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0B1F24), Color(0xFF0E2B30), Color(0xFF081418))
                    )
                ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(
                    modifier = Modifier.size(164.dp).graphicsLayer { alpha = glowAlpha.value }
                ) {
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF59E6D4), Color.Transparent)
                            )
                    )
                }

                Box(
                    modifier =
                        Modifier.size(92.dp)
                            .graphicsLayer {
                                translationX = logoOffsetX.value
                                translationY = logoOffsetY.value
                                scaleX = logoScale.value
                                scaleY = logoScale.value
                                rotationZ = logoRotation.value
                                alpha = logoAlpha.value
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .drawWithContent {
                                drawContent()
                                val p = shimmerProgress.value
                                if (p > -0.55f && p < 1.55f) {
                                    val w = size.width
                                    val h = size.height
                                    val band = w * 0.55f
                                    val startX = p * (w + band) - band
                                    val startY = p * (h + band) - band
                                    drawRect(
                                        brush =
                                            Brush.linearGradient(
                                                colors =
                                                    listOf(
                                                        Color.Transparent,
                                                        Color(0x2E59E6D4),
                                                        Color(0x96FFFFFF),
                                                        Color(0x2E59E6D4),
                                                        Color.Transparent,
                                                    ),
                                                start = Offset(startX, startY),
                                                end = Offset(startX + band, startY + band),
                                            ),
                                        blendMode = BlendMode.SrcAtop,
                                    )
                                }
                            }
                ) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().clip(iconShape),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Incogni",
                color = Color(0xFFE6FAF7),
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                modifier =
                    Modifier.graphicsLayer {
                        alpha = titleAlpha.value
                        translationY = titleOffsetY.value
                    },
            )
        }
    }
}

@Composable
fun IncogniScreenShineOverlay(onFinished: () -> Unit) {
    val progress = remember { Animatable(-0.35f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1.45f,
            animationSpec = tween(durationMillis = 620, easing = EaseOutExpo),
        )
        onFinished()
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val p = progress.value
        val band = w * 0.65f
        val startX = p * (w + band * 1.4f) - band
        val startY = p * (h + band * 0.8f) - band * 0.8f

        drawRect(
            brush =
                Brush.linearGradient(
                    colors =
                        listOf(
                            Color.Transparent,
                            Color(0x1459E6D4),
                            Color(0x2CFFFFFF),
                            Color(0x1459E6D4),
                            Color.Transparent,
                        ),
                    start = Offset(startX, startY),
                    end = Offset(startX + band, startY + band * 0.72f),
                )
        )
    }
}
