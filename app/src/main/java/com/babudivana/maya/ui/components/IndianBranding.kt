package com.babudivana.maya.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.babudivana.maya.ui.theme.LocalMayaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Official Indian National Tricolor hues
val IndiaSaffron = Color(0xFFFF9933)
val IndiaWhite = Color(0xFFFFFFFF)
val IndiaGreen = Color(0xFF138808)
val IndiaAshokaNavy = Color(0xFF000080)

/**
 * Permanent read-only developer identity constant.
 * Must NEVER be editable, removable, or replaced by end users.
 */
const val PERMANENT_DEVELOPER_IDENTITY = "Babu Divana rtx"
const val MADE_IN_INDIA_LABEL = "MADE IN INDIA"

@Composable
fun IndianTricolorFlag(
    width: Dp = 26.dp,
    height: Dp = 17.dp,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(3.dp))
            .border(0.6.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(3.dp))
    ) {
        val bandH = size.height / 3f
        // Saffron band
        drawRect(color = IndiaSaffron, topLeft = Offset.Zero, size = Size(size.width, bandH))
        // White band
        drawRect(color = IndiaWhite, topLeft = Offset(0f, bandH), size = Size(size.width, bandH))
        // India Green band
        drawRect(color = IndiaGreen, topLeft = Offset(0f, bandH * 2f), size = Size(size.width, bandH))

        // Ashoka Chakra centered in white band (24 spokes)
        val center = Offset(size.width / 2f, size.height / 2f)
        val chakraRadius = bandH * 0.40f
        drawCircle(
            color = IndiaAshokaNavy,
            radius = chakraRadius,
            center = center,
            style = Stroke(width = (chakraRadius * 0.16f).coerceAtLeast(0.8f))
        )
        drawCircle(
            color = IndiaAshokaNavy,
            radius = (chakraRadius * 0.18f).coerceAtLeast(0.9f),
            center = center
        )
        for (i in 0 until 24) {
            val angle = (i * 15.0) * (PI / 180.0)
            val end = Offset(
                x = center.x + (cos(angle) * chakraRadius).toFloat(),
                y = center.y + (sin(angle) * chakraRadius).toFloat()
            )
            drawLine(
                color = IndiaAshokaNavy,
                start = center,
                end = end,
                strokeWidth = (chakraRadius * 0.08f).coerceAtLeast(0.45f)
            )
        }
    }
}

@Composable
fun MadeInIndiaBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val ext = LocalMayaColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.78f else 0.92f))
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        IndiaSaffron.copy(alpha = 0.7f),
                        IndiaWhite.copy(alpha = 0.45f),
                        IndiaGreen.copy(alpha = 0.7f)
                    )
                ),
                shape = RoundedCornerShape(50)
            )
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 4.dp else 6.dp)
            .testTag("made_in_india_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        IndianTricolorFlag(
            width = if (compact) 18.dp else 22.dp,
            height = if (compact) 12.dp else 15.dp
        )
        Text(
            text = MADE_IN_INDIA_LABEL,
            style = if (compact) {
                MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            } else {
                MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            },
            color = MaterialTheme.colorScheme.onSurface
        )
        IndianTricolorFlag(
            width = if (compact) 18.dp else 22.dp,
            height = if (compact) 12.dp else 15.dp
        )
    }
}

/**
 * Permanent read-only developer identity + Made in India block.
 * Intentionally provides NO edit, delete, or override action.
 */
@Composable
fun PermanentDeveloperIdentityBlock(
    modifier: Modifier = Modifier,
    showPrefix: Boolean = true,
    compact: Boolean = false
) {
    Column(
        modifier = modifier.testTag("permanent_developer_identity"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        if (showPrefix) {
            Text(
                text = "Developed by",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = PERMANENT_DEVELOPER_IDENTITY,
            style = if (compact) {
                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            } else {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            },
            color = MaterialTheme.colorScheme.onSurface
        )
        MadeInIndiaBadge(compact = compact)
    }
}
