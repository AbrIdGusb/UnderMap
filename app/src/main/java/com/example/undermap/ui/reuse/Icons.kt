package com.example.undermap.ui.reuse

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.undermap.ui.models.LineDirection
import com.example.undermap.ui.models.LineIcon
import com.example.undermap.ui.models.RouteLineSpec


@Composable
fun StationCircleIcon(
    lineColor: Color,
    r: Float,
    modifier: Modifier = Modifier
) {
    val w = r*3/7
    Box(
        modifier = modifier
            .drawBehind {
                drawCircle(
                    color = lineColor,
                    radius = r.dp.toPx(),
                    style = Stroke(width = w.dp.toPx())
                )
            }
    )
}




@Composable
fun RouteLineIcon(
    color: Color,
    direction: LineDirection,
    centerY: () -> Float,
    modifier: Modifier = Modifier,
) {
    val gradientColors = remember(color, direction) {
        if (direction == LineDirection.Down) listOf(color, Color.Transparent) else listOf(Color.Transparent, color)
    }

    Box(
        modifier = modifier.drawBehind {
            val cy = centerY()
            if (cy == 0f) return@drawBehind

            val cx = size.width / 2f
            val radiusPx = RouteLineSpec.circleRadius.toPx()

            val sign = if (direction == LineDirection.Down) 1f else -1f
            val stubLength = size.height / 2f - 4.dp.toPx()
            val lineStart = cy + sign * radiusPx
            val lineEnd = lineStart + sign * stubLength

            drawLine(
                brush = Brush.verticalGradient(
                    colors = gradientColors,
                    startY = minOf(lineStart, lineEnd),
                    endY = maxOf(lineStart, lineEnd),
                ),
                start = Offset(cx, lineStart),
                end = Offset(cx, lineEnd),
                strokeWidth = RouteLineSpec.lineStrokeWidth.toPx(),
            )

            drawCircle(
                color = color,
                radius = radiusPx,
                center = Offset(cx, cy),
                style = Stroke(width = RouteLineSpec.circleStrokeWidth.toPx()),
            )
        },
    )
}

@Composable
fun LineCircleIcon(
    number: Int,
    lineColor: Color,
    r: Float,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val textLayoutResult = textMeasurer.measure(number.toString())

    val w = r * 3 / 7

    Box(
        modifier = modifier
            .size((r * 2).dp) // Задаем размер квадрата по диаметру иконки
            .drawBehind {
                // Рисуем круговую подложку/обводку
                drawCircle(
                    color = lineColor,
                    radius = r.dp.toPx(),
                    style = Stroke(width = w.dp.toPx())
                )

                // Рисуем текст строго по центру
                drawText(
                    textLayoutResult = textLayoutResult,
                    topLeft = androidx.compose.ui.geometry.Offset(
                        x = (size.width - textLayoutResult.size.width) / 2f,
                        y = (size.height - textLayoutResult.size.height) / 2f
                    )
                )
            },
    )
}