package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.save.SpeedUnit
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.rdColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun formatSpeed(speedKmh: Float, unit: SpeedUnit): Int =
    (speedKmh * unit.multiplierFromKmh).toInt()

val ForzaPanelShape = RoundedCornerShape(6.dp)

@Composable
fun PortraitRotateGate() {
    val c = rdColors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep)
            .padding(28.dp)
            .testTag("portrait_rotate_gate"),
        contentAlignment = Alignment.Center
    ) {
        CarbonSurfacePanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    color = c.amber.copy(alpha = 0.14f),
                    shape = ForzaPanelShape,
                    border = BorderStroke(1.dp, c.amber)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ScreenRotation,
                        contentDescription = "Rotate device to landscape",
                        tint = c.amber,
                        modifier = Modifier
                            .padding(18.dp)
                            .size(56.dp)
                    )
                }
                Text(
                    text = "REALDRIVE",
                    style = MaterialTheme.typography.displayMedium,
                    color = c.textPrimary
                )
                Text(
                    text = "LANDSCAPE ORIENTATION REQUIRED",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.amber,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Rotate your device horizontally to access the cockpit, 3D showroom, and driving telemetry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Clean dark-charcoal studio backdrop for secondary screens (no neon bokeh or radial glow).
 */
@Composable
fun MotorsportSectionBackdrop(
    @DrawableRes drawableRes: Int,
    contentDescription: String,
    accentGlow: Color = rdColors.bgDeep,
    modifier: Modifier = Modifier
) {
    val c = rdColors
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bgDeep.copy(alpha = if (c.isDark) 0.88f else 0.84f))
        )
    }
}

/**
 * Forza Horizon style flat charcoal panel: 6.dp corner radius, 1.dp hairline border,
 * soft drop shadow, and at most a very subtle top-to-bottom darkening.
 */
@Composable
fun CarbonSurfacePanel(
    modifier: Modifier = Modifier,
    accentColor: Color = rdColors.border,
    cornerCut: Dp = 6.dp,
    alpha: Float = 0.72f,
    content: @Composable BoxScope.() -> Unit
) {
    val c = rdColors
    val shape = RoundedCornerShape(6.dp)
    val effectiveAlpha = alpha.coerceIn(0.68f, 0.94f)
    val borderCol = if (accentColor == c.amber || accentColor == c.racingRed || accentColor == c.emerald) {
        accentColor.copy(alpha = 0.55f)
    } else {
        c.panelBorder
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 4.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        c.panelTop.copy(alpha = effectiveAlpha),
                        c.panelBottom.copy(alpha = (effectiveAlpha + 0.04f).coerceAtMost(0.95f))
                    )
                )
            )
            .border(width = 1.dp, color = borderCol, shape = shape),
        content = content
    )
}

/**
 * Clean flat tinted square icon container for dock tiles and vehicle cards.
 */
@Composable
fun GlossyTileIconBadge(
    topColor: Color,
    bottomColor: Color = topColor,
    borderColor: Color = Color.White.copy(alpha = 0.14f),
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(topColor.copy(alpha = 0.18f))
            .border(1.dp, borderColor, shape),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun MotorsportSectionHeader(
    title: String,
    subtitle: String? = null,
    accentColor: Color = rdColors.amber,
    modifier: Modifier = Modifier
) {
    val c = rdColors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(if (subtitle != null) 26.dp else 16.dp)
                .background(accentColor, shape = RoundedCornerShape(2.dp))
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textDim
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotorsportSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f
) {
    val c = rdColors
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        modifier = modifier,
        thumb = {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(c.knob, CircleShape)
                    .border(1.5.dp, c.amber, CircleShape)
            )
        },
        track = { sliderState ->
            val span = (sliderState.valueRange.endInclusive - sliderState.valueRange.start).coerceAtLeast(1e-5f)
            val fraction = ((sliderState.value - sliderState.valueRange.start) / span).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.track)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(c.amber, RoundedCornerShape(2.dp))
                )
            }
        }
    )
}

@Composable
fun themedFilterChipColors(accent: Color = rdColors.amber): SelectableChipColors {
    val c = rdColors
    return FilterChipDefaults.filterChipColors(
        containerColor = c.cardSubsurface,
        labelColor = c.textDim,
        iconColor = c.textDim,
        selectedContainerColor = accent.copy(alpha = 0.20f),
        selectedLabelColor = c.textPrimary,
        selectedLeadingIconColor = accent
    )
}

@Composable
fun themedFilterChipBorder(selected: Boolean, accent: Color = rdColors.amber): BorderStroke {
    val c = rdColors
    return BorderStroke(
        width = 1.dp,
        color = if (selected) accent else c.panelBorder
    )
}

@Composable
fun themedSwitchColors(): SwitchColors {
    val c = rdColors
    return SwitchDefaults.colors(
        checkedThumbColor = c.textOnBrightAccent,
        checkedTrackColor = c.amber,
        checkedBorderColor = c.amber,
        uncheckedThumbColor = c.textDim,
        uncheckedTrackColor = c.track,
        uncheckedBorderColor = c.panelBorder
    )
}

@Composable
fun AnimatedDigitalCounter(
    targetValue: Int,
    suffix: String = "",
    color: Color = rdColors.textPrimary,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.headlineLarge
) {
    val animated by animateIntAsState(
        targetValue = targetValue,
        animationSpec = tween(durationMillis = 120),
        label = "digital_counter"
    )
    Text(
        text = if (suffix.isEmpty()) "$animated" else "$animated $suffix",
        style = style.copy(fontFamily = BarlowCondensedFamily),
        color = color,
        fontWeight = FontWeight.SemiBold
    )
}

/**
 * Custom Canvas 5-axis performance radar comparing Stock (muted) vs Tuned/Current (amber).
 */
@Composable
fun MultiAxisPerformanceChart(
    stockValues: List<Float>,
    currentValues: List<Float>,
    labels: List<String> = listOf("PWR", "SPD", "GRP", "BRK", "AERO"),
    accentColor: Color = rdColors.amber,
    modifier: Modifier = Modifier
) {
    val c = rdColors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(118.dp)
                .padding(4.dp)
        ) {
            val count = 5
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.44f
            val angleStep = (2.0 * PI / count).toFloat()

            listOf(0.33f, 0.66f, 1.0f).forEach { ring ->
                val ringPath = Path()
                for (i in 0 until count) {
                    val a = -PI.toFloat() / 2f + i * angleStep
                    val px = cx + cos(a) * r * ring
                    val py = cy + sin(a) * r * ring
                    if (i == 0) ringPath.moveTo(px, py) else ringPath.lineTo(px, py)
                }
                ringPath.close()
                drawPath(ringPath, c.panelBorder, style = Stroke(1f))
            }

            for (i in 0 until count) {
                val a = -PI.toFloat() / 2f + i * angleStep
                drawLine(
                    c.panelBorder,
                    Offset(cx, cy),
                    Offset(cx + cos(a) * r, cy + sin(a) * r),
                    strokeWidth = 1f
                )
            }

            fun buildPolygon(vals: List<Float>): Path = Path().apply {
                for (i in 0 until count) {
                    val v = vals.getOrElse(i) { 0f }.coerceIn(0.08f, 1f)
                    val a = -PI.toFloat() / 2f + i * angleStep
                    val px = cx + cos(a) * r * v
                    val py = cy + sin(a) * r * v
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }

            val stockPath = buildPolygon(stockValues)
            drawPath(stockPath, c.track.copy(alpha = 0.35f))
            drawPath(stockPath, c.textDim.copy(alpha = 0.7f), style = Stroke(1.4f, cap = StrokeCap.Round))

            val curPath = buildPolygon(currentValues)
            drawPath(curPath, accentColor.copy(alpha = 0.24f))
            drawPath(curPath, accentColor, style = Stroke(2f, cap = StrokeCap.Round))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            labels.forEachIndexed { idx, lbl ->
                val sPct = ((stockValues.getOrElse(idx) { 0f }) * 100).toInt()
                val cPct = ((currentValues.getOrElse(idx) { 0f }) * 100).toInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .background(c.track, RoundedCornerShape(2.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((currentValues.getOrElse(idx) { 0f }).coerceIn(0.05f, 1f))
                                .height(4.dp)
                                .background(accentColor, RoundedCornerShape(2.dp))
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (cPct > sPct) "$cPct (+${cPct - sPct})" else "$cPct",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = BarlowCondensedFamily),
                        color = if (cPct > sPct) accentColor else c.textPrimary
                    )
                }
            }
        }
    }
}
