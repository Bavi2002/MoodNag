package com.moodnag.app.ui.mascot

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MascotCanvas(
    mood: MascotMood,
    theme: AppTheme,
    persona: Persona,
    modifier: Modifier = Modifier,
    equippedAura: MascotAura = MascotAura.NONE
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mascot_motion")
    val floatPhase by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mood == MascotMood.OVERDUE) 220 else if (mood == MascotMood.URGENT) 380 else 1700,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_phase"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mood == MascotMood.OVERDUE || mood == MascotMood.URGENT) 360 else 1400,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    val palette = MascotPaletteResolver.resolve(theme, mood, persona)

    Canvas(modifier = modifier) {
        val dim = minOf(size.width, size.height)
        val cx = size.width * 0.5f
        val cy = size.height * 0.54f
        val strokeWidth = dim * 0.032f * palette.outlineStrokeFactor
        val outlineStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val jitterX = when (mood) {
            MascotMood.OVERDUE -> floatPhase * dim * 0.025f
            MascotMood.URGENT -> floatPhase * dim * 0.013f
            else -> 0f
        }
        val bobY = if (mood == MascotMood.OVERDUE) {
            -kotlin.math.abs(floatPhase) * dim * 0.02f
        } else {
            floatPhase * dim * 0.022f
        }

        drawCircle(
            color = palette.auraColor.copy(alpha = if (mood == MascotMood.OVERDUE) 0.28f else 0.16f),
            radius = dim * 0.43f * pulse,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = palette.auraColor.copy(alpha = 0.12f),
            radius = dim * 0.35f,
            center = Offset(cx, cy)
        )

        translate(left = jitterX, top = bobY) {
            drawComposeAuraParticles(cx, cy, dim, mood, persona, palette, pulse)
            drawCharacterSilhouette(cx, cy, dim, mood, persona, palette, outlineStroke)
            drawCharacterFace(cx, cy, dim, mood, persona, palette)
            drawEquippedAccessoryCompose(cx, cy, dim, persona, palette, strokeWidth, equippedAura)
        }
    }
}

private fun DrawScope.drawEquippedAccessoryCompose(
    cx: Float,
    cy: Float,
    dim: Float,
    persona: Persona,
    palette: MascotPalette,
    strokeWidth: Float,
    accessory: MascotAura
) {
    when (accessory) {
        MascotAura.NONE -> Unit
        MascotAura.SHADES -> {
            val eyeY = if (persona == Persona.ANGRY_COACH) cy - dim * 0.030f else cy - dim * 0.042f
            val lensW = dim * 0.155f
            val lensH = dim * 0.105f
            val leftLens = Offset(cx - dim * 0.105f - lensW * 0.5f, eyeY - lensH * 0.48f)
            val rightLens = Offset(cx + dim * 0.105f - lensW * 0.5f, eyeY - lensH * 0.48f)
            val lensColor = Color(0xFF111827)
            val frameColor = Color(0xFFFACC15)

            // Temple stems
            drawLine(
                color = frameColor,
                start = Offset(cx - dim * 0.27f, eyeY - dim * 0.02f),
                end = Offset(leftLens.x + dim * 0.01f, eyeY - dim * 0.01f),
                strokeWidth = strokeWidth * 1.0f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = frameColor,
                start = Offset(rightLens.x + lensW - dim * 0.01f, eyeY - dim * 0.01f),
                end = Offset(cx + dim * 0.27f, eyeY - dim * 0.02f),
                strokeWidth = strokeWidth * 1.0f,
                cap = StrokeCap.Round
            )
            // Nose bridge
            drawLine(
                color = frameColor,
                start = Offset(leftLens.x + lensW * 0.9f, eyeY - dim * 0.01f),
                end = Offset(rightLens.x + lensW * 0.1f, eyeY - dim * 0.01f),
                strokeWidth = strokeWidth * 1.05f,
                cap = StrokeCap.Round
            )
            // Dark tinted lenses + gold frame + white shine streak
            for (pos in listOf(leftLens, rightLens)) {
                drawRoundRect(
                    color = lensColor,
                    topLeft = pos,
                    size = Size(lensW, lensH),
                    cornerRadius = CornerRadius(dim * 0.035f, dim * 0.035f)
                )
                drawRoundRect(
                    color = frameColor,
                    topLeft = pos,
                    size = Size(lensW, lensH),
                    cornerRadius = CornerRadius(dim * 0.035f, dim * 0.035f),
                    style = Stroke(width = strokeWidth * 0.72f)
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.75f),
                    start = Offset(pos.x + lensW * 0.22f, pos.y + lensH * 0.22f),
                    end = Offset(pos.x + lensW * 0.45f, pos.y + lensH * 0.72f),
                    strokeWidth = strokeWidth * 0.55f,
                    cap = StrokeCap.Round
                )
            }
        }
        MascotAura.HEADPHONES -> {
            val bandColor = Color(0xFFEF4444)
            val cushionColor = Color(0xFF1F2937)
            val bandStroke = Stroke(width = dim * 0.048f, cap = StrokeCap.Round)
            drawArc(
                color = palette.outlineColor,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - dim * 0.305f, cy - dim * 0.34f),
                size = Size(dim * 0.61f, dim * 0.48f),
                style = Stroke(width = dim * 0.068f, cap = StrokeCap.Round)
            )
            drawArc(
                color = bandColor,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - dim * 0.305f, cy - dim * 0.34f),
                size = Size(dim * 0.61f, dim * 0.48f),
                style = bandStroke
            )
            val cupW = dim * 0.095f
            val cupH = dim * 0.20f
            val leftCup = Offset(cx - dim * 0.335f, cy - dim * 0.11f)
            val rightCup = Offset(cx + dim * 0.24f, cy - dim * 0.11f)
            for (cup in listOf(leftCup, rightCup)) {
                drawRoundRect(cushionColor, topLeft = cup, size = Size(cupW, cupH), cornerRadius = CornerRadius(dim * 0.04f))
                drawRoundRect(bandColor, topLeft = Offset(cup.x + cupW * 0.18f, cup.y + cupH * 0.22f), size = Size(cupW * 0.64f, cupH * 0.56f), cornerRadius = CornerRadius(dim * 0.025f))
                drawRoundRect(palette.outlineColor, topLeft = cup, size = Size(cupW, cupH), cornerRadius = CornerRadius(dim * 0.04f), style = Stroke(width = strokeWidth * 0.65f))
            }
        }
        MascotAura.CROWN -> {
            val topY = cy - dim * 0.28f
            val crown = Path().apply {
                moveTo(cx - dim * 0.12f, topY)
                lineTo(cx - dim * 0.15f, topY - dim * 0.135f)
                lineTo(cx - dim * 0.055f, topY - dim * 0.06f)
                lineTo(cx, topY - dim * 0.17f)
                lineTo(cx + dim * 0.055f, topY - dim * 0.06f)
                lineTo(cx + dim * 0.15f, topY - dim * 0.135f)
                lineTo(cx + dim * 0.12f, topY)
                close()
            }
            drawPath(crown, Color(0xFFFACC15))
            drawPath(crown, palette.outlineColor, style = Stroke(width = strokeWidth * 0.68f, join = StrokeJoin.Round))
            // Center ruby gem
            drawCircle(Color(0xFFEF4444), radius = dim * 0.022f, center = Offset(cx, topY - dim * 0.045f))
            drawCircle(Color(0xFF38BDF8), radius = dim * 0.016f, center = Offset(cx - dim * 0.075f, topY - dim * 0.035f))
            drawCircle(Color(0xFF38BDF8), radius = dim * 0.016f, center = Offset(cx + dim * 0.075f, topY - dim * 0.035f))
        }
    }
}

private fun DrawScope.drawCharacterSilhouette(
    cx: Float,
    cy: Float,
    dim: Float,
    mood: MascotMood,
    persona: Persona,
    palette: MascotPalette,
    outlineStroke: Stroke
) {
    when (persona) {
        Persona.ANGRY_COACH -> {
            val leftHorn = Path().apply {
                moveTo(cx - dim * 0.16f, cy - dim * 0.19f)
                quadraticTo(cx - dim * 0.34f, cy - dim * 0.24f, cx - dim * 0.26f, cy - dim * 0.42f)
                quadraticTo(cx - dim * 0.17f, cy - dim * 0.31f, cx - dim * 0.09f, cy - dim * 0.22f)
                close()
            }
            val rightHorn = Path().apply {
                moveTo(cx + dim * 0.16f, cy - dim * 0.19f)
                quadraticTo(cx + dim * 0.34f, cy - dim * 0.24f, cx + dim * 0.26f, cy - dim * 0.42f)
                quadraticTo(cx + dim * 0.17f, cy - dim * 0.31f, cx + dim * 0.09f, cy - dim * 0.22f)
                close()
            }
            drawPath(leftHorn, palette.characterDetail)
            drawPath(leftHorn, palette.outlineColor, style = outlineStroke)
            drawPath(rightHorn, palette.characterDetail)
            drawPath(rightHorn, palette.outlineColor, style = outlineStroke)

            val topLeft = Offset(cx - dim * 0.27f, cy - dim * 0.22f)
            val bodySize = Size(dim * 0.54f, dim * 0.48f)
            val radius = CornerRadius(dim * 0.13f, dim * 0.13f)
            drawRoundRect(palette.bodyFill, topLeft = topLeft, size = bodySize, cornerRadius = radius)
            drawRoundRect(
                palette.bellyFill,
                topLeft = Offset(cx - dim * 0.17f, cy + dim * 0.04f),
                size = Size(dim * 0.34f, dim * 0.19f),
                cornerRadius = CornerRadius(dim * 0.08f, dim * 0.08f)
            )
            drawRoundRect(palette.outlineColor, topLeft = topLeft, size = bodySize, cornerRadius = radius, style = outlineStroke)

            drawRoundRect(
                color = palette.characterDetail,
                topLeft = Offset(cx - dim * 0.265f, cy - dim * 0.175f),
                size = Size(dim * 0.53f, dim * 0.072f),
                cornerRadius = CornerRadius(dim * 0.03f, dim * 0.03f)
            )
            drawRoundRect(
                color = palette.outlineColor,
                topLeft = Offset(cx - dim * 0.265f, cy - dim * 0.175f),
                size = Size(dim * 0.53f, dim * 0.072f),
                cornerRadius = CornerRadius(dim * 0.03f, dim * 0.03f),
                style = Stroke(width = outlineStroke.width * 0.7f)
            )
            drawCircle(Color.White, radius = dim * 0.028f, center = Offset(cx, cy - dim * 0.139f))
        }

        Persona.GUILT_BESTIE -> {
            val droopAngle = when (mood) {
                MascotMood.HAPPY -> 16f
                MascotMood.UPCOMING -> 24f
                MascotMood.CLOSING_IN -> 34f
                MascotMood.URGENT -> 46f
                MascotMood.OVERDUE -> 58f
            }
            rotate(degrees = -droopAngle, pivot = Offset(cx - dim * 0.17f, cy - dim * 0.17f)) {
                val earTopLeft = Offset(cx - dim * 0.29f, cy - dim * 0.22f)
                val earSize = Size(dim * 0.13f, dim * 0.30f)
                drawOval(palette.bodyFill, topLeft = earTopLeft, size = earSize)
                drawOval(palette.characterDetail.copy(alpha = 0.45f), topLeft = Offset(cx - dim * 0.26f, cy - dim * 0.16f), size = Size(dim * 0.07f, dim * 0.20f))
                drawOval(palette.outlineColor, topLeft = earTopLeft, size = earSize, style = outlineStroke)
            }
            rotate(degrees = droopAngle, pivot = Offset(cx + dim * 0.17f, cy - dim * 0.17f)) {
                val earTopLeft = Offset(cx + dim * 0.16f, cy - dim * 0.22f)
                val earSize = Size(dim * 0.13f, dim * 0.30f)
                drawOval(palette.bodyFill, topLeft = earTopLeft, size = earSize)
                drawOval(palette.characterDetail.copy(alpha = 0.45f), topLeft = Offset(cx + dim * 0.19f, cy - dim * 0.16f), size = Size(dim * 0.07f, dim * 0.20f))
                drawOval(palette.outlineColor, topLeft = earTopLeft, size = earSize, style = outlineStroke)
            }

            val bodyPath = Path().apply {
                moveTo(cx, cy - dim * 0.26f)
                cubicTo(cx + dim * 0.22f, cy - dim * 0.25f, cx + dim * 0.27f, cy - dim * 0.02f, cx + dim * 0.24f, cy + dim * 0.15f)
                cubicTo(cx + dim * 0.21f, cy + dim * 0.27f, cx - dim * 0.21f, cy + dim * 0.27f, cx - dim * 0.24f, cy + dim * 0.15f)
                cubicTo(cx - dim * 0.27f, cy - dim * 0.02f, cx - dim * 0.22f, cy - dim * 0.25f, cx, cy - dim * 0.26f)
                close()
            }
            drawPath(bodyPath, palette.bodyFill)
            drawOval(palette.bellyFill, topLeft = Offset(cx - dim * 0.14f, cy + dim * 0.05f), size = Size(dim * 0.28f, dim * 0.17f))
            val hx = cx
            val hy = cy + dim * 0.135f
            val hs = dim * 0.038f
            val heart = Path().apply {
                moveTo(hx, hy + hs * 0.9f)
                cubicTo(hx - hs * 1.4f, hy, hx - hs * 0.9f, hy - hs * 1.1f, hx, hy - hs * 0.3f)
                cubicTo(hx + hs * 0.9f, hy - hs * 1.1f, hx + hs * 1.4f, hy, hx, hy + hs * 0.9f)
                close()
            }
            drawPath(heart, palette.characterDetail)
            drawPath(bodyPath, palette.outlineColor, style = outlineStroke)
        }

        Persona.CHAOTIC_RIVAL -> {
            val tail = Path().apply {
                moveTo(cx + dim * 0.20f, cy + dim * 0.14f)
                cubicTo(cx + dim * 0.38f, cy + dim * 0.17f, cx + dim * 0.42f, cy - dim * 0.06f, cx + dim * 0.30f, cy - dim * 0.12f)
                lineTo(cx + dim * 0.37f, cy - dim * 0.16f)
            }
            drawPath(tail, palette.outlineColor, style = Stroke(width = outlineStroke.width * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))

            val catPath = Path().apply {
                moveTo(cx - dim * 0.19f, cy - dim * 0.14f)
                lineTo(cx - dim * 0.28f, cy - dim * 0.39f)
                lineTo(cx - dim * 0.06f, cy - dim * 0.23f)
                quadraticTo(cx, cy - dim * 0.25f, cx + dim * 0.06f, cy - dim * 0.23f)
                lineTo(cx + dim * 0.28f, cy - dim * 0.39f)
                lineTo(cx + dim * 0.19f, cy - dim * 0.14f)
                cubicTo(cx + dim * 0.28f, cy, cx + dim * 0.25f, cy + dim * 0.24f, cx, cy + dim * 0.26f)
                cubicTo(cx - dim * 0.25f, cy + dim * 0.24f, cx - dim * 0.28f, cy, cx - dim * 0.19f, cy - dim * 0.14f)
                close()
            }
            drawPath(catPath, palette.bodyFill)
            drawOval(palette.bellyFill, topLeft = Offset(cx - dim * 0.14f, cy + dim * 0.05f), size = Size(dim * 0.28f, dim * 0.17f))

            val leftInner = Path().apply {
                moveTo(cx - dim * 0.17f, cy - dim * 0.18f)
                lineTo(cx - dim * 0.23f, cy - dim * 0.31f)
                lineTo(cx - dim * 0.10f, cy - dim * 0.22f)
                close()
            }
            val rightInner = Path().apply {
                moveTo(cx + dim * 0.17f, cy - dim * 0.18f)
                lineTo(cx + dim * 0.23f, cy - dim * 0.31f)
                lineTo(cx + dim * 0.10f, cy - dim * 0.22f)
                close()
            }
            drawPath(leftInner, palette.characterDetail)
            drawPath(rightInner, palette.characterDetail)
            drawPath(catPath, palette.outlineColor, style = outlineStroke)
        }

        Persona.SOFT_AESTHETIC -> {
            val wilt = if (mood == MascotMood.URGENT || mood == MascotMood.OVERDUE) dim * 0.05f else 0f
            val stem = Path().apply {
                moveTo(cx, cy - dim * 0.24f)
                quadraticTo(cx + dim * 0.01f, cy - dim * 0.33f + wilt, cx + dim * 0.02f, cy - dim * 0.34f + wilt)
            }
            drawPath(stem, palette.outlineColor, style = Stroke(width = outlineStroke.width * 0.85f, cap = StrokeCap.Round))
            val leafLeft = Path().apply {
                moveTo(cx, cy - dim * 0.30f + wilt)
                quadraticTo(cx - dim * 0.12f, cy - dim * 0.36f + wilt, cx - dim * 0.11f, cy - dim * 0.27f + wilt)
                close()
            }
            val leafRight = Path().apply {
                moveTo(cx + dim * 0.02f, cy - dim * 0.30f + wilt)
                quadraticTo(cx + dim * 0.14f, cy - dim * 0.36f + wilt, cx + dim * 0.13f, cy - dim * 0.27f + wilt)
                close()
            }
            drawPath(leafLeft, palette.characterDetail)
            drawPath(leafRight, palette.characterDetail)
            drawPath(leafLeft, palette.outlineColor, style = Stroke(width = outlineStroke.width * 0.6f))
            drawPath(leafRight, palette.outlineColor, style = Stroke(width = outlineStroke.width * 0.6f))

            val flowerCenter = Offset(cx + dim * 0.01f, cy - dim * 0.355f + wilt)
            val petalR = dim * 0.036f
            for (i in 0 until 5) {
                val angle = i * (2 * PI / 5.0) - PI / 2.0
                val px = flowerCenter.x + (cos(angle) * petalR * 0.95f).toFloat()
                val py = flowerCenter.y + (sin(angle) * petalR * 0.95f).toFloat()
                drawCircle(palette.cheekColor, radius = petalR, center = Offset(px, py))
            }
            drawCircle(Color(0xFFFFE066), radius = petalR * 0.6f, center = flowerCenter)

            val pawSize = Size(dim * 0.105f, dim * 0.125f)
            drawOval(palette.bodyFill, topLeft = Offset(cx - dim * 0.31f, cy + dim * 0.06f), size = pawSize)
            drawOval(palette.outlineColor, topLeft = Offset(cx - dim * 0.31f, cy + dim * 0.06f), size = pawSize, style = outlineStroke)
            drawOval(palette.bodyFill, topLeft = Offset(cx + dim * 0.205f, cy + dim * 0.06f), size = pawSize)
            drawOval(palette.outlineColor, topLeft = Offset(cx + dim * 0.205f, cy + dim * 0.06f), size = pawSize, style = outlineStroke)

            val mochiSize = Size(dim * 0.54f, dim * 0.49f)
            val mochiTopLeft = Offset(cx - dim * 0.27f, cy - dim * 0.24f)
            drawOval(palette.bodyFill, topLeft = mochiTopLeft, size = mochiSize)
            drawOval(palette.bellyFill, topLeft = Offset(cx - dim * 0.16f, cy + dim * 0.02f), size = Size(dim * 0.32f, dim * 0.19f))
            drawOval(palette.bodyHighlight, topLeft = Offset(cx - dim * 0.12f, cy - dim * 0.20f), size = Size(dim * 0.15f, dim * 0.07f))
            drawOval(palette.outlineColor, topLeft = mochiTopLeft, size = mochiSize, style = outlineStroke)
        }

        Persona.FOCUS_BOT -> {
            // Antenna stem + glowing orb
            drawLine(
                color = palette.outlineColor,
                start = Offset(cx, cy - dim * 0.24f),
                end = Offset(cx, cy - dim * 0.36f),
                strokeWidth = outlineStroke.width,
                cap = StrokeCap.Round
            )
            drawCircle(palette.characterDetail, radius = dim * 0.048f, center = Offset(cx, cy - dim * 0.37f))
            drawCircle(palette.outlineColor, radius = dim * 0.048f, center = Offset(cx, cy - dim * 0.37f), style = Stroke(width = outlineStroke.width * 0.7f))

            // Side ear nodes
            drawRoundRect(palette.characterDetail, topLeft = Offset(cx - dim * 0.33f, cy - dim * 0.07f), size = Size(dim * 0.07f, dim * 0.14f), cornerRadius = CornerRadius(dim * 0.03f))
            drawRoundRect(palette.characterDetail, topLeft = Offset(cx + dim * 0.26f, cy - dim * 0.07f), size = Size(dim * 0.07f, dim * 0.14f), cornerRadius = CornerRadius(dim * 0.03f))

            // Chassis
            val botLeft = Offset(cx - dim * 0.27f, cy - dim * 0.24f)
            val botSize = Size(dim * 0.54f, dim * 0.49f)
            val corner = CornerRadius(dim * 0.14f, dim * 0.14f)
            drawRoundRect(palette.bodyFill, topLeft = botLeft, size = botSize, cornerRadius = corner)
            // Face screen visor plate
            drawRoundRect(
                palette.bellyFill,
                topLeft = Offset(cx - dim * 0.21f, cy - dim * 0.15f),
                size = Size(dim * 0.42f, dim * 0.29f),
                cornerRadius = CornerRadius(dim * 0.09f)
            )
            drawRoundRect(
                palette.outlineColor,
                topLeft = Offset(cx - dim * 0.21f, cy - dim * 0.15f),
                size = Size(dim * 0.42f, dim * 0.29f),
                cornerRadius = CornerRadius(dim * 0.09f),
                style = Stroke(width = outlineStroke.width * 0.65f)
            )
            drawRoundRect(palette.outlineColor, topLeft = botLeft, size = botSize, cornerRadius = corner, style = outlineStroke)
        }

        Persona.SAGE_OWL -> {
            // Feathered ear tufts
            val leftTuft = Path().apply {
                moveTo(cx - dim * 0.14f, cy - dim * 0.21f)
                lineTo(cx - dim * 0.28f, cy - dim * 0.36f)
                lineTo(cx - dim * 0.07f, cy - dim * 0.24f)
                close()
            }
            val rightTuft = Path().apply {
                moveTo(cx + dim * 0.14f, cy - dim * 0.21f)
                lineTo(cx + dim * 0.28f, cy - dim * 0.36f)
                lineTo(cx + dim * 0.07f, cy - dim * 0.24f)
                close()
            }
            drawPath(leftTuft, palette.characterDetail)
            drawPath(rightTuft, palette.characterDetail)
            drawPath(leftTuft, palette.outlineColor, style = outlineStroke)
            drawPath(rightTuft, palette.outlineColor, style = outlineStroke)

            // Small folded wings on sides
            drawOval(palette.characterDetail, topLeft = Offset(cx - dim * 0.31f, cy - dim * 0.04f), size = Size(dim * 0.09f, dim * 0.21f))
            drawOval(palette.characterDetail, topLeft = Offset(cx + dim * 0.22f, cy - dim * 0.04f), size = Size(dim * 0.09f, dim * 0.21f))

            val owlTopLeft = Offset(cx - dim * 0.26f, cy - dim * 0.24f)
            val owlSize = Size(dim * 0.52f, dim * 0.50f)
            drawOval(palette.bodyFill, topLeft = owlTopLeft, size = owlSize)
            drawOval(palette.bellyFill, topLeft = Offset(cx - dim * 0.17f, cy + dim * 0.02f), size = Size(dim * 0.34f, dim * 0.20f))
            drawOval(palette.outlineColor, topLeft = owlTopLeft, size = owlSize, style = outlineStroke)
        }
    }
}

private fun DrawScope.drawCharacterFace(
    cx: Float,
    cy: Float,
    dim: Float,
    mood: MascotMood,
    persona: Persona,
    palette: MascotPalette
) {
    val cheekY = cy + dim * 0.03f
    val cheekAlpha = if (mood == MascotMood.OVERDUE || mood == MascotMood.URGENT) 0.74f else 0.55f
    drawOval(palette.cheekColor.copy(alpha = cheekAlpha), Offset(cx - dim * 0.20f, cheekY - dim * 0.022f), Size(dim * 0.085f, dim * 0.045f))
    drawOval(palette.cheekColor.copy(alpha = cheekAlpha), Offset(cx + dim * 0.115f, cheekY - dim * 0.022f), Size(dim * 0.085f, dim * 0.045f))

    val eyeY = if (persona == Persona.ANGRY_COACH) cy - dim * 0.030f else cy - dim * 0.042f
    val eyeSpacing = dim * 0.105f
    val eyeRadius = if (persona == Persona.GUILT_BESTIE) dim * 0.064f else dim * 0.056f
    val browWidth = dim * 0.028f
    val browStroke = Stroke(width = browWidth, cap = StrokeCap.Round)
    val leftX = cx - eyeSpacing
    val rightX = cx + eyeSpacing

    when (mood) {
        MascotMood.HAPPY -> {
            when (persona) {
                Persona.ANGRY_COACH -> {
                    for (ex in listOf(leftX, rightX)) {
                        drawCircle(palette.eyeWhite, radius = eyeRadius * 0.9f, center = Offset(ex, eyeY))
                        drawCircle(palette.outlineColor, radius = eyeRadius * 0.9f, center = Offset(ex, eyeY), style = browStroke)
                        drawCircle(palette.pupilColor, radius = eyeRadius * 0.48f, center = Offset(ex, eyeY))
                    }
                    drawLine(palette.outlineColor, Offset(leftX - eyeRadius, eyeY - eyeRadius * 1.25f), Offset(leftX + eyeRadius * 0.8f, eyeY - eyeRadius * 0.85f), browWidth, StrokeCap.Round)
                    drawLine(palette.outlineColor, Offset(rightX - eyeRadius * 0.8f, eyeY - eyeRadius * 0.85f), Offset(rightX + eyeRadius, eyeY - eyeRadius * 1.25f), browWidth, StrokeCap.Round)
                }
                Persona.CHAOTIC_RIVAL -> {
                    drawArc(
                        color = palette.outlineColor,
                        startAngle = 195f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(leftX - eyeRadius, eyeY - eyeRadius * 0.6f),
                        size = Size(eyeRadius * 2f, eyeRadius * 1.5f),
                        style = Stroke(width = dim * 0.032f, cap = StrokeCap.Round)
                    )
                    drawCircle(palette.eyeWhite, radius = eyeRadius, center = Offset(rightX, eyeY))
                    drawCircle(palette.outlineColor, radius = eyeRadius, center = Offset(rightX, eyeY), style = browStroke)
                    drawCircle(palette.pupilColor, radius = eyeRadius * 0.52f, center = Offset(rightX, eyeY))
                    drawCircle(Color.White, radius = eyeRadius * 0.22f, center = Offset(rightX - eyeRadius * 0.2f, eyeY - eyeRadius * 0.2f))
                }
                Persona.GUILT_BESTIE -> {
                    for (ex in listOf(leftX, rightX)) {
                        drawCircle(palette.eyeWhite, radius = eyeRadius, center = Offset(ex, eyeY))
                        drawCircle(palette.outlineColor, radius = eyeRadius, center = Offset(ex, eyeY), style = browStroke)
                        drawCircle(palette.pupilColor, radius = eyeRadius * 0.58f, center = Offset(ex, eyeY))
                        drawCircle(Color.White, radius = eyeRadius * 0.28f, center = Offset(ex - eyeRadius * 0.2f, eyeY - eyeRadius * 0.2f))
                        drawCircle(Color.White, radius = eyeRadius * 0.14f, center = Offset(ex + eyeRadius * 0.18f, eyeY + eyeRadius * 0.18f))
                    }
                }
                Persona.SOFT_AESTHETIC -> {
                    for (ex in listOf(leftX, rightX)) {
                        drawArc(
                            color = palette.outlineColor,
                            startAngle = 195f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(ex - eyeRadius, eyeY - eyeRadius * 0.6f),
                            size = Size(eyeRadius * 2f, eyeRadius * 1.5f),
                            style = Stroke(width = dim * 0.032f, cap = StrokeCap.Round)
                        )
                    }
                }
                Persona.FOCUS_BOT -> {
                    for (ex in listOf(leftX, rightX)) {
                        drawRoundRect(
                            palette.characterDetail,
                            topLeft = Offset(ex - eyeRadius * 0.9f, eyeY - eyeRadius * 0.65f),
                            size = Size(eyeRadius * 1.8f, eyeRadius * 1.3f),
                            cornerRadius = CornerRadius(dim * 0.025f)
                        )
                        drawCircle(Color.White, radius = eyeRadius * 0.28f, center = Offset(ex - eyeRadius * 0.2f, eyeY - eyeRadius * 0.15f))
                    }
                }
                Persona.SAGE_OWL -> {
                    for (ex in listOf(leftX, rightX)) {
                        drawCircle(palette.eyeWhite, radius = eyeRadius * 1.05f, center = Offset(ex, eyeY))
                        drawCircle(palette.outlineColor, radius = eyeRadius * 1.05f, center = Offset(ex, eyeY), style = browStroke)
                        drawCircle(palette.pupilColor, radius = eyeRadius * 0.5f, center = Offset(ex, eyeY))
                        drawCircle(Color.White, radius = eyeRadius * 0.22f, center = Offset(ex - eyeRadius * 0.2f, eyeY - eyeRadius * 0.2f))
                    }
                }
            }
        }
        MascotMood.UPCOMING -> {
            for (ex in listOf(leftX, rightX)) {
                drawCircle(palette.eyeWhite, radius = eyeRadius, center = Offset(ex, eyeY))
                drawCircle(palette.outlineColor, radius = eyeRadius, center = Offset(ex, eyeY), style = browStroke)
                drawCircle(palette.pupilColor, radius = eyeRadius * 0.52f, center = Offset(ex, eyeY))
                drawCircle(Color.White, radius = eyeRadius * 0.22f, center = Offset(ex - eyeRadius * 0.2f, eyeY - eyeRadius * 0.2f))
            }
            drawLine(palette.outlineColor, Offset(leftX - eyeRadius, eyeY - eyeRadius * 1.45f), Offset(leftX + eyeRadius * 0.6f, eyeY - eyeRadius * 1.65f), browWidth, StrokeCap.Round)
            drawLine(palette.outlineColor, Offset(rightX - eyeRadius * 0.6f, eyeY - eyeRadius * 1.65f), Offset(rightX + eyeRadius, eyeY - eyeRadius * 1.45f), browWidth, StrokeCap.Round)
        }
        MascotMood.CLOSING_IN -> {
            for (ex in listOf(leftX, rightX)) {
                val topLeft = Offset(ex - eyeRadius, eyeY - eyeRadius * 0.66f)
                val ovalSize = Size(eyeRadius * 2f, eyeRadius * 1.36f)
                drawOval(palette.eyeWhite, topLeft = topLeft, size = ovalSize)
                drawOval(palette.outlineColor, topLeft = topLeft, size = ovalSize, style = browStroke)
                drawCircle(palette.pupilColor, radius = eyeRadius * 0.42f, center = Offset(ex + eyeRadius * 0.30f, eyeY))
            }
            drawLine(palette.outlineColor, Offset(leftX - eyeRadius, eyeY - eyeRadius * 1.2f), Offset(leftX + eyeRadius * 0.8f, eyeY - eyeRadius * 0.95f), browWidth, StrokeCap.Round)
            drawLine(palette.outlineColor, Offset(rightX - eyeRadius * 0.8f, eyeY - eyeRadius * 0.95f), Offset(rightX + eyeRadius, eyeY - eyeRadius * 1.2f), browWidth, StrokeCap.Round)
        }
        MascotMood.URGENT -> {
            val r = eyeRadius * 0.96f
            for (ex in listOf(leftX, rightX)) {
                drawCircle(palette.eyeWhite, radius = r, center = Offset(ex, eyeY))
                drawCircle(palette.outlineColor, radius = r, center = Offset(ex, eyeY), style = browStroke)
                drawCircle(palette.pupilColor, radius = eyeRadius * 0.42f, center = Offset(ex, eyeY))
            }
            drawLine(palette.outlineColor, Offset(leftX - eyeRadius, eyeY - eyeRadius * 1.45f), Offset(leftX + eyeRadius * 0.9f, eyeY - eyeRadius * 0.72f), browWidth * 1.15f, StrokeCap.Round)
            drawLine(palette.outlineColor, Offset(rightX - eyeRadius * 0.9f, eyeY - eyeRadius * 0.72f), Offset(rightX + eyeRadius, eyeY - eyeRadius * 1.45f), browWidth * 1.15f, StrokeCap.Round)
        }
        MascotMood.OVERDUE -> {
            val bigR = eyeRadius * 1.08f
            val irisStroke = Stroke(width = dim * 0.015f)
            for (ex in listOf(leftX, rightX)) {
                drawCircle(palette.eyeWhite, radius = bigR, center = Offset(ex, eyeY))
                drawCircle(palette.outlineColor, radius = bigR, center = Offset(ex, eyeY), style = browStroke)
                drawCircle(palette.accentEffect, radius = bigR * 0.56f, center = Offset(ex, eyeY), style = irisStroke)
                drawCircle(palette.pupilColor, radius = bigR * 0.28f, center = Offset(ex, eyeY))
            }
            if (persona == Persona.GUILT_BESTIE || persona == Persona.SOFT_AESTHETIC) {
                drawOval(Color(0xFF60A5FA), topLeft = Offset(leftX - bigR * 0.5f, eyeY + bigR * 0.85f), size = Size(bigR * 0.48f, bigR * 0.72f))
                drawOval(Color(0xFF60A5FA), topLeft = Offset(rightX + bigR * 0.05f, eyeY + bigR * 0.85f), size = Size(bigR * 0.48f, bigR * 0.72f))
            }
            drawLine(palette.outlineColor, Offset(leftX - bigR, eyeY - bigR * 1.35f), Offset(leftX + bigR * 0.7f, eyeY - bigR * 0.7f), browWidth, StrokeCap.Round)
            drawLine(palette.outlineColor, Offset(rightX - bigR * 0.7f, eyeY - bigR * 0.7f), Offset(rightX + bigR, eyeY - bigR * 1.35f), browWidth, StrokeCap.Round)
        }
    }

    if (persona == Persona.SAGE_OWL) {
        val beak = Path().apply {
            moveTo(cx - dim * 0.042f, cy + dim * 0.025f)
            lineTo(cx + dim * 0.042f, cy + dim * 0.025f)
            lineTo(cx, cy + dim * 0.088f)
            close()
        }
        drawPath(beak, Color(0xFFF97316))
        drawPath(beak, palette.outlineColor, style = Stroke(width = dim * 0.018f, join = StrokeJoin.Round))
    }

    val mouthY = cy + dim * 0.068f
    val mouthWidth = dim * 0.026f
    val mouthStroke = Stroke(width = mouthWidth, cap = StrokeCap.Round)
    val halfW = dim * 0.075f

    if (persona != Persona.SAGE_OWL || mood == MascotMood.OVERDUE) {
        when (mood) {
            MascotMood.HAPPY -> {
                if (persona == Persona.CHAOTIC_RIVAL) {
                    val catSmile = Path().apply {
                        moveTo(cx - halfW, mouthY)
                        quadraticTo(cx - halfW * 0.5f, mouthY + dim * 0.05f, cx, mouthY + dim * 0.005f)
                        quadraticTo(cx + halfW * 0.5f, mouthY + dim * 0.05f, cx + halfW, mouthY)
                    }
                    drawPath(catSmile, color = palette.outlineColor, style = mouthStroke)
                } else if (persona == Persona.ANGRY_COACH) {
                    val grin = Path().apply {
                        moveTo(cx - halfW, mouthY - dim * 0.01f)
                        quadraticTo(cx, mouthY + dim * 0.08f, cx + halfW, mouthY - dim * 0.01f)
                        close()
                    }
                    drawPath(grin, color = Color.White)
                    drawPath(grin, color = palette.outlineColor, style = mouthStroke)
                } else {
                    val path = Path().apply {
                        moveTo(cx - halfW, mouthY - dim * 0.01f)
                        quadraticTo(cx, mouthY + dim * 0.07f, cx + halfW, mouthY - dim * 0.01f)
                    }
                    drawPath(path, color = palette.outlineColor, style = mouthStroke)
                }
            }
            MascotMood.UPCOMING -> {
                val path = Path().apply {
                    moveTo(cx - halfW * 0.8f, mouthY)
                    quadraticTo(cx, mouthY + dim * 0.045f, cx + halfW * 0.8f, mouthY)
                }
                drawPath(path, color = palette.outlineColor, style = mouthStroke)
            }
            MascotMood.CLOSING_IN -> {
                drawLine(
                    color = palette.outlineColor,
                    start = Offset(cx - halfW * 0.85f, mouthY + dim * 0.01f),
                    end = Offset(cx + halfW * 0.85f, mouthY - dim * 0.005f),
                    strokeWidth = mouthWidth,
                    cap = StrokeCap.Round
                )
            }
            MascotMood.URGENT -> {
                val path = Path().apply {
                    moveTo(cx - halfW, mouthY + dim * 0.04f)
                    quadraticTo(cx, mouthY - dim * 0.03f, cx + halfW, mouthY + dim * 0.04f)
                }
                drawPath(path, color = palette.outlineColor, style = mouthStroke)
            }
            MascotMood.OVERDUE -> {
                val screamPath = Path().apply {
                    val mw = halfW * 1.18f
                    val topY = mouthY - dim * 0.015f
                    val botY = mouthY + dim * 0.075f
                    moveTo(cx - mw, mouthY + dim * 0.015f)
                    quadraticTo(cx - mw * 0.5f, topY - dim * 0.025f, cx, mouthY + dim * 0.01f)
                    quadraticTo(cx + mw * 0.5f, topY - dim * 0.025f, cx + mw, mouthY + dim * 0.015f)
                    quadraticTo(cx + mw * 0.9f, botY + dim * 0.02f, cx, botY)
                    quadraticTo(cx - mw * 0.9f, botY + dim * 0.02f, cx - mw, mouthY + dim * 0.015f)
                    close()
                }
                drawPath(screamPath, color = palette.pupilColor)
                drawOval(
                    color = palette.cheekColor,
                    topLeft = Offset(cx - halfW * 0.55f, mouthY + dim * 0.032f),
                    size = Size(halfW * 1.1f, dim * 0.036f)
                )
                drawPath(screamPath, color = palette.outlineColor, style = mouthStroke)
            }
        }
    }
}

private fun DrawScope.drawComposeAuraParticles(
    cx: Float,
    cy: Float,
    dim: Float,
    mood: MascotMood,
    persona: Persona,
    palette: MascotPalette,
    pulse: Float
) {
    val effectStroke = Stroke(width = dim * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (mood) {
        MascotMood.HAPPY -> {
            val dotColor = if (persona == Persona.SOFT_AESTHETIC) palette.cheekColor else palette.accentEffect
            drawComposeSparkle(cx - dim * 0.35f, cy - dim * 0.24f, dim * 0.055f * pulse, dotColor)
            drawComposeSparkle(cx + dim * 0.36f, cy - dim * 0.18f, dim * 0.045f * pulse, dotColor)
            drawComposeSparkle(cx + dim * 0.29f, cy + dim * 0.24f, dim * 0.038f * pulse, dotColor)
        }
        MascotMood.UPCOMING -> {
            for (angleDeg in listOf(-145f, -35f, 15f)) {
                val rad = angleDeg * (PI / 180.0)
                val r1 = dim * 0.36f
                val r2 = dim * 0.43f * pulse
                drawLine(
                    color = palette.accentEffect,
                    start = Offset(cx + (cos(rad) * r1).toFloat(), cy + (sin(rad) * r1).toFloat()),
                    end = Offset(cx + (cos(rad) * r2).toFloat(), cy + (sin(rad) * r2).toFloat()),
                    strokeWidth = dim * 0.024f,
                    cap = StrokeCap.Round
                )
            }
        }
        MascotMood.CLOSING_IN -> {
            drawArc(
                color = palette.accentEffect,
                startAngle = -40f,
                sweepAngle = 200f,
                useCenter = false,
                topLeft = Offset(cx + dim * 0.28f, cy - dim * 0.34f),
                size = Size(dim * 0.10f, dim * 0.13f),
                style = effectStroke
            )
        }
        MascotMood.URGENT -> {
            val puffX = cx + dim * 0.28f
            val puffY = cy - dim * 0.30f
            drawLine(palette.accentEffect, Offset(puffX, puffY), Offset(puffX + dim * 0.06f, puffY - dim * 0.06f), dim * 0.026f, StrokeCap.Round)
            drawLine(palette.accentEffect, Offset(puffX + dim * 0.04f, puffY + dim * 0.05f), Offset(puffX + dim * 0.10f, puffY - dim * 0.01f), dim * 0.026f, StrokeCap.Round)
        }
        MascotMood.OVERDUE -> {
            val boltLeft = Path().apply {
                moveTo(cx - dim * 0.36f, cy - dim * 0.33f)
                lineTo(cx - dim * 0.42f, cy - dim * 0.19f)
                lineTo(cx - dim * 0.35f, cy - dim * 0.19f)
                lineTo(cx - dim * 0.40f, cy - dim * 0.06f)
            }
            val boltRight = Path().apply {
                moveTo(cx + dim * 0.36f, cy - dim * 0.33f)
                lineTo(cx + dim * 0.42f, cy - dim * 0.19f)
                lineTo(cx + dim * 0.35f, cy - dim * 0.19f)
                lineTo(cx + dim * 0.40f, cy - dim * 0.06f)
            }
            drawPath(boltLeft, color = palette.accentEffect, style = effectStroke)
            drawPath(boltRight, color = palette.accentEffect, style = effectStroke)
        }
    }
}

private fun DrawScope.drawComposeSparkle(x: Float, y: Float, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(x, y - r)
        quadraticTo(x, y, x + r, y)
        quadraticTo(x, y, x, y + r)
        quadraticTo(x, y, x - r, y)
        quadraticTo(x, y, x, y - r)
        close()
    }
    drawPath(path, color = color)
}
