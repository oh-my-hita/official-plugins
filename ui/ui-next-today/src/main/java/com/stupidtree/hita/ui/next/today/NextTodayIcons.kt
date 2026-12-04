package com.stupidtree.hita.ui.next.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 轻量矢量图标集：纯 Compose Canvas 绘制，零 material-icons 运行时依赖，
 * 与 `oh-my-hita-next` Quiet Craft 纤细线条美学保持一致。
 */
@Composable
internal fun NextRefreshGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(
            width = this.size.minDimension * 0.115f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val inset = this.size.minDimension * 0.18f
        val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
        drawArc(
            color = tint,
            startAngle = -50f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = stroke,
        )
        val tipX = this.size.width * 0.78f
        val tipY = this.size.height * 0.25f
        val arrow = this.size.minDimension * 0.16f
        val path = Path().apply {
            moveTo(tipX - arrow, tipY - arrow * 0.15f)
            lineTo(tipX, tipY)
            lineTo(tipX - arrow * 0.15f, tipY + arrow)
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
internal fun NextCalendarGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.14f, h * 0.22f),
            size = Size(w * 0.72f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = stroke,
        )
        drawLine(tint, Offset(w * 0.16f, h * 0.42f), Offset(w * 0.84f, h * 0.42f), stroke.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.34f, h * 0.12f), Offset(w * 0.34f, h * 0.28f), stroke.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.66f, h * 0.12f), Offset(w * 0.66f, h * 0.28f), stroke.width, StrokeCap.Round)
        drawCircle(tint, radius = w * 0.055f, center = Offset(w * 0.35f, h * 0.60f))
        drawCircle(tint, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.60f))
        drawCircle(tint, radius = w * 0.055f, center = Offset(w * 0.65f, h * 0.60f))
    }
}

@Composable
internal fun NextChecklistGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val check = Path().apply {
            moveTo(w * 0.16f, h * 0.34f)
            lineTo(w * 0.26f, h * 0.44f)
            lineTo(w * 0.42f, h * 0.24f)
        }
        drawPath(check, color = tint, style = stroke)
        drawLine(tint, Offset(w * 0.52f, h * 0.34f), Offset(w * 0.84f, h * 0.34f), stroke.width, StrokeCap.Round)
        drawCircle(tint, radius = w * 0.055f, center = Offset(w * 0.28f, h * 0.68f))
        drawLine(tint, Offset(w * 0.52f, h * 0.68f), Offset(w * 0.84f, h * 0.68f), stroke.width, StrokeCap.Round)
    }
}

@Composable
internal fun NextSparkleGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.46f
        val cy = h * 0.50f
        val r = w * 0.32f
        val inner = r * 0.30f
        val star = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + r, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + r)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - r, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        drawPath(star, color = tint)

        val sx = w * 0.80f
        val sy = h * 0.24f
        val sr = w * 0.12f
        val sInner = sr * 0.35f
        val smallStar = Path().apply {
            moveTo(sx, sy - sr)
            lineTo(sx + sInner, sy - sInner)
            lineTo(sx + sr, sy)
            lineTo(sx + sInner, sy + sInner)
            lineTo(sx, sy + sr)
            lineTo(sx - sInner, sy + sInner)
            lineTo(sx - sr, sy)
            lineTo(sx - sInner, sy - sInner)
            close()
        }
        drawPath(smallStar, color = tint.copy(alpha = 0.85f))
    }
}

@Composable
internal fun NextImportGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.62f), stroke.width, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.33f, h * 0.46f)
            lineTo(w * 0.50f, h * 0.64f)
            lineTo(w * 0.67f, h * 0.46f)
        }
        drawPath(arrow, color = tint, style = stroke)
        val tray = Path().apply {
            moveTo(w * 0.18f, h * 0.64f)
            lineTo(w * 0.18f, h * 0.78f)
            lineTo(w * 0.82f, h * 0.78f)
            lineTo(w * 0.82f, h * 0.64f)
        }
        drawPath(tray, color = tint, style = stroke)
    }
}

@Composable
internal fun NextClockGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(
            color = tint,
            radius = w * 0.36f,
            center = Offset(w * 0.50f, h * 0.50f),
            style = stroke,
        )
        drawLine(tint, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.50f, h * 0.30f), stroke.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.64f, h * 0.58f), stroke.width, StrokeCap.Round)
    }
}
