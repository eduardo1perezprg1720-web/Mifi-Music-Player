package com.example.mifi

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.roundToInt

@Stable
class LiquidGlassBackdropState(
    val layer: GraphicsLayer,
) {
    var coordinates: LayoutCoordinates? by mutableStateOf(null)
    var invalidationTick by mutableIntStateOf(0)
        private set

    private var counter = 0

    fun notifyBackdropUpdated() {
        counter++
        invalidationTick = counter
    }
}

val LocalLiquidGlassBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }
val LocalBottomBarContentPadding = compositionLocalOf { 0.dp }

@Composable
fun rememberLiquidGlassBackdropState(): LiquidGlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidGlassBackdropState(layer) }
}

@Composable
fun LiquidGlassBackdropContainer(
    state: LiquidGlassBackdropState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val view = LocalView.current
    val isInspection = LocalInspectionMode.current

    Box(
        modifier = modifier
            .graphicsLayer()
            .onGloballyPositioned { state.coordinates = it }
            .drawWithContent {
                state.layer.record {
                    this@drawWithContent.drawContent()
                }
                drawLayer(state.layer)
                if ((!isInspection) && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)) {
                    view.postOnAnimation {
                        state.notifyBackdropUpdated()
                    }
                }
            },
        content = content,
    )
}

@Composable
fun liquidGlassBorder(
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    width: Dp = 1.15.dp,
): BorderStroke {
    val isDark = colorScheme.background.luminance() < 0.5f
    val topLeftHighlight = Color.White.copy(alpha = if (isDark) 0.56f else 0.92f)
    val primaryAccentRim = colorScheme.primary.copy(alpha = if (isDark) 0.34f else 0.30f)
    val midNeutralRim = colorScheme.outline.copy(alpha = if (isDark) 0.18f else 0.16f)
    val bottomRightCatchlight = Color.White.copy(alpha = if (isDark) 0.24f else 0.52f)

    return BorderStroke(
        width = width,
        brush = Brush.linearGradient(
            0.00f to topLeftHighlight,
            0.32f to primaryAccentRim,
            0.68f to midNeutralRim,
            1.00f to bottomRightCatchlight,
        ),
    )
}

@Composable
fun liquidGlassMenuContainerColor(
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
): Color {
    val isDark = colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        lerp(colorScheme.surfaceContainerHighest, colorScheme.primary, 0.06f).copy(alpha = 0.90f)
    } else {
        lerp(Color.White, colorScheme.surfaceContainerHighest, 0.40f).copy(alpha = 0.92f)
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape,
    elevation: Dp = 10.dp,
    blurRadius: Dp = 20.dp,
    contentAlignment: Alignment = Alignment.Center,
    onClick: (() -> Unit)? = null,
    contentModifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val backdrop = LocalLiquidGlassBackdrop.current
    val isInspection = LocalInspectionMode.current
    val blurLayer = rememberGraphicsLayer()
    var ownCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val specularBorder = liquidGlassBorder(colorScheme = colorScheme)
    val baseBgColor = colorScheme.background
    val canLiveBlur = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) &&
        (!isInspection) &&
        (backdrop != null)

    val glassTint = if (canLiveBlur) {
        if (isDark) {
            lerp(colorScheme.surfaceContainerHighest, colorScheme.surface, 0.30f).copy(alpha = 0.44f)
        } else {
            lerp(Color.White, colorScheme.surfaceContainerHighest, 0.30f).copy(alpha = 0.50f)
        }
    } else {
        if (isDark) {
            lerp(colorScheme.surfaceContainerHighest, Color(0xFF222228), 0.35f).copy(alpha = 0.78f)
        } else {
            lerp(Color.White, colorScheme.surfaceContainerHighest, 0.42f).copy(alpha = 0.86f)
        }
    }

    val primaryGlowTint = colorScheme.primary.copy(alpha = if (isDark) 0.09f else 0.06f)

    val glassSheenColors = if (isDark) {
        arrayOf(
            0.00f to Color.White.copy(alpha = 0.22f),
            0.25f to Color.White.copy(alpha = 0.06f),
            0.65f to Color.Transparent,
            1.00f to colorScheme.primary.copy(alpha = 0.12f),
        )
    } else {
        arrayOf(
            0.00f to Color.White.copy(alpha = 0.60f),
            0.28f to Color.White.copy(alpha = 0.18f),
            0.68f to Color.Transparent,
            1.00f to colorScheme.primary.copy(alpha = 0.09f),
        )
    }

    val topSpecularEdgeColor = Color.White.copy(alpha = if (isDark) 0.30f else 0.75f)

    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = colorScheme.primary.copy(alpha = if (isDark) 0.26f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f),
            )
            .clip(shape)
            .graphicsLayer()
            .onGloballyPositioned { ownCoords = it }
            .drawBehind {
                if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) &&
                    (!isInspection) &&
                    (backdrop != null) &&
                    (backdrop.invalidationTick >= 0)
                ) {
                    val backdropCoords = backdrop.coordinates
                    val currentOwnCoords = ownCoords
                    val layerSize = backdrop.layer.size
                    if ((backdropCoords != null) && backdropCoords.isAttached &&
                        (currentOwnCoords != null) && currentOwnCoords.isAttached &&
                        (layerSize.width > 0) && (layerSize.height > 0)
                    ) {
                        val relPos = currentOwnCoords.positionInRoot() - backdropCoords.positionInRoot()
                        val blurPx = blurRadius.toPx()
                        val pad = ceil(blurPx).toInt().coerceAtLeast(1)
                        val recW = size.width.roundToInt() + (pad * 2)
                        val recH = size.height.roundToInt() + (pad * 2)
                        if ((recW > 0) && (recH > 0)) {
                            blurLayer.renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                            blurLayer.record(size = IntSize(recW, recH)) {
                                drawRect(color = baseBgColor)
                                translate(
                                    left = -(relPos.x - pad),
                                    top = -(relPos.y - pad),
                                ) {
                                    drawLayer(backdrop.layer)
                                }
                            }
                            translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                                drawLayer(blurLayer)
                            }
                        }
                    }
                }

                // Tinted translucent liquid glass body
                drawRect(color = glassTint)
                drawRect(color = primaryGlowTint)

                // Internal vertical liquid refraction sheen
                drawRect(
                    brush = Brush.verticalGradient(colorStops = glassSheenColors),
                )

                // Subtle curved top-edge specular catchlight
                drawLine(
                    brush = Brush.horizontalGradient(
                        0.00f to Color.Transparent,
                        0.22f to topSpecularEdgeColor,
                        0.78f to topSpecularEdgeColor,
                        1.00f to Color.Transparent,
                    ),
                    start = Offset(0f, 1.5f),
                    end = Offset(size.width, 1.5f),
                    strokeWidth = 2f,
                )
            }
            .then(clickModifier)
            .then(contentModifier)
            .border(border = specularBorder, shape = shape),
        contentAlignment = contentAlignment,
        content = content,
    )
}
