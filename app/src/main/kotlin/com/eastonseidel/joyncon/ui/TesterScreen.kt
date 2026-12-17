package com.eastonseidel.joyncon.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun TesterScreen() {
    val state by GamepadTesterState.snapshot.collectAsState()
    var testCircularity by remember { mutableStateOf(GamepadTesterState.recordCircularity) }

    DisposableEffect(Unit) {
        GamepadTesterState.active = true
        onDispose {
            GamepadTesterState.active = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Gamepad Tester", style = MaterialTheme.typography.headlineMedium)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = state.deviceName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                val vidPid = if (state.connected) {
                    String.format(
                        Locale.US,
                        "Connected: Yes  ·  Vendor: %04x  Product: %04x",
                        state.vendorId,
                        state.productId,
                    )
                } else {
                    "Connected: Waiting for controller input"
                }
                Text(vidPid, style = MaterialTheme.typography.bodySmall)
                if (state.lastKeyLabel.isNotEmpty()) {
                    Text(
                        "Last key: ${state.lastKeyLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Visual controller diagram
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ControllerDiagram(
                    buttons = state.buttons,
                    axes = state.axes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                )
            }
        }

        // Dual analog stick plots + Circularity toggle
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StickPlot(
                        label = "Left Stick",
                        x = state.axes[0],
                        y = state.axes[1],
                        pressed = state.buttons[10] > 0.5f,
                        trail = state.leftTrail,
                        showCircularity = testCircularity,
                        modifier = Modifier.size(140.dp),
                    )
                    StickPlot(
                        label = "Right Stick",
                        x = state.axes[2],
                        y = state.axes[3],
                        pressed = state.buttons[11] > 0.5f,
                        trail = state.rightTrail,
                        showCircularity = testCircularity,
                        modifier = Modifier.size(140.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = testCircularity,
                            onCheckedChange = { checked ->
                                testCircularity = checked
                                GamepadTesterState.recordCircularity = checked
                                if (!checked) GamepadTesterState.clearTrails()
                            },
                        )
                        Text("Test Circularity", style = MaterialTheme.typography.bodyMedium)
                    }
                    OutlinedButton(onClick = { GamepadTesterState.clearTrails() }) {
                        Text("Clear")
                    }
                }
            }
        }

        // Axes readout
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Axes", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf("AXIS 0 (LX)", "AXIS 1 (LY)", "AXIS 2 (RX)", "AXIS 3 (RY)").forEachIndexed { idx, label ->
                        Column {
                            Text(label, style = MaterialTheme.typography.labelSmall)
                            Text(
                                String.format(Locale.US, "% .4f", state.axes[idx]),
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }

        // B0..B16 live button grid
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Buttons (Standard Gamepad)", style = MaterialTheme.typography.titleSmall)
                val labels = listOf(
                    "B0 A", "B1 B", "B2 X", "B3 Y",
                    "B4 LB", "B5 RB", "B6 LT", "B7 RT",
                    "B8 Back", "B9 Start", "B10 L3", "B11 R3",
                    "B12 Up", "B13 Down", "B14 Left", "B15 Right",
                    "B16 Home",
                )
                labels.chunked(4).forEachIndexed { rowIdx, rowLabels ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowLabels.forEachIndexed { colIdx, label ->
                            val i = rowIdx * 4 + colIdx
                            val v = state.buttons[i]
                            val active = v > 0.05f
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                )
                                Text(
                                    String.format(Locale.US, "%.2f", v),
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                        repeat(4 - rowLabels.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControllerDiagram(
    buttons: List<Float>,
    axes: List<Float>,
    modifier: Modifier = Modifier,
) {
    val outline = MaterialTheme.colorScheme.onSurfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveFill = MaterialTheme.colorScheme.surfaceVariant

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f

        // Triggers (LT = B6, RT = B7)
        val trigW = w * 0.11f
        val trigH = h * 0.16f
        val leftTrigX = cx - w * 0.28f
        val rightTrigX = cx + w * 0.28f - trigW
        val trigY = h * 0.02f

        fun drawTrigger(x: Float, value: Float) {
            drawRoundRect(
                color = inactiveFill,
                topLeft = Offset(x, trigY),
                size = Size(trigW, trigH),
                cornerRadius = CornerRadius(10f, 10f),
            )
            if (value > 0.01f) {
                val fillH = trigH * value.coerceIn(0f, 1f)
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(x, trigY + trigH - fillH),
                    size = Size(trigW, fillH),
                    cornerRadius = CornerRadius(10f, 10f),
                )
            }
            drawRoundRect(
                color = outline,
                topLeft = Offset(x, trigY),
                size = Size(trigW, trigH),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = 2.5f),
            )
        }
        drawTrigger(leftTrigX, buttons[6])
        drawTrigger(rightTrigX, buttons[7])

        // Bumpers (LB = B4, RB = B5)
        val bumpW = w * 0.16f
        val bumpH = h * 0.07f
        val bumpY = h * 0.21f
        fun drawBumper(x: Float, pressed: Boolean) {
            drawRoundRect(
                color = if (pressed) activeColor else inactiveFill,
                topLeft = Offset(x, bumpY),
                size = Size(bumpW, bumpH),
                cornerRadius = CornerRadius(12f, 12f),
            )
            drawRoundRect(
                color = outline,
                topLeft = Offset(x, bumpY),
                size = Size(bumpW, bumpH),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 2.5f),
            )
        }
        drawBumper(cx - w * 0.31f, buttons[4] > 0.5f)
        drawBumper(cx + w * 0.31f - bumpW, buttons[5] > 0.5f)

        // Controller shell outline
        val bodyPath = Path().apply {
            moveTo(cx - w * 0.30f, h * 0.32f)
            lineTo(cx + w * 0.30f, h * 0.32f)
            cubicTo(cx + w * 0.42f, h * 0.34f, cx + w * 0.46f, h * 0.68f, cx + w * 0.41f, h * 0.88f)
            cubicTo(cx + w * 0.38f, h * 0.96f, cx + w * 0.29f, h * 0.94f, cx + w * 0.22f, h * 0.78f)
            lineTo(cx - w * 0.22f, h * 0.78f)
            cubicTo(cx - w * 0.29f, h * 0.94f, cx - w * 0.38f, h * 0.96f, cx - w * 0.41f, h * 0.88f)
            cubicTo(cx - w * 0.46f, h * 0.68f, cx - w * 0.42f, h * 0.34f, cx - w * 0.30f, h * 0.32f)
            close()
        }
        drawPath(bodyPath, color = outline, style = Stroke(width = 3f))

        // Left stick (Xbox layout: upper left)
        val stickR = h * 0.11f
        val lStickCenter = Offset(cx - w * 0.24f, h * 0.49f)
        drawCircle(color = if (buttons[10] > 0.5f) activeColor.copy(alpha = 0.25f) else inactiveFill, radius = stickR, center = lStickCenter)
        drawCircle(color = outline, radius = stickR, center = lStickCenter, style = Stroke(2.5f))
        drawCircle(
            color = if (buttons[10] > 0.5f) activeColor else outline,
            radius = stickR * 0.48f,
            center = Offset(lStickCenter.x + axes[0] * stickR * 0.55f, lStickCenter.y + axes[1] * stickR * 0.55f),
        )

        // D-Pad (lower left)
        val dCenter = Offset(cx - w * 0.13f, h * 0.67f)
        val arm = h * 0.065f
        val thick = h * 0.048f
        fun drawDpadDir(dx: Float, dy: Float, pressed: Boolean) {
            drawRoundRect(
                color = if (pressed) activeColor else inactiveFill,
                topLeft = Offset(dCenter.x + dx - thick / 2f, dCenter.y + dy - thick / 2f),
                size = Size(thick, thick),
                cornerRadius = CornerRadius(4f, 4f),
            )
            drawRoundRect(
                color = outline,
                topLeft = Offset(dCenter.x + dx - thick / 2f, dCenter.y + dy - thick / 2f),
                size = Size(thick, thick),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(1.8f),
            )
        }
        drawDpadDir(0f, -arm, buttons[12] > 0.5f)
        drawDpadDir(0f, arm, buttons[13] > 0.5f)
        drawDpadDir(-arm, 0f, buttons[14] > 0.5f)
        drawDpadDir(arm, 0f, buttons[15] > 0.5f)

        // Center buttons: Back (B8), Home (B16), Start (B9)
        val smallR = h * 0.036f
        fun drawSmallBtn(center: Offset, pressed: Boolean) {
            drawCircle(color = if (pressed) activeColor else inactiveFill, radius = smallR, center = center)
            drawCircle(color = outline, radius = smallR, center = center, style = Stroke(2f))
        }
        drawSmallBtn(Offset(cx - w * 0.075f, h * 0.51f), buttons[8] > 0.5f)
        drawSmallBtn(Offset(cx, h * 0.43f), buttons[16] > 0.5f)
        drawSmallBtn(Offset(cx + w * 0.075f, h * 0.51f), buttons[9] > 0.5f)

        // Face buttons (upper right): A(B0 bottom), B(B1 right), X(B2 left), Y(B3 top)
        val fCenter = Offset(cx + w * 0.24f, h * 0.49f)
        val fSpread = h * 0.088f
        val fRadius = h * 0.045f
        fun drawFaceBtn(dx: Float, dy: Float, pressed: Boolean) {
            val c = Offset(fCenter.x + dx, fCenter.y + dy)
            drawCircle(color = if (pressed) activeColor else inactiveFill, radius = fRadius, center = c)
            drawCircle(color = outline, radius = fRadius, center = c, style = Stroke(2f))
        }
        drawFaceBtn(0f, fSpread, buttons[0] > 0.5f)    // A (bottom)
        drawFaceBtn(fSpread, 0f, buttons[1] > 0.5f)    // B (right)
        drawFaceBtn(-fSpread, 0f, buttons[2] > 0.5f)   // X (left)
        drawFaceBtn(0f, -fSpread, buttons[3] > 0.5f)   // Y (top)

        // Right stick (lower right)
        val rStickCenter = Offset(cx + w * 0.13f, h * 0.67f)
        drawCircle(color = if (buttons[11] > 0.5f) activeColor.copy(alpha = 0.25f) else inactiveFill, radius = stickR, center = rStickCenter)
        drawCircle(color = outline, radius = stickR, center = rStickCenter, style = Stroke(2.5f))
        drawCircle(
            color = if (buttons[11] > 0.5f) activeColor else outline,
            radius = stickR * 0.48f,
            center = Offset(rStickCenter.x + axes[2] * stickR * 0.55f, rStickCenter.y + axes[3] * stickR * 0.55f),
        )
    }
}

@Composable
private fun StickPlot(
    label: String,
    x: Float,
    y: Float,
    pressed: Boolean,
    trail: List<StickPoint>,
    showCircularity: Boolean,
    modifier: Modifier = Modifier,
) {
    val outline = MaterialTheme.colorScheme.onSurfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary
    val trailColor = MaterialTheme.colorScheme.tertiary

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Canvas(modifier = modifier.aspectRatio(1f).padding(6.dp)) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)

            drawCircle(color = outline.copy(alpha = 0.45f), radius = r, center = c, style = Stroke(2f))
            drawLine(outline.copy(alpha = 0.35f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.5f)
            drawLine(outline.copy(alpha = 0.35f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 1.5f)

            if (showCircularity && trail.isNotEmpty()) {
                trail.forEach { pt ->
                    drawCircle(
                        color = trailColor.copy(alpha = 0.65f),
                        radius = 3f,
                        center = Offset(c.x + pt.x * r, c.y + pt.y * r),
                    )
                }
            }

            drawCircle(
                color = if (pressed) activeColor else outline,
                radius = if (pressed) 8f else 6f,
                center = Offset(c.x + x * r, c.y + y * r),
            )
        }
        if (showCircularity && trail.size >= 10) {
            val avgErr = trail.map { abs(hypot(it.x.toDouble(), it.y.toDouble()) - 1.0) }.average() * 100.0
            Text(
                String.format(Locale.US, "Avg err: %.1f%%", avgErr),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
