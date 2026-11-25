package com.moodnag.app.ui.mascot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.MascotAura
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object MascotBitmapRenderer {

    fun render(
        mood: MascotMood,
        theme: AppTheme,
        persona: Persona,
        equippedAura: MascotAura = MascotAura.NONE,
        widthPx: Int = 220,
        heightPx: Int = 220
    ): Bitmap {
        val bitmap = createBitmap(widthPx, heightPx)
        val canvas = Canvas(bitmap)
        val palette = MascotPaletteResolver.resolve(theme, mood, persona)

        val size = minOf(widthPx, heightPx).toFloat()
        val cx = widthPx * 0.5f
        val cy = heightPx * 0.54f
        val strokeWidth = size * 0.032f * palette.outlineStrokeFactor

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = palette.outlineColor.toArgb()
            this.strokeWidth = strokeWidth
        }

        fillPaint.color = palette.auraColor.copy(alpha = if (mood == MascotMood.OVERDUE) 0.28f else 0.16f).toArgb()
        canvas.drawCircle(cx, cy, size * 0.43f, fillPaint)
        fillPaint.color = palette.auraColor.copy(alpha = 0.12f).toArgb()
        canvas.drawCircle(cx, cy, size * 0.35f, fillPaint)

        drawAuraParticles(canvas, cx, cy, size, mood, persona, palette, fillPaint)
        drawCharacterSilhouette(canvas, cx, cy, size, mood, persona, palette, fillPaint, strokePaint)
        drawCharacterFace(canvas, cx, cy, size, mood, persona, palette, fillPaint, strokePaint)
        drawEquippedAccessoryBitmap(canvas, cx, cy, size, persona, palette, strokeWidth, equippedAura)
        return bitmap
    }

    private fun drawEquippedAccessoryBitmap(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        persona: Persona,
        palette: MascotPalette,
        strokeWidth: Float,
        accessory: MascotAura
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        when (accessory) {
            MascotAura.NONE -> Unit
            MascotAura.SHADES -> {
                val eyeY = if (persona == Persona.ANGRY_COACH) cy - size * 0.030f else cy - size * 0.042f
                val lensW = size * 0.155f
                val lensH = size * 0.105f
                val leftX = cx - size * 0.105f - lensW * 0.5f
                val rightX = cx + size * 0.105f - lensW * 0.5f
                val topY = eyeY - lensH * 0.48f
                val r = size * 0.035f
                val goldColor = 0xFFFACC15.toInt()
                strokePaint.color = goldColor
                strokePaint.strokeWidth = strokeWidth * 1.0f
                canvas.drawLine(cx - size * 0.27f, eyeY - size * 0.02f, leftX + size * 0.01f, eyeY - size * 0.01f, strokePaint)
                canvas.drawLine(rightX + lensW - size * 0.01f, eyeY - size * 0.01f, cx + size * 0.27f, eyeY - size * 0.02f, strokePaint)
                canvas.drawLine(leftX + lensW * 0.9f, eyeY - size * 0.01f, rightX + lensW * 0.1f, eyeY - size * 0.01f, strokePaint)

                for (lx in listOf(leftX, rightX)) {
                    val rect = RectF(lx, topY, lx + lensW, topY + lensH)
                    fillPaint.color = 0xFF111827.toInt()
                    canvas.drawRoundRect(rect, r, r, fillPaint)
                    strokePaint.color = goldColor
                    strokePaint.strokeWidth = strokeWidth * 0.72f
                    canvas.drawRoundRect(rect, r, r, strokePaint)
                    strokePaint.color = 0xBFFFFFFF.toInt()
                    strokePaint.strokeWidth = strokeWidth * 0.55f
                    canvas.drawLine(lx + lensW * 0.22f, topY + lensH * 0.22f, lx + lensW * 0.45f, topY + lensH * 0.72f, strokePaint)
                }
            }
            MascotAura.HEADPHONES -> {
                val bandRect = RectF(cx - size * 0.305f, cy - size * 0.34f, cx + size * 0.305f, cy + size * 0.14f)
                strokePaint.color = palette.outlineColor.toArgb()
                strokePaint.strokeWidth = size * 0.068f
                canvas.drawArc(bandRect, 195f, 150f, false, strokePaint)
                strokePaint.color = 0xFFEF4444.toInt()
                strokePaint.strokeWidth = size * 0.048f
                canvas.drawArc(bandRect, 195f, 150f, false, strokePaint)

                val cupW = size * 0.095f
                val cupH = size * 0.20f
                val cupTop = cy - size * 0.11f
                val outlineOnly = Paint(strokePaint).apply {
                    color = palette.outlineColor.toArgb()
                    setStrokeWidth(strokeWidth * 0.65f)
                }
                for (cxLeft in listOf(cx - size * 0.335f, cx + size * 0.24f)) {
                    val rect = RectF(cxLeft, cupTop, cxLeft + cupW, cupTop + cupH)
                    fillPaint.color = 0xFF1F2937.toInt()
                    canvas.drawRoundRect(rect, size * 0.04f, size * 0.04f, fillPaint)
                    val inner = RectF(cxLeft + cupW * 0.18f, cupTop + cupH * 0.22f, cxLeft + cupW * 0.82f, cupTop + cupH * 0.78f)
                    fillPaint.color = 0xFFEF4444.toInt()
                    canvas.drawRoundRect(inner, size * 0.025f, size * 0.025f, fillPaint)
                    canvas.drawRoundRect(rect, size * 0.04f, size * 0.04f, outlineOnly)
                }
            }
            MascotAura.CROWN -> {
                val topY = cy - size * 0.28f
                val crown = Path().apply {
                    moveTo(cx - size * 0.12f, topY)
                    lineTo(cx - size * 0.15f, topY - size * 0.135f)
                    lineTo(cx - size * 0.055f, topY - size * 0.06f)
                    lineTo(cx, topY - size * 0.17f)
                    lineTo(cx + size * 0.055f, topY - size * 0.06f)
                    lineTo(cx + size * 0.15f, topY - size * 0.135f)
                    lineTo(cx + size * 0.12f, topY)
                    close()
                }
                fillPaint.color = 0xFFFACC15.toInt()
                canvas.drawPath(crown, fillPaint)
                strokePaint.color = palette.outlineColor.toArgb()
                strokePaint.strokeWidth = strokeWidth * 0.68f
                canvas.drawPath(crown, strokePaint)
                fillPaint.color = 0xFFEF4444.toInt()
                canvas.drawCircle(cx, topY - size * 0.045f, size * 0.022f, fillPaint)
                fillPaint.color = 0xFF38BDF8.toInt()
                canvas.drawCircle(cx - size * 0.075f, topY - size * 0.035f, size * 0.016f, fillPaint)
                canvas.drawCircle(cx + size * 0.075f, topY - size * 0.035f, size * 0.016f, fillPaint)
            }
        }
    }

    private fun drawCharacterSilhouette(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        mood: MascotMood,
        persona: Persona,
        palette: MascotPalette,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        when (persona) {
            Persona.ANGRY_COACH -> {
                val leftHorn = Path().apply {
                    moveTo(cx - size * 0.16f, cy - size * 0.19f)
                    quadTo(cx - size * 0.34f, cy - size * 0.24f, cx - size * 0.26f, cy - size * 0.42f)
                    quadTo(cx - size * 0.17f, cy - size * 0.31f, cx - size * 0.09f, cy - size * 0.22f)
                    close()
                }
                val rightHorn = Path().apply {
                    moveTo(cx + size * 0.16f, cy - size * 0.19f)
                    quadTo(cx + size * 0.34f, cy - size * 0.24f, cx + size * 0.26f, cy - size * 0.42f)
                    quadTo(cx + size * 0.17f, cy - size * 0.31f, cx + size * 0.09f, cy - size * 0.22f)
                    close()
                }
                fillPaint.color = palette.characterDetail.toArgb()
                canvas.drawPath(leftHorn, fillPaint)
                canvas.drawPath(leftHorn, strokePaint)
                canvas.drawPath(rightHorn, fillPaint)
                canvas.drawPath(rightHorn, strokePaint)

                val bodyRect = RectF(cx - size * 0.27f, cy - size * 0.22f, cx + size * 0.27f, cy + size * 0.26f)
                val r = size * 0.13f
                fillPaint.color = palette.bodyFill.toArgb()
                canvas.drawRoundRect(bodyRect, r, r, fillPaint)
                fillPaint.color = palette.bellyFill.toArgb()
                canvas.drawRoundRect(
                    RectF(cx - size * 0.17f, cy + size * 0.04f, cx + size * 0.17f, cy + size * 0.23f),
                    size * 0.08f,
                    size * 0.08f,
                    fillPaint
                )
                canvas.drawRoundRect(bodyRect, r, r, strokePaint)

                val bandRect = RectF(cx - size * 0.265f, cy - size * 0.175f, cx + size * 0.265f, cy - size * 0.103f)
                fillPaint.color = palette.characterDetail.toArgb()
                canvas.drawRoundRect(bandRect, size * 0.03f, size * 0.03f, fillPaint)
                val thinStroke = Paint(strokePaint).apply { strokeWidth = strokePaint.strokeWidth * 0.7f }
                canvas.drawRoundRect(bandRect, size * 0.03f, size * 0.03f, thinStroke)
                fillPaint.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(cx, cy - size * 0.139f, size * 0.028f, fillPaint)
            }

            Persona.GUILT_BESTIE -> {
                val droopAngle = when (mood) {
                    MascotMood.HAPPY -> 16f
                    MascotMood.UPCOMING -> 24f
                    MascotMood.CLOSING_IN -> 34f
                    MascotMood.URGENT -> 46f
                    MascotMood.OVERDUE -> 58f
                }
                canvas.save()
                canvas.rotate(-droopAngle, cx - size * 0.17f, cy - size * 0.17f)
                val earL = RectF(cx - size * 0.29f, cy - size * 0.22f, cx - size * 0.16f, cy + size * 0.08f)
                fillPaint.color = palette.bodyFill.toArgb()
                canvas.drawOval(earL, fillPaint)
                fillPaint.color = palette.characterDetail.copy(alpha = 0.45f).toArgb()
                canvas.drawOval(RectF(cx - size * 0.26f, cy - size * 0.16f, cx - size * 0.19f, cy + size * 0.04f), fillPaint)
                canvas.drawOval(earL, strokePaint)
                canvas.restore()

                canvas.save()
                canvas.rotate(droopAngle, cx + size * 0.17f, cy - size * 0.17f)
                val earR = RectF(cx + size * 0.16f, cy - size * 0.22f, cx + size * 0.29f, cy + size * 0.08f)
                fillPaint.color = palette.bodyFill.toArgb()
                canvas.drawOval(earR, fillPaint)
                fillPaint.color = palette.characterDetail.copy(alpha = 0.45f).toArgb()
                canvas.drawOval(RectF(cx + size * 0.19f, cy - size * 0.16f, cx + size * 0.26f, cy + size * 0.04f), fillPaint)
                canvas.drawOval(earR, strokePaint)
                canvas.restore()

                val bodyPath = Path().apply {
                    moveTo(cx, cy - size * 0.26f)
                    cubicTo(cx + size * 0.22f, cy - size * 0.25f, cx + size * 0.27f, cy - size * 0.02f, cx + size * 0.24f, cy + size * 0.15f)
                    cubicTo(cx + size * 0.21f, cy + size * 0.27f, cx - size * 0.21f, cy + size * 0.27f, cx - size * 0.24f, cy + size * 0.15f)
                    cubicTo(cx - size * 0.27f, cy - size * 0.02f, cx - size * 0.22f, cy - size * 0.25f, cx, cy - size * 0.26f)
                    close()
                }
                fillPaint.color = palette.bodyFill.toArgb()
                canvas.drawPath(bodyPath, fillPaint)
                fillPaint.color = palette.bellyFill.toArgb()
                canvas.drawOval(RectF(cx - size * 0.14f, cy + size * 0.05f, cx + size * 0.14f, cy + size * 0.22f), fillPaint)
                val hx = cx
                val hy = cy + size * 0.135f
                val hs = size * 0.038f
                val heart = Path().apply {
                    moveTo(hx, hy + hs * 0.9f)
                    cubicTo(hx - hs * 1.4f, hy, hx - hs * 0.9f, hy - hs * 1.1f, hx, hy - hs * 0.3f)
                    cubicTo(hx + hs * 0.9f, hy - hs * 1.1f, hx + hs * 1.4f, hy, hx, hy + hs * 0.9f)
                    close()
                }
                fillPaint.color = palette.characterDetail.toArgb()
                canvas.drawPath(heart, fillPaint)
                canvas.drawPath(bodyPath, strokePaint)
            }

            Persona.CHAOTIC_RIVAL -> {
                val tailPaint = Paint(strokePaint).apply { strokeWidth = strokePaint.strokeWidth * 1.15f }
                val tail = Path().apply {
                    moveTo(cx + size * 0.20f, cy + size * 0.14f)
                    cubicTo(cx + size * 0.38f, cy + size * 0.17f, cx + size * 0.42f, cy - size * 0.06f, cx + size * 0.30f, cy - size * 0.12f)
                    lineTo(cx + size * 0.37f, cy - size * 0.16f)
                }
                canvas.drawPath(tail, tailPaint)

                val catPath = Path().apply {
                    moveTo(cx - size * 0.19f, cy - size * 0.14f)
                    lineTo(cx - size * 0.28f, cy - size * 0.39f)
                    lineTo(cx - size * 0.06f, cy - size * 0.23f)
                    quadTo(cx, cy - size * 0.25f, cx + size * 0.06f, cy - size * 0.23f)
                    lineTo(cx + size * 0.28f, cy - size * 0.39f)
                    lineTo(cx + size * 0.19f, cy - size * 0.14f)
                    cubicTo(cx + size * 0.28f, cy, cx + size * 0.25f, cy + size * 0.24f, cx, cy + size * 0.26f)
                    cubicTo(cx - size * 0.25f, cy + size * 0.24f, cx - size * 0.28f, cy, cx - size * 0.19f, cy - size * 0.14f)
                    close()
                }
                fillPaint.color = palette.bodyFill.toArgb()
                canvas.drawPath(catPath, fillPaint)
                fillPaint.color = palette.bellyFill.toArgb()
                canvas.drawOval(RectF(cx - size * 0.14f, cy + size * 0.05f, cx + size * 0.14f, cy + size * 0.22f), fillPaint)

                val leftInner = Path().apply {
                    moveTo(cx - size * 0.17f, cy - size * 0.18f)
                    lineTo(cx - size * 0.23f, cy - size * 0.31f)
                    lineTo(cx - size * 0.10f, cy - size * 0.22f)
                    close()
                }
                val rightInner = Path().apply {
                    moveTo(cx + size * 0.17f, cy - size * 0.18f)
                    lineTo(cx + size * 0.23f, cy - size * 0.31f)
                    lineTo(cx + size * 0.10f, cy - size * 0.22f)
                    close()
                }
                fillPaint.color = palette.characterDetail.toArgb()
                canvas.drawPath(leftInner, fillPaint)
                canvas.drawPath(rightInner, fillPaint)
                canvas.drawPath(catPath, strokePaint)
            }

            Persona.SOFT_AESTHETIC -> {
                val wilt = if (mood == MascotMood.URGENT || mood == MascotMood.OVERDUE) size * 0.05f else 0f
                val stemPaint = Paint(strokePaint).apply { strokeWidth = strokePaint.strokeWidth * 0.85f }
                val stem = Path().apply {
                    moveTo(cx, cy - size * 0.24f)
                    quadTo(cx + size * 0.01f, cy - size * 0.33f + wilt, cx + size * 0.02f, cy - size * 0.34f + wilt)
                }
                canvas.drawPath(stem, stemPaint)
                val leafLeft = Path().apply {
                    moveTo(cx, cy - size * 0.30f + wilt)
                    quadTo(cx - size * 0.12f, cy - size * 0.36f + wilt, cx - size * 0.11f, cy - size * 0.27f + wilt)
                    close()
                }
                val leafRight = Path().apply {
                    moveTo(cx + size * 0.02f, cy - size * 0.30f + wilt)
                    quadTo(cx + size * 0.14f, cy - size * 0.36f + wilt, cx + size * 0.13f, cy - size * 0.27f + wilt)
                    close()
                }
                val leafStroke = Paint(strokePaint).apply { strokeWidth = strokePaint.strokeWidth * 0.6f }
                fillPaint.color = palette.characterDetail.toArgb()
                canvas.drawPath(leafLeft, fillPaint)
                canvas.drawPath(leafRight, fillPaint)
                canvas.drawPath(leafLeft, leafStroke)
                canvas.drawPath(leafRight, leafStroke)

                val fx = cx + size * 0.01f
                val fy = cy - size * 0.355f + wilt
                val petalR = size * 0.036f
                fillPaint.color = palette.cheekColor.toArgb()
                for (i in 0 until 5) {
                    val angle = i * (2 * PI / 5.0) - PI / 2.0
                    canvas.drawCircle(
                        fx + (cos(angle) * petalR * 0.95f).toFloat(),
                        fy + (sin(angle) * petalR * 0.95f).toFloat(),
                        petalR,
                        fillPaint
                    )
                }
                fillPaint.color = 0xFFFFE066.toInt()
                canvas.drawCircle(fx, fy, petalR * 0.6f, fillPaint)

                fillPaint.color = palette.bodyFill.toArgb()
                val pawL = RectF(cx - size * 0.31f, cy + size * 0.06f, cx - size * 0.205f, cy + size * 0.185f)
                val pawR = RectF(cx + size * 0.205f, cy + size * 0.06f, cx + size * 0.31f, cy + size * 0.185f)
                canvas.drawOval(pawL, fillPaint)
                canvas.drawOval(pawL, strokePaint)
                canvas.drawOval(pawR, fillPaint)
                canvas.drawOval(pawR, strokePaint)

                val bodyOval = RectF(cx - size * 0.27f, cy - size * 0.24f, cx + size * 0.27f, cy + size * 0.25f)
                canvas.drawOval(bodyOval, fillPaint)
                fillPaint.color = palette.bellyFill.toArgb()
                canvas.drawOval(RectF(cx - size * 0.16f, cy + size * 0.02f, cx + size * 0.16f, cy + size * 0.21f), fillPaint)
                fillPaint.color = palette.bodyHighlight.toArgb()
                canvas.drawOval(RectF(cx - size * 0.12f, cy - size * 0.20f, cx + size * 0.03f, cy - size * 0.13f), fillPaint)
                canvas.drawOval(bodyOval, strokePaint)
            }

            Persona.FOCUS_BOT -> {
                canvas.drawLine(cx, cy - size * 0.24f, cx, cy - size * 0.36f, strokePaint)
                fillPaint.color = palette.characterDetail.toArgb()
                canvas.drawCircle(cx, cy - size * 0.37f, size * 0.048f, fillPaint)
                val thinStroke = Paint(strokePaint).apply { strokeWidth = strokePaint.strokeWidth * 0.7f }
                canvas.drawCircle(cx, cy - size * 0.37f, size * 0.048f, thinStroke)

                canvas.drawRoundRect(RectF(cx - size * 0.33f, cy - size * 0.07f, cx - size * 0.26f, cy + size * 0.07f), size * 0.03f, size * 0.03f, fillPaint)
                canvas.drawRoundRect(RectF(cx + size * 0.26f, cy - size * 0.07f, cx + size * 0.33f, cy + size * 0.07f), size * 0.03f, size * 0.03f, fillPaint)

                val botRect = RectF(cx - size * 0.27f, cy - size * 0.24f, cx + size * 0.27f, cy + size * 0.25f)
                fillPaint.color = palette.bodyFill.toArgb()
                canvas.drawRoundRect(botRect, size * 0.14f, size * 0.14f, fillPaint)
                val visor = RectF(cx - size * 0.21f, cy - size * 0.15f, cx + size * 0.21f, cy + size * 0.14f)
                fillPaint.color = palette.bellyFill.toArgb()
                canvas.drawRoundRect(visor, size * 0.09f, size * 0.09f, fillPaint)
                canvas.drawRoundRect(visor, size * 0.09f, size * 0.09f, thinStroke)
                canvas.drawRoundRect(botRect, size * 0.14f, size * 0.14f, strokePaint)
            }

            Persona.SAGE_OWL -> {
                val leftTuft = Path().apply {
                    moveTo(cx - size * 0.14f, cy - size * 0.21f)
                    lineTo(cx - size * 0.28f, cy - size * 0.36f)
                    lineTo(cx - size * 0.07f, cy - size * 0.24f)
                    close()
                }
                val rightTuft = Path().apply {
                    moveTo(cx + size * 0.14f, cy - size * 0.21f)
                    lineTo(cx + size * 0.28f, cy - size * 0.36f)
                    lineTo(cx + size * 0.07f, cy - size * 0.24f)
                    close()
                }
                fillPaint.color = palette.characterDetail.toArgb()
                canvas.drawPath(leftTuft, fillPaint)
                canvas.drawPath(rightTuft, fillPaint)
                canvas.drawPath(leftTuft, strokePaint)
                canvas.drawPath(rightTuft, strokePaint)

                canvas.drawOval(RectF(cx - size * 0.31f, cy - size * 0.04f, cx - size * 0.22f, cy + size * 0.17f), fillPaint)
                canvas.drawOval(RectF(cx + size * 0.22f, cy - size * 0.04f, cx + size * 0.31f, cy + size * 0.17f), fillPaint)

                val owlRect = RectF(cx - size * 0.26f, cy - size * 0.24f, cx + size * 0.26f, cy + size * 0.26f)
                fillPaint.color = palette.bodyFill.toArgb()
                canvas.drawOval(owlRect, fillPaint)
                fillPaint.color = palette.bellyFill.toArgb()
                canvas.drawOval(RectF(cx - size * 0.17f, cy + size * 0.02f, cx + size * 0.17f, cy + size * 0.22f), fillPaint)
                canvas.drawOval(owlRect, strokePaint)
            }
        }
    }

    private fun drawCharacterFace(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        mood: MascotMood,
        persona: Persona,
        palette: MascotPalette,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        fillPaint.color = palette.cheekColor.copy(alpha = if (mood == MascotMood.OVERDUE || mood == MascotMood.URGENT) 0.74f else 0.55f).toArgb()
        val cheekY = cy + size * 0.03f
        canvas.drawOval(RectF(cx - size * 0.20f, cheekY - size * 0.022f, cx - size * 0.115f, cheekY + size * 0.023f), fillPaint)
        canvas.drawOval(RectF(cx + size * 0.115f, cheekY - size * 0.022f, cx + size * 0.20f, cheekY + size * 0.023f), fillPaint)

        val eyeY = if (persona == Persona.ANGRY_COACH) cy - size * 0.030f else cy - size * 0.042f
        val eyeSpacing = size * 0.105f
        val eyeRadius = if (persona == Persona.GUILT_BESTIE) size * 0.064f else size * 0.056f
        val leftX = cx - eyeSpacing
        val rightX = cx + eyeSpacing
        val browPaint = Paint(strokePaint).apply { strokeWidth = size * 0.028f }

        when (mood) {
            MascotMood.HAPPY -> {
                when (persona) {
                    Persona.ANGRY_COACH -> {
                        for (ex in listOf(leftX, rightX)) {
                            fillPaint.color = palette.eyeWhite.toArgb()
                            canvas.drawCircle(ex, eyeY, eyeRadius * 0.9f, fillPaint)
                            canvas.drawCircle(ex, eyeY, eyeRadius * 0.9f, browPaint)
                            fillPaint.color = palette.pupilColor.toArgb()
                            canvas.drawCircle(ex, eyeY, eyeRadius * 0.48f, fillPaint)
                        }
                        canvas.drawLine(leftX - eyeRadius, eyeY - eyeRadius * 1.25f, leftX + eyeRadius * 0.8f, eyeY - eyeRadius * 0.85f, browPaint)
                        canvas.drawLine(rightX - eyeRadius * 0.8f, eyeY - eyeRadius * 0.85f, rightX + eyeRadius, eyeY - eyeRadius * 1.25f, browPaint)
                    }
                    Persona.CHAOTIC_RIVAL -> {
                        val arcPaint = Paint(strokePaint).apply { strokeWidth = size * 0.032f }
                        canvas.drawArc(RectF(leftX - eyeRadius, eyeY - eyeRadius * 0.6f, leftX + eyeRadius, eyeY + eyeRadius * 0.9f), 195f, 150f, false, arcPaint)
                        fillPaint.color = palette.eyeWhite.toArgb()
                        canvas.drawCircle(rightX, eyeY, eyeRadius, fillPaint)
                        canvas.drawCircle(rightX, eyeY, eyeRadius, browPaint)
                        fillPaint.color = palette.pupilColor.toArgb()
                        canvas.drawCircle(rightX, eyeY, eyeRadius * 0.52f, fillPaint)
                        fillPaint.color = 0xFFFFFFFF.toInt()
                        canvas.drawCircle(rightX - eyeRadius * 0.2f, eyeY - eyeRadius * 0.2f, eyeRadius * 0.22f, fillPaint)
                    }
                    Persona.GUILT_BESTIE -> {
                        for (ex in listOf(leftX, rightX)) {
                            fillPaint.color = palette.eyeWhite.toArgb()
                            canvas.drawCircle(ex, eyeY, eyeRadius, fillPaint)
                            canvas.drawCircle(ex, eyeY, eyeRadius, browPaint)
                            fillPaint.color = palette.pupilColor.toArgb()
                            canvas.drawCircle(ex, eyeY, eyeRadius * 0.58f, fillPaint)
                            fillPaint.color = 0xFFFFFFFF.toInt()
                            canvas.drawCircle(ex - eyeRadius * 0.2f, eyeY - eyeRadius * 0.2f, eyeRadius * 0.28f, fillPaint)
                            canvas.drawCircle(ex + eyeRadius * 0.18f, eyeY + eyeRadius * 0.18f, eyeRadius * 0.14f, fillPaint)
                        }
                    }
                    Persona.SOFT_AESTHETIC -> {
                        val arcPaint = Paint(strokePaint).apply { strokeWidth = size * 0.032f }
                        canvas.drawArc(RectF(leftX - eyeRadius, eyeY - eyeRadius * 0.6f, leftX + eyeRadius, eyeY + eyeRadius * 0.9f), 195f, 150f, false, arcPaint)
                        canvas.drawArc(RectF(rightX - eyeRadius, eyeY - eyeRadius * 0.6f, rightX + eyeRadius, eyeY + eyeRadius * 0.9f), 195f, 150f, false, arcPaint)
                    }
                    Persona.FOCUS_BOT -> {
                        for (ex in listOf(leftX, rightX)) {
                            fillPaint.color = palette.characterDetail.toArgb()
                            canvas.drawRoundRect(
                                RectF(ex - eyeRadius * 0.9f, eyeY - eyeRadius * 0.65f, ex + eyeRadius * 0.9f, eyeY + eyeRadius * 0.65f),
                                size * 0.025f,
                                size * 0.025f,
                                fillPaint
                            )
                            fillPaint.color = 0xFFFFFFFF.toInt()
                            canvas.drawCircle(ex - eyeRadius * 0.2f, eyeY - eyeRadius * 0.15f, eyeRadius * 0.28f, fillPaint)
                        }
                    }
                    Persona.SAGE_OWL -> {
                        for (ex in listOf(leftX, rightX)) {
                            fillPaint.color = palette.eyeWhite.toArgb()
                            canvas.drawCircle(ex, eyeY, eyeRadius * 1.05f, fillPaint)
                            canvas.drawCircle(ex, eyeY, eyeRadius * 1.05f, browPaint)
                            fillPaint.color = palette.pupilColor.toArgb()
                            canvas.drawCircle(ex, eyeY, eyeRadius * 0.5f, fillPaint)
                            fillPaint.color = 0xFFFFFFFF.toInt()
                            canvas.drawCircle(ex - eyeRadius * 0.2f, eyeY - eyeRadius * 0.2f, eyeRadius * 0.22f, fillPaint)
                        }
                    }
                }
            }
            MascotMood.UPCOMING -> {
                for (ex in listOf(leftX, rightX)) {
                    fillPaint.color = palette.eyeWhite.toArgb()
                    canvas.drawCircle(ex, eyeY, eyeRadius, fillPaint)
                    canvas.drawCircle(ex, eyeY, eyeRadius, browPaint)
                    fillPaint.color = palette.pupilColor.toArgb()
                    canvas.drawCircle(ex, eyeY, eyeRadius * 0.52f, fillPaint)
                    fillPaint.color = 0xFFFFFFFF.toInt()
                    canvas.drawCircle(ex - eyeRadius * 0.2f, eyeY - eyeRadius * 0.2f, eyeRadius * 0.22f, fillPaint)
                }
                canvas.drawLine(leftX - eyeRadius, eyeY - eyeRadius * 1.45f, leftX + eyeRadius * 0.6f, eyeY - eyeRadius * 1.65f, browPaint)
                canvas.drawLine(rightX - eyeRadius * 0.6f, eyeY - eyeRadius * 1.65f, rightX + eyeRadius, eyeY - eyeRadius * 1.45f, browPaint)
            }
            MascotMood.CLOSING_IN -> {
                fillPaint.color = palette.eyeWhite.toArgb()
                val squintL = RectF(leftX - eyeRadius, eyeY - eyeRadius * 0.66f, leftX + eyeRadius, eyeY + eyeRadius * 0.70f)
                val squintR = RectF(rightX - eyeRadius, eyeY - eyeRadius * 0.66f, rightX + eyeRadius, eyeY + eyeRadius * 0.70f)
                canvas.drawOval(squintL, fillPaint)
                canvas.drawOval(squintR, fillPaint)
                canvas.drawOval(squintL, browPaint)
                canvas.drawOval(squintR, browPaint)
                fillPaint.color = palette.pupilColor.toArgb()
                canvas.drawCircle(leftX + eyeRadius * 0.30f, eyeY, eyeRadius * 0.42f, fillPaint)
                canvas.drawCircle(rightX + eyeRadius * 0.30f, eyeY, eyeRadius * 0.42f, fillPaint)
                canvas.drawLine(leftX - eyeRadius, eyeY - eyeRadius * 1.2f, leftX + eyeRadius * 0.8f, eyeY - eyeRadius * 0.95f, browPaint)
                canvas.drawLine(rightX - eyeRadius * 0.8f, eyeY - eyeRadius * 0.95f, rightX + eyeRadius, eyeY - eyeRadius * 1.2f, browPaint)
            }
            MascotMood.URGENT -> {
                val r = eyeRadius * 0.96f
                fillPaint.color = palette.eyeWhite.toArgb()
                canvas.drawCircle(leftX, eyeY, r, fillPaint)
                canvas.drawCircle(rightX, eyeY, r, fillPaint)
                canvas.drawCircle(leftX, eyeY, r, browPaint)
                canvas.drawCircle(rightX, eyeY, r, browPaint)
                fillPaint.color = palette.pupilColor.toArgb()
                canvas.drawCircle(leftX, eyeY, eyeRadius * 0.42f, fillPaint)
                canvas.drawCircle(rightX, eyeY, eyeRadius * 0.42f, fillPaint)
                canvas.drawLine(leftX - eyeRadius, eyeY - eyeRadius * 1.45f, leftX + eyeRadius * 0.9f, eyeY - eyeRadius * 0.72f, browPaint)
                canvas.drawLine(rightX - eyeRadius * 0.9f, eyeY - eyeRadius * 0.72f, rightX + eyeRadius, eyeY - eyeRadius * 1.45f, browPaint)
            }
            MascotMood.OVERDUE -> {
                val bigR = eyeRadius * 1.08f
                fillPaint.color = palette.eyeWhite.toArgb()
                canvas.drawCircle(leftX, eyeY, bigR, fillPaint)
                canvas.drawCircle(rightX, eyeY, bigR, fillPaint)
                canvas.drawCircle(leftX, eyeY, bigR, browPaint)
                canvas.drawCircle(rightX, eyeY, bigR, browPaint)
                val irisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.015f
                    color = palette.accentEffect.toArgb()
                }
                canvas.drawCircle(leftX, eyeY, bigR * 0.56f, irisPaint)
                canvas.drawCircle(rightX, eyeY, bigR * 0.56f, irisPaint)
                fillPaint.color = palette.pupilColor.toArgb()
                canvas.drawCircle(leftX, eyeY, bigR * 0.28f, fillPaint)
                canvas.drawCircle(rightX, eyeY, bigR * 0.28f, fillPaint)
                if (persona == Persona.GUILT_BESTIE || persona == Persona.SOFT_AESTHETIC) {
                    fillPaint.color = 0xFF60A5FA.toInt()
                    canvas.drawOval(RectF(leftX - bigR * 0.5f, eyeY + bigR * 0.85f, leftX - bigR * 0.02f, eyeY + bigR * 1.57f), fillPaint)
                    canvas.drawOval(RectF(rightX + bigR * 0.05f, eyeY + bigR * 0.85f, rightX + bigR * 0.53f, eyeY + bigR * 1.57f), fillPaint)
                }
                canvas.drawLine(leftX - bigR, eyeY - bigR * 1.35f, leftX + bigR * 0.7f, eyeY - bigR * 0.7f, browPaint)
                canvas.drawLine(rightX - bigR * 0.7f, eyeY - bigR * 0.7f, rightX + bigR, eyeY - bigR * 1.35f, browPaint)
            }
        }

        if (persona == Persona.SAGE_OWL) {
            val beak = Path().apply {
                moveTo(cx - size * 0.042f, cy + size * 0.025f)
                lineTo(cx + size * 0.042f, cy + size * 0.025f)
                lineTo(cx, cy + size * 0.088f)
                close()
            }
            fillPaint.color = 0xFFF97316.toInt()
            canvas.drawPath(beak, fillPaint)
            val beakStroke = Paint(strokePaint).apply { strokeWidth = size * 0.018f }
            canvas.drawPath(beak, beakStroke)
        }

        val mouthY = cy + size * 0.068f
        val mouthPaint = Paint(strokePaint).apply { strokeWidth = size * 0.026f }
        val halfW = size * 0.075f
        if (persona != Persona.SAGE_OWL || mood == MascotMood.OVERDUE) {
            when (mood) {
                MascotMood.HAPPY -> {
                    if (persona == Persona.CHAOTIC_RIVAL) {
                        val path = Path().apply {
                            moveTo(cx - halfW, mouthY)
                            quadTo(cx - halfW * 0.5f, mouthY + size * 0.05f, cx, mouthY + size * 0.005f)
                            quadTo(cx + halfW * 0.5f, mouthY + size * 0.05f, cx + halfW, mouthY)
                        }
                        canvas.drawPath(path, mouthPaint)
                    } else if (persona == Persona.ANGRY_COACH) {
                        val grin = Path().apply {
                            moveTo(cx - halfW, mouthY - size * 0.01f)
                            quadTo(cx, mouthY + size * 0.08f, cx + halfW, mouthY - size * 0.01f)
                            close()
                        }
                        fillPaint.color = 0xFFFFFFFF.toInt()
                        canvas.drawPath(grin, fillPaint)
                        canvas.drawPath(grin, mouthPaint)
                    } else {
                        val path = Path().apply {
                            moveTo(cx - halfW, mouthY - size * 0.01f)
                            quadTo(cx, mouthY + size * 0.07f, cx + halfW, mouthY - size * 0.01f)
                        }
                        canvas.drawPath(path, mouthPaint)
                    }
                }
                MascotMood.UPCOMING -> {
                    val path = Path().apply {
                        moveTo(cx - halfW * 0.8f, mouthY)
                        quadTo(cx, mouthY + size * 0.045f, cx + halfW * 0.8f, mouthY)
                    }
                    canvas.drawPath(path, mouthPaint)
                }
                MascotMood.CLOSING_IN -> {
                    canvas.drawLine(cx - halfW * 0.85f, mouthY + size * 0.01f, cx + halfW * 0.85f, mouthY - size * 0.005f, mouthPaint)
                }
                MascotMood.URGENT -> {
                    val path = Path().apply {
                        moveTo(cx - halfW, mouthY + size * 0.04f)
                        quadTo(cx, mouthY - size * 0.03f, cx + halfW, mouthY + size * 0.04f)
                    }
                    canvas.drawPath(path, mouthPaint)
                }
                MascotMood.OVERDUE -> {
                    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = palette.pupilColor.toArgb()
                    }
                    val mw = halfW * 1.18f
                    val topY = mouthY - size * 0.015f
                    val botY = mouthY + size * 0.075f
                    val screamPath = Path().apply {
                        moveTo(cx - mw, mouthY + size * 0.015f)
                        quadTo(cx - mw * 0.5f, topY - size * 0.025f, cx, mouthY + size * 0.01f)
                        quadTo(cx + mw * 0.5f, topY - size * 0.025f, cx + mw, mouthY + size * 0.015f)
                        quadTo(cx + mw * 0.9f, botY + size * 0.02f, cx, botY)
                        quadTo(cx - mw * 0.9f, botY + size * 0.02f, cx - mw, mouthY + size * 0.015f)
                        close()
                    }
                    canvas.drawPath(screamPath, fill)
                    fill.color = palette.cheekColor.toArgb()
                    canvas.drawOval(RectF(cx - halfW * 0.55f, mouthY + size * 0.032f, cx + halfW * 0.55f, mouthY + size * 0.068f), fill)
                    canvas.drawPath(screamPath, mouthPaint)
                }
            }
        }
    }

    private fun drawAuraParticles(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        mood: MascotMood,
        persona: Persona,
        palette: MascotPalette,
        fillPaint: Paint
    ) {
        val effectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = size * 0.024f
            color = palette.accentEffect.toArgb()
        }
        when (mood) {
            MascotMood.HAPPY -> {
                fillPaint.color = (if (persona == Persona.SOFT_AESTHETIC) palette.cheekColor else palette.accentEffect).toArgb()
                drawSparkle(canvas, cx - size * 0.35f, cy - size * 0.24f, size * 0.055f, fillPaint)
                drawSparkle(canvas, cx + size * 0.36f, cy - size * 0.18f, size * 0.045f, fillPaint)
                drawSparkle(canvas, cx + size * 0.29f, cy + size * 0.24f, size * 0.038f, fillPaint)
            }
            MascotMood.UPCOMING -> {
                for (angleDeg in listOf(-145f, -35f, 15f)) {
                    val rad = angleDeg * (PI / 180.0)
                    val r1 = size * 0.36f
                    val r2 = size * 0.43f
                    canvas.drawLine(cx + (cos(rad) * r1).toFloat(), cy + (sin(rad) * r1).toFloat(), cx + (cos(rad) * r2).toFloat(), cy + (sin(rad) * r2).toFloat(), effectPaint)
                }
            }
            MascotMood.CLOSING_IN -> {
                canvas.drawArc(RectF(cx + size * 0.28f, cy - size * 0.34f, cx + size * 0.38f, cy - size * 0.21f), -40f, 200f, false, effectPaint)
            }
            MascotMood.URGENT -> {
                val puffX = cx + size * 0.28f
                val puffY = cy - size * 0.30f
                canvas.drawLine(puffX, puffY, puffX + size * 0.06f, puffY - size * 0.06f, effectPaint)
                canvas.drawLine(puffX + size * 0.04f, puffY + size * 0.05f, puffX + size * 0.10f, puffY - size * 0.01f, effectPaint)
            }
            MascotMood.OVERDUE -> {
                val boltLeft = Path().apply {
                    moveTo(cx - size * 0.36f, cy - size * 0.33f)
                    lineTo(cx - size * 0.42f, cy - size * 0.19f)
                    lineTo(cx - size * 0.35f, cy - size * 0.19f)
                    lineTo(cx - size * 0.40f, cy - size * 0.06f)
                }
                val boltRight = Path().apply {
                    moveTo(cx + size * 0.36f, cy - size * 0.33f)
                    lineTo(cx + size * 0.42f, cy - size * 0.19f)
                    lineTo(cx + size * 0.35f, cy - size * 0.19f)
                    lineTo(cx + size * 0.40f, cy - size * 0.06f)
                }
                canvas.drawPath(boltLeft, effectPaint)
                canvas.drawPath(boltRight, effectPaint)
            }
        }
    }

    private fun drawSparkle(canvas: Canvas, x: Float, y: Float, r: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(x, y - r)
            quadTo(x, y, x + r, y)
            quadTo(x, y, x, y + r)
            quadTo(x, y, x - r, y)
            quadTo(x, y, x, y - r)
            close()
        }
        canvas.drawPath(path, paint)
    }
}
