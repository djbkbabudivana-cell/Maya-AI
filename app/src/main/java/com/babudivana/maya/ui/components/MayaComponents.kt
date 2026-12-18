package com.babudivana.maya.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.babudivana.maya.ui.theme.LocalMayaColors
import com.example.R
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun MayaBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val ext = LocalMayaColors.current
    val bg = MaterialTheme.colorScheme.background
    val glow1 = ext.glowPrimary.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
    val glow2 = ext.glowSecondary.copy(alpha = if (ext.isDark) 0.18f else 0.10f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glow1, Color.Transparent),
                        center = Offset(size.width * 0.2f, size.height * 0.14f),
                        radius = size.width * 0.9f
                    ),
                    radius = size.width * 0.9f,
                    center = Offset(size.width * 0.2f, size.height * 0.14f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glow2, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.45f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.85f, size.height * 0.45f)
                )
            }
    ) {
        content()
    }
}

@Composable
fun MayaAvatarGlow(
    size: Dp = 128.dp,
    isActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ext = LocalMayaColors.current
    val infinite = rememberInfiniteTransition(label = "avatar_glow")
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 800 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Box(
        modifier = modifier.size(size + 30.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = (this.size.minDimension / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ext.glowSecondary.copy(alpha = if (isActive) 0.45f else 0.22f),
                        ext.glowPrimary.copy(alpha = if (isActive) 0.28f else 0.14f),
                        Color.Transparent
                    ),
                    radius = radius * pulse
                ),
                radius = radius * pulse
            )
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        ext.glowPrimary.copy(alpha = 0.85f),
                        ext.glowSecondary.copy(alpha = 0.9f),
                        ext.accentCyan.copy(alpha = 0.55f),
                        ext.glowPrimary.copy(alpha = 0.85f)
                    )
                ),
                radius = radius * 0.88f,
                style = Stroke(width = if (isActive) 3.5.dp.toPx() else 2.dp.toPx()),
                alpha = if (isActive) 1f else 0.72f
            )
        }
        val _unused = rotation // kept active for smooth recomposition shimmer when listening
        Image(
            painter = painterResource(id = R.drawable.img_maya_avatar),
            contentDescription = "Maya AI Avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(ext.glowPrimary, ext.glowSecondary)),
                    shape = CircleShape
                )
        )
    }
}

@Composable
fun MayaGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalMayaColors.current
    val shape = RoundedCornerShape(20.dp)
    val bg = backgroundColor ?: MaterialTheme.colorScheme.surface.copy(alpha = if (ext.isDark) 0.84f else 0.94f)
    val border = borderColor ?: ext.cardBorderSubtle

    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = bg,
        border = BorderStroke(1.dp, border),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalMayaColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
            .border(1.dp, ext.cardBorderSubtle, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiveWaveformBars(
    isActive: Boolean,
    level: Float = 0f,
    samples: List<Float> = emptyList(),
    barCount: Int = 26,
    modifier: Modifier = Modifier
) {
    val ext = LocalMayaColors.current
    val infinite = rememberInfiniteTransition(label = "wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier.fillMaxWidth().height(48.dp)) {
        val gap = 4.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2.dp.toPx())
        val midY = size.height / 2f

        for (i in 0 until barCount) {
            val amplitude = when {
                samples.isNotEmpty() -> {
                    val idx = ((i.toFloat() / barCount) * samples.size).toInt().coerceIn(0, samples.lastIndex)
                    samples[idx].coerceIn(0.08f, 1f)
                }
                isActive -> {
                    val wave = ((sin(phase + i * 0.55f) + 1f) / 2f)
                    (0.18f + wave * (0.45f + level.coerceIn(0f, 1f) * 0.5f)).coerceIn(0.12f, 1f)
                }
                else -> {
                    val idle = ((sin(phase + i * 0.35f) + 1f) / 2f)
                    0.10f + idle * 0.14f
                }
            }
            val barHeight = (size.height * amplitude).coerceAtLeast(4.dp.toPx())
            val x = i * (barWidth + gap)
            val color = if (i % 2 == 0) ext.glowPrimary else ext.glowSecondary
            drawRoundRect(
                color = color.copy(alpha = if (isActive || samples.isNotEmpty()) 0.92f else 0.42f),
                topLeft = Offset(x, midY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun MayaTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("topbar_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun BrandSignature(modifier: Modifier = Modifier) {
    val ext = LocalMayaColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(ext.glowPrimary.copy(alpha = 0.12f))
            .border(1.dp, ext.glowSecondary.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IndianTricolorFlag(width = 16.dp, height = 11.dp)
        Text(
            text = PERMANENT_DEVELOPER_IDENTITY,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalMayaColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(ext.glowPrimary.copy(alpha = 0.14f))
                .border(1.dp, ext.glowSecondary.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ext.glowPrimary,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun QuickMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    MayaGlassCard(
        modifier = modifier,
        onClick = onClick,
        borderColor = accent.copy(alpha = 0.35f)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
