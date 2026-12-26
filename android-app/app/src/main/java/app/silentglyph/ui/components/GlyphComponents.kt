package app.silentglyph.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.silentglyph.model.QuickCommand
import app.silentglyph.model.RAYCAST_COMMANDS
import app.silentglyph.model.ShieldMode
import app.silentglyph.ui.theme.NothingColors

@Composable
fun GlyphShieldRing(
    mode: ShieldMode,
    engineEnabled: Boolean,
    ceilingDb: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = engineEnabled && mode != ShieldMode.OFF
    val pulse by rememberInfiniteTransition(label = "glyph_pulse").animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val litSegments = when {
        !engineEnabled -> 0
        mode == ShieldMode.OFF -> 0
        mode == ShieldMode.LOW -> 1
        mode == ShieldMode.STRICT -> 2
        else -> 3
    }

    Box(
        modifier = modifier
            .size(196.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(196.dp)) {
            val strokeOuter = 8.dp.toPx()
            val inset = strokeOuter + 8.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Dotted outer Nothing glyph track
            val center = Offset(size.width / 2f, size.height / 2f)
            val dotRadius = (size.minDimension / 2f) - 4.dp.toPx()
            for (deg in 0 until 360 step 12) {
                val rad = Math.toRadians(deg.toDouble())
                val x = center.x + (kotlin.math.cos(rad) * dotRadius).toFloat()
                val y = center.y + (kotlin.math.sin(rad) * dotRadius).toFloat()
                drawCircle(
                    color = if (active && deg % 36 == 0) NothingColors.White.copy(alpha = 0.55f) else NothingColors.Border,
                    radius = if (deg % 36 == 0) 1.6.dp.toPx() else 1.dp.toPx(),
                    center = Offset(x, y)
                )
            }

            // 3 Glyph segments representing shield strength
            val segStarts = listOf(-135f, -15f, 105f)
            val sweep = 102f
            segStarts.forEachIndexed { idx, start ->
                val isLit = idx < litSegments
                val color = when {
                    !isLit -> NothingColors.SurfaceRaised
                    mode == ShieldMode.LIBRARY -> NothingColors.Red.copy(alpha = pulse)
                    idx == 2 -> NothingColors.Red
                    else -> NothingColors.White
                }
                drawArc(
                    color = color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
                )
            }

            // Inner hairline ring
            drawCircle(
                color = if (active) NothingColors.BorderStrong else NothingColors.Border,
                radius = size.minDimension * 0.34f,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (active) NothingColors.Red else NothingColors.Subtle)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (engineEnabled) "SHIELD ${mode.shortCode}" else "BYPASS",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.8.sp,
                    color = NothingColors.Muted
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (engineEnabled) mode.label else "OFF",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                letterSpacing = 2.sp,
                color = NothingColors.White
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${String.format("%.1f", mode.leakReductionDb)} dB · CAP ${String.format("%.0f", minOf(ceilingDb, mode.ceilingDb))}",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = if (active) NothingColors.White.copy(alpha = 0.72f) else NothingColors.Subtle
            )
        }
    }
}

@Composable
fun ResponseCurveCanvas(
    rawGainsDb: List<Float>,
    effectiveGainsDb: List<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(NothingColors.Surface)
            .border(1.dp, NothingColors.Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        val w = size.width
        val h = size.height
        val zeroY = h / 2f

        // Zero dB grid + leak zone highlight (2k - 8k Hz indices 6..8)
        val stepX = w / (rawGainsDb.size - 1).coerceAtLeast(1)
        val leakLeft = stepX * 5.6f
        val leakRight = stepX * 8.4f
        drawRect(
            brush = Brush.verticalGradient(
                listOf(NothingColors.Red.copy(alpha = 0.14f), Color.Transparent)
            ),
            topLeft = Offset(leakLeft, 0f),
            size = Size(leakRight - leakLeft, h)
        )

        drawLine(
            color = NothingColors.BorderStrong,
            start = Offset(0f, zeroY),
            end = Offset(w, zeroY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
        )

        fun yFor(db: Float): Float {
            val norm = (db / 14f).coerceIn(-1f, 1f)
            return zeroY - norm * (h * 0.44f)
        }

        // Raw user EQ dashed curve
        val rawPath = Path()
        rawGainsDb.forEachIndexed { idx, g ->
            val x = idx * stepX
            val y = yFor(g)
            if (idx == 0) rawPath.moveTo(x, y) else rawPath.lineTo(x, y)
        }
        drawPath(
            path = rawPath,
            color = NothingColors.Subtle,
            style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
        )

        // Effective anti-leak EQ curve
        val effPath = Path()
        effectiveGainsDb.forEachIndexed { idx, g ->
            val x = idx * stepX
            val y = yFor(g)
            if (idx == 0) effPath.moveTo(x, y) else effPath.lineTo(x, y)
        }
        drawPath(
            path = effPath,
            color = NothingColors.White,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )

        effectiveGainsDb.forEachIndexed { idx, g ->
            val x = idx * stepX
            val y = yFor(g)
            val inLeakZone = idx in 6..8
            drawCircle(
                color = if (inLeakZone) NothingColors.Red else NothingColors.White,
                radius = 3.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

@Composable
fun RaycastCommandTrigger(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NothingColors.SurfaceRaised)
            .border(1.dp, NothingColors.BorderStrong, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Command Search",
            tint = NothingColors.Muted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "Run command, preset, mask...",
            color = NothingColors.Muted,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(NothingColors.Void)
                .border(1.dp, NothingColors.Border, RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = "⌘K",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = NothingColors.White
            )
        }
    }
}

@Composable
fun RaycastCommandDialog(
    onDismiss: () -> Unit,
    onExecute: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) RAYCAST_COMMANDS
        else RAYCAST_COMMANDS.filter {
            it.title.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                it.keywords.lowercase().contains(q) ||
                it.category.label.lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(NothingColors.Surface)
                .border(1.dp, NothingColors.BorderStrong, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = NothingColors.Red,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 15.sp,
                            color = NothingColors.White
                        ),
                        decorationBox = { inner ->
                            if (query.isEmpty()) {
                                Text(
                                    "Type leak, brown, eq, clean, duck...",
                                    color = NothingColors.Subtle,
                                    fontSize = 15.sp
                                )
                            }
                            inner()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = NothingColors.Muted,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(onClick = onDismiss)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(NothingColors.Border)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .padding(vertical = 8.dp)
                ) {
                    items(filtered, key = { it.id }) { cmd ->
                        CommandRow(command = cmd, onClick = { onExecute(cmd.id) })
                    }
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = "NO MATCHING COMMAND",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = NothingColors.Muted,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandRow(command: QuickCommand, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(NothingColors.SurfaceRaised)
                        .border(1.dp, NothingColors.Border, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = command.category.label,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        letterSpacing = 0.8.sp,
                        color = NothingColors.Muted
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = command.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = NothingColors.White
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = command.subtitle,
                fontSize = 11.sp,
                color = NothingColors.Muted
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = command.shortcut,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = NothingColors.Subtle
        )
    }
}
