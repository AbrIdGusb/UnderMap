package com.example.undermap.ui.screens.map

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.undermap.ui.models.MapGraph
import com.example.undermap.ui.viewmodels.MapViewModel
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.undermap.ui.theme.AppColors

@Composable
fun MetroMapScreen(graph: MapGraph, viewModel: MapViewModel = viewModel()) {

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium
    val bubbleStyle = MaterialTheme.typography.titleMedium

    val backgroundColor: Color = AppColors.current.bkgColor
    val stationTextColor: Color = AppColors.current.textLightColor

    var scale by remember { mutableFloatStateOf(1f) }
    val contentSizePx = remember {Size(2050f, 3620f)}

    val haptic = LocalHapticFeedback.current


    // Кешируем элементы
    val textLayouts = remember(graph.stations) {
        graph.stations.filter { (_, s) -> s.transitGroup == 0 }.mapValues { (_, station) ->
            textMeasurer.measure(
                text = station.label.text,
                style = labelStyle,
            )
        }
    }
    val groupTextLayouts = remember(graph.transitGroups) {
        graph.transitGroups.mapValues { (_, station) ->
            textMeasurer.measure(
                text = station.label.text,
                style = labelStyle
            )
        }
    }
    val bubbleTextLayouts = remember(graph.stations) {
        mapOf(
            "A" to textMeasurer.measure(text = "A", style = bubbleStyle),
            "B" to textMeasurer.measure(text = "B", style = bubbleStyle)
        )
    }
    val stationPaths = remember(graph.stations) {
        graph.stations.filter { (_, s) -> s.transitGroup == 0 }.mapValues { (_, station) ->
            val r = 5f
            Path().apply {
                addOval(Rect(center = Offset(station.x, station.y), radius = r))
            }
        }
    }
    val groupPaths = remember(graph.transitGroups) {
        graph.transitGroups.mapValues { (_, group) ->
            val r = 13.3f
            Path().apply {
                addOval(Rect(center = Offset(group.x, group.y), radius = r))
            }
        }
    }
    val stationBrushes = remember(graph.stations) {
        graph.stations.mapValues { (_, station) ->
            val stationColor = graph.lines[station.lineNumber]?.color ?: Color.Gray

            SolidColor(stationColor)
        }
    }
    val groupBrushes = remember(graph.transitGroups) {
        graph.transitGroups.mapValues { (_, group) ->
            val center = Offset(group.x, group.y)
            val colors = group.stations.map{ id ->
                graph.lines[graph.stations[id]!!.lineNumber]?.color ?: Color.Gray
            }
            val shiftS = if (graph.stations[group.stations[0]]?.lineNumber == 1){ 0.35f } else { 0.55f }
            val shiftE = if (graph.stations[group.stations[0]]?.lineNumber == 1){ 1.1f } else { 0.55f }

            Brush.linearGradient(
                colors = colors,
                start = Offset(
                    center.x - (group.shaderX*11.3f*shiftS),
                    center.y + (group.shaderY*11.3f*shiftS)
                ),
                end = Offset(
                    center.x + (group.shaderX*11.3f*shiftE),
                    center.y - (group.shaderY*11.3f*shiftE)
                )
            )
        }
    }

    fun DrawScope.drawConnections(
        graph: MapGraph,
        backgroundColor: Color
    ) {
        graph.connections.forEach { conn ->
            val color = graph.lines[conn.lineNumber]?.color ?: Color.Transparent
            var from = Offset(graph.stations[conn.from]!!.x, graph.stations[conn.from]!!.y)
            var to = Offset(graph.stations[conn.to]!!.x, graph.stations[conn.to]!!.y)
            var w = 8f

            if (conn.flag?.contains("Db") == true) {
                from = Offset(from.x, from.y +0f)
                to = Offset(to.x, to.y +0f)
            }
            if (conn.flag?.contains("Dt") == true) {
                from = Offset(from.x, from.y -7f)
                to = Offset(to.x, to.y -7f)
            }

            var path: Path = Path().apply {
                moveTo(from.x, from.y)
                lineTo(to.x, to.y)
            }

            if (conn.flag?.contains("narrow") == true) {
                w = 7f
            }

            if (conn.flag?.contains("U") == true){
                path = Path().apply {
                    moveTo(from.x, from.y)
                    quadraticTo(from.x + (conn.curveX ?: 0f), from.y + (conn.curveY ?: 0f), to.x, to.y)
                }
            }

            if (conn.flag?.contains("S") == true) {
                path = Path().apply {
                    moveTo(from.x, from.y)
                    lineTo(from.x + conn.curveX!!, from.y + conn.curveY!!)
                    lineTo(to.x, to.y)
                }
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(
                    width = w,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.cornerPathEffect(40f)
                )
            )
            if (conn.flag?.contains("above") == true) {
                drawPath(
                    path = path,
                    color = backgroundColor,
                    style = Stroke(
                        width = w/3,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.cornerPathEffect(40f)
                    )
                )
            }
        }
    }

    fun DrawScope.drawStations(
        graph: MapGraph,
        stationPaths: Map<Int, Path>,
        stationBrushes: Map<Int, Brush>,
        backgroundColor: Color
    ) {
        graph.stations.filter { (_, s) -> s.transitGroup == 0 }.values.forEach { station ->
            val center = Offset(station.x, station.y)
            val path = stationPaths[station.id] ?: Path()
            val brush = stationBrushes[station.id] ?: SolidColor(Color.Gray)
            val w = 2.7f

            drawCircle(color = backgroundColor, radius = 6f, center = center)
            drawPath(path = path, brush = brush, style = Stroke(width = w))
        }
    }

    fun DrawScope.drawTransitGroups(
        graph: MapGraph,
        groupPaths: Map<Int, Path>,
        groupBrushes: Map<Int, Brush>,
        backgroundColor: Color
    ) {
        graph.transitGroups.values.forEach { group ->
            val center = Offset(group.x, group.y)
            val path = groupPaths[group.id] ?: Path()
            val brush = groupBrushes[group.id] ?: SolidColor(Color.Gray)
            val w = 4.7f

            drawCircle(color = backgroundColor, radius = 11.3f, center = center)
            drawPath(path = path, brush = brush, style = Stroke(width = w))
        }
    }

    fun DrawScope.drawLabels(
        graph: MapGraph,
        textLayouts: Map<Int, TextLayoutResult>,
        groupTextLayouts: Map<Int, TextLayoutResult>,
        stationTextColor: Color
    ) {
        fun zeroToOne(v: Float): Int = if (v.toInt() == 0) 1 else 0

        graph.stations.values.forEach { station ->
            textLayouts[station.id]?.let { layout ->
                var x = station.x + station.label.x - zeroToOne(station.label.x)*layout.size.width / 2f
                if (station.label.x < 0) {x -= layout.size.width}
                var y = station.y + station.label.y - zeroToOne(station.label.y)*layout.size.height / 2f
                if (station.label.y < 0) {y -= layout.size.height}

                drawText(
                    textLayoutResult = layout,
                    color = stationTextColor,
                    topLeft = Offset(
                        x = x,
                        y = y
                    )
                )
            }
        }
        graph.transitGroups.values.forEach { group ->
            groupTextLayouts[group.id]?.let { layout ->
                var x = group.x + group.label.x - zeroToOne(group.label.x)*layout.size.width / 2f
                if (group.label.x < 0) {x -= layout.size.width}
                var y = group.y + group.label.y - zeroToOne(group.label.y)*layout.size.height / 2f
                if (group.label.y < 0) {y -= layout.size.height}

                drawText(
                    textLayoutResult = layout,
                    color = stationTextColor,
                    topLeft = Offset(
                        x = x,
                        y = y
                    )
                )
            }
        }
    }

    fun DrawScope.drawCurrent(
        graph: MapGraph,
        stationPaths: Map<Int, Path>,
        stationBrushes: Map<Int, Brush>,
        groupPaths: Map<Int, Path>,
        groupBrushes: Map<Int, Brush>
    ) {
        fun DrawScope.drawSpeechBubbleAt(
            targetPoint: Offset,
            bubbleTextLayouts: Map<String, TextLayoutResult>,
            letter: String,
            color: Color,
        ) {
            val bubbleWidth = 40f
            val bubbleHeight = 40f
            val cornerRadius = 12f
            val arrowWidth = 12f
            val arrowHeight = 6f

            val topLeftX = targetPoint.x - (bubbleWidth / 2)
            val topLeftY = targetPoint.y - (bubbleHeight + arrowHeight + 23f)

            val layout = bubbleTextLayouts[letter]!!

            val bubblePath = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(left = 0f, top = 0f, right = bubbleWidth, bottom = bubbleHeight),
                        topLeft = CornerRadius(cornerRadius),
                        topRight = CornerRadius(cornerRadius),
                        bottomRight = CornerRadius(cornerRadius),
                        bottomLeft = CornerRadius(cornerRadius)
                    )
                )

                val centerX = bubbleWidth / 2
                moveTo(centerX - arrowWidth / 2, bubbleHeight)
                lineTo(centerX, bubbleHeight + arrowHeight)
                lineTo(centerX + arrowWidth / 2, bubbleHeight)
                close()
            }

            val textX = (bubbleWidth - layout.size.width) / 2
            val textY = (bubbleHeight - layout.size.height) / 2

            withTransform({
                translate(left = topLeftX, top = topLeftY)
            }) {
                drawPath(path = bubblePath, color = color)

                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(textX, textY)
                )
            }
        }

        fun zeroToOne(v: Float): Int = if (v.toInt() == 0) 1 else 0

        if (viewModel.currentStation.value.id == -1) { return }

        val station = graph.stations[viewModel.currentStation.value.id]!!

        if (station.transitGroup == 0) {
            val center = Offset(station.x, station.y)
            val path = stationPaths[station.id] ?: Path()
            val brush = stationBrushes[station.id] ?: SolidColor(Color.Gray)
            val w = 2.7f

            drawCircle(color = backgroundColor, radius = 6f, center = center)
            drawPath(path = path, brush = brush, style = Stroke(width = w))

            val layout = textLayouts[station.id]!!
            var x = station.x + station.label.x - zeroToOne(station.label.x)*layout.size.width / 2f
            if (station.label.x < 0) {x -= layout.size.width}
            var y = station.y + station.label.y - zeroToOne(station.label.y)*layout.size.height / 2f
            if (station.label.y < 0) {y -= layout.size.height}

            drawText(
                textLayoutResult = layout,
                color = stationTextColor,
                topLeft = Offset(
                    x = x,
                    y = y
                )
            )
        }
        else {
            val group = graph.transitGroups[station.transitGroup]!!
            val center = Offset(group.x, group.y)
            val path = groupPaths[group.id] ?: Path()
            val brush = groupBrushes[group.id] ?: SolidColor(Color.Gray)
            val w = 4.7f

            drawCircle(color = backgroundColor, radius = 11.3f, center = center)
            drawPath(path = path, brush = brush, style = Stroke(width = w))

            val layout = groupTextLayouts[group.id]!!
            var x = group.x + group.label.x - zeroToOne(group.label.x)*layout.size.width / 2f
            if (group.label.x < 0) {x -= layout.size.width}
            var y = group.y + group.label.y - zeroToOne(group.label.y)*layout.size.height / 2f
            if (group.label.y < 0) {y -= layout.size.height}

            drawText(
                textLayoutResult = layout,
                color = stationTextColor,
                topLeft = Offset(
                    x = x,
                    y = y
                )
            )
        }
        drawSpeechBubbleAt(Offset(station.x, station.y), bubbleTextLayouts, "A", graph.lines[station.lineNumber]?.color ?: Color.Transparent)
    }

    fun DrawScope.drawDim(
        alpha: Float = 0f,
        x: Float,
        y: Float
    ) {
        drawRect(
            color = backgroundColor,
            alpha = alpha,
            topLeft = Offset(-x, -y)
        )
    }

    val coroutineScope = rememberCoroutineScope()

// 1. Заменяем обычный State на Animatable для offset
    val offsetXAnimatable = remember { Animatable(0f) }
    val offsetYAnimatable = remember { Animatable(0f) }

// 2. Трекер скорости
    val velocityTracker = remember { VelocityTracker() }
    val density = LocalDensity.current
    val minFlingVelocityPx = with(density) { 400.dp.toPx() }


    val dimAlpha by animateFloatAsState(if (viewModel.currentStation.value.id != -1) 0.6f else 0f,
        label = ""
    )
    LaunchedEffect(viewModel.currentStation.value.id) {
        Log.i("tap", "animating to ${viewModel.currentStation.value.id}")
        if (viewModel.currentStation.value.id != -1) {
            val station = graph.stations[viewModel.currentStation.value.id]
            val targetX = (station?.x ?: offsetXAnimatable.value)
            val targetY = (station?.y ?: offsetYAnimatable.value)

            val targetOffset = Offset(targetX, targetY) * (-scale)

            launch { offsetXAnimatable.animateTo(
                targetOffset.x - 50f,
                animationSpec = tween(
                    durationMillis = 500,
                    easing = FastOutSlowInEasing
                )) }
            launch { offsetYAnimatable.animateTo(targetOffset.y - 250f,
                animationSpec = tween(
                    durationMillis = 500,
                    easing = FastOutSlowInEasing
                )) }
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .pointerInput(Unit) {

            // Виртуальная позиция для трекера скорости (чтобы избежать скачков при добавлении второго пальца)
            var panAccumulation = Offset.Zero

            fun turnMoveOn(event: PointerEvent, centroid: Offset){
                val zoomChange = event.calculateZoom()
                val panChange = event.calculatePan()

                val newScale = (scale * zoomChange).coerceIn(0.65f, 2f)
                val scaleChange = newScale / scale

                val canvasCenter = Offset(size.width / 2f + 50f, size.height / 2f + 250f)

                // Читаем текущее значение offset из Animatable
                val currentOffset = Offset(offsetXAnimatable.value, offsetYAnimatable.value)
                val focalPoint = centroid - canvasCenter - currentOffset
                val newOffset = currentOffset - focalPoint * (scaleChange - 1f) + panChange

                val contentWidth = contentSizePx.width * newScale
                val contentHeight = contentSizePx.height * newScale

                val maxX = (contentWidth - size.width).coerceAtLeast(0f) / 2f
                val maxY = (contentHeight - size.height).coerceAtLeast(0f) / 2f

                offsetXAnimatable.updateBounds(lowerBound = -maxX, upperBound = maxX)
                offsetYAnimatable.updateBounds(lowerBound = -maxY, upperBound = maxY)

                // 3. Мгновенно применяем новые координаты (без анимации)
                coroutineScope.launch {
                    offsetXAnimatable.snapTo(newOffset.x.coerceIn(-maxX, maxX))
                }
                coroutineScope.launch {
                    offsetYAnimatable.snapTo(newOffset.y.coerceIn(-maxY, maxY))
                }
                scale = newScale

                // 4. Записываем скорость
                panAccumulation += panChange
                velocityTracker.addPosition(
                    timeMillis = event.changes.first().uptimeMillis,
                    position = panAccumulation
                )

            }

            fun turnFlingOn(){
                val velocity = velocityTracker.calculateVelocity()
                val velocityOffset = Offset(velocity.x, velocity.y)

                // Пересчитываем финальные границы на основе текущего scale
                val finalContentWidth = contentSizePx.width * scale
                val finalContentHeight = contentSizePx.height * scale
                val maxX = (finalContentWidth - size.width).coerceAtLeast(0f) / 2f
                val maxY = (finalContentHeight - size.height).coerceAtLeast(0f) / 2f

                offsetXAnimatable.updateBounds(lowerBound = -maxX, upperBound = maxX)
                offsetYAnimatable.updateBounds(lowerBound = -maxY, upperBound = maxY)

                val decay = exponentialDecay<Float>(
                    frictionMultiplier = 1f,
                    absVelocityThreshold = 50.0f
                )

                if (velocityOffset.getDistance() > minFlingVelocityPx) {
                    coroutineScope.launch {
                        offsetXAnimatable.animateDecay(velocity.x, decay)
                    }
                    coroutineScope.launch {
                        offsetYAnimatable.animateDecay(velocity.y, decay)
                    }
                }
            }

            awaitEachGesture {
                val touchSlop = 3f
                val touchTime = 500
                val firstDown = awaitFirstDown(requireUnconsumed = false)
                var isTapCandidate = true
                val startTime = firstDown.uptimeMillis

                // Останавливаем текущую анимацию Fling, если пользователь снова коснулся экрана
                coroutineScope.launch { offsetXAnimatable.stop(); offsetYAnimatable.stop() }
                velocityTracker.resetTracking()

                do {
                    val event = awaitPointerEvent()
                    val centroid = event.calculateCentroid()

                    if (centroid != Offset.Unspecified) {
                        val deltaMove = Offset(firstDown.position.x - centroid.x, firstDown.position.y - centroid.y)
                        val currentTime = event.changes.first().uptimeMillis
                        if (isTapCandidate && (deltaMove.getDistance() > touchSlop)) {
                            isTapCandidate = false
                            Log.i("tap", "not tapped")
                        }
                        if (isTapCandidate && (currentTime - startTime > touchTime)){
                            isTapCandidate = false
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            Log.i("tap", "long tap")
                        }
                        if (!isTapCandidate){ turnMoveOn(event, centroid) }
                    }

                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })

                if (isTapCandidate){
                    val touchDownOffset = Offset(
                        (firstDown.position.x - (size.width / 2f + offsetXAnimatable.value + 50f))/scale,
                        (firstDown.position.y - (size.height / 2f + offsetYAnimatable.value + 250f))/scale
                    )
                    viewModel.handleTap(touchDownOffset.x, touchDownOffset.y)
                }
                else { turnFlingOn() }
            }
        }
    ) {
        withTransform({
            translate(
                left = size.width / 2f + offsetXAnimatable.value + 50f,
                top = size.height / 2f + offsetYAnimatable.value + 250f
            )
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            drawConnections(graph, backgroundColor)
            drawStations(graph, stationPaths, stationBrushes, backgroundColor)
            drawTransitGroups(graph, groupPaths, groupBrushes, backgroundColor)
            drawLabels(graph, textLayouts, groupTextLayouts, stationTextColor)
            drawDim(dimAlpha, size.width+50f, size.height+250f)
            drawCurrent(graph, stationPaths, stationBrushes, groupPaths, groupBrushes)
        }
    }
}
