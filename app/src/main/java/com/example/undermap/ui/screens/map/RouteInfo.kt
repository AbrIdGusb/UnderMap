package com.example.undermap.ui.screens.map

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.sp
import com.example.undermap.ui.models.LineIcon
import com.example.undermap.ui.models.MapLine
import com.example.undermap.ui.models.MapStation
import com.example.undermap.ui.models.MapRoute
import com.example.undermap.ui.models.RouteLineSpec
import com.example.undermap.ui.theme.AppColors
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.max

enum class RouteInfoMode { Normal, Expanded }

private val CollapsedHeight = 60.dp
private const val ExpandedFraction = 0.6f
private const val FlingVelocityThreshold = 600f

private val SheetTopRadius = 20.dp
private const val ENTER_DURATION_MS = 350
private const val EXIT_DURATION_MS = 220
private const val SETTLE_DURATION_MS = 300

private val LineIconSize = 24.dp
private const val IconUnit = 100f // условный размер path иконки, дальше масштабируется
private val RingRadius = 4.5.dp
private val TailRadius = 7.dp
private val RingStroke = 3.dp // то же отношение, что в StationCircleIcon
private val ConnectorLength = 54.dp
private val ConnectorLineLength = 12.dp
private val DotRadius = 1.5.dp
private val DotSpacing = 6.dp

// ───────────── RouteInfo: stateful, доступ к данным ─────────────

@Composable
fun RouteInfo(
    route: MapRoute?,
    lines: Map<Int, MapLine>,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by rememberSaveable { mutableStateOf(RouteInfoMode.Normal) }

    BackHandler(enabled = route != null) {
        onBackClick()
    }

    // последний непустой маршрут, чтобы контент не пропадал раньше exit-анимации
    val shownRoute = remember { mutableStateOf<MapRoute?>(null) }
    if (route != null) shownRoute.value = route

    LaunchedEffect(route == null) {
        if (route == null) mode = RouteInfoMode.Normal
    }

    val lineIcons = rememberLineIcons(lines)

    RouteInfoShell(
        visible = route != null,
        mode = mode,
        onModeChange = { mode = it },
        modifier = modifier,
    ) { currentMode ->
        shownRoute.value?.let {
            RouteInfoContent(route = it, lineIcons = lineIcons, lines = lines, mode = currentMode)
        }
    }
}

// ───────────── Shell: stateless, анимация + шторка ─────────────

@Composable
fun RouteInfoShell(
    visible: Boolean,
    mode: RouteInfoMode,
    onModeChange: (RouteInfoMode) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (RouteInfoMode) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()
        val currentOnModeChange by rememberUpdatedState(onModeChange)

        // шторка уходит под nav bar, поэтому его высота входит в общую
        val navBarPx = WindowInsets.navigationBars.getBottom(density).toFloat()
        val collapsedPx = with(density) { CollapsedHeight.toPx() } + navBarPx
        val expandedPx = maxOf(constraints.maxHeight * ExpandedFraction, collapsedPx)

        fun heightFor(m: RouteInfoMode) =
            if (m == RouteInfoMode.Expanded) expandedPx else collapsedPx

        val sheetHeight = remember { Animatable(heightFor(mode)) }

        LaunchedEffect(mode, collapsedPx, expandedPx) {
            sheetHeight.animateTo(
                heightFor(mode),
                tween(SETTLE_DURATION_MS, easing = FastOutSlowInEasing),
            )
        }

        fun targetFor(velocity: Float, height: Float): RouteInfoMode = when {
            velocity < -FlingVelocityThreshold -> RouteInfoMode.Expanded
            velocity > FlingVelocityThreshold -> RouteInfoMode.Normal
            height > (collapsedPx + expandedPx) / 2 -> RouteInfoMode.Expanded
            else -> RouteInfoMode.Normal
        }

        fun settleTo(target: RouteInfoMode) {
            scope.launch {
                sheetHeight.animateTo(
                    heightFor(target),
                    tween(SETTLE_DURATION_MS, easing = FastOutSlowInEasing),
                )
            }
            currentOnModeChange(target)
        }

        val dragState = rememberDraggableState { delta ->
            scope.launch {
                sheetHeight.snapTo((sheetHeight.value - delta).coerceIn(collapsedPx, expandedPx))
            }
        }

        // Nested scroll: свайп вверх сначала растит шторку, потом скроллит список;
        // свайп вниз сначала скроллит список до верха, остаток сжимает шторку.
        val heightRequests = remember { Channel<Float>(Channel.CONFLATED) }
        LaunchedEffect(heightRequests) {
            for (h in heightRequests) sheetHeight.snapTo(h)
        }

        val nestedScrollConnection = remember(collapsedPx, expandedPx) {
            object : NestedScrollConnection {
                // текущая высота в рамках жеста, -1 = жест еще не начался
                private var tracked = -1f

                private fun current(): Float {
                    if (tracked < 0f) tracked = sheetHeight.value
                    return tracked
                }

                private fun push(h: Float) {
                    tracked = h
                    heightRequests.trySend(h)
                }

                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val dy = available.y
                    if (dy >= 0f) return Offset.Zero
                    val cur = current()
                    if (cur >= expandedPx) return Offset.Zero

                    val next = (cur - dy).coerceAtMost(expandedPx)
                    push(next)
                    return Offset(0f, -(next - cur))
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    val dy = available.y
                    if (dy <= 0f || source == NestedScrollSource.Fling) return Offset.Zero
                    val cur = current()
                    if (cur <= collapsedPx) return Offset.Zero

                    val next = (cur - dy).coerceAtLeast(collapsedPx)
                    push(next)
                    return Offset(0f, cur - next)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val cur = tracked
                    tracked = -1f
                    // шторка в крайнем верхнем положении - пусть список флингуется сам
                    if (cur < 0f || cur >= expandedPx - 1f) return Velocity.Zero

                    settleTo(targetFor(available.y, cur))
                    return available
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    // список долистало до верха, а скорость вниз осталась
//                    if (available.y > FlingVelocityThreshold && sheetHeight.value > collapsedPx + 1f) {
//                        settleTo(RouteInfoMode.Normal)
//                        return available
//                    }
                    return Velocity.Zero
                }
            }
        }

        val shape = remember {
            RoundedCornerShape(topStart = SheetTopRadius, topEnd = SheetTopRadius)
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(ENTER_DURATION_MS, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(EXIT_DURATION_MS, easing = FastOutSlowInEasing)) { it },
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 550.dp)
                    .fillMaxWidth()
                    .height(with(density) { sheetHeight.value.toDp() })
                    .clip(shape)
                    .background(AppColors.current.shallowBackColor)
                    // не пропускаем тапы на карту под шторкой
                    .pointerInput(Unit) { detectTapGestures { } }
                    .nestedScroll(nestedScrollConnection)
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity ->
                            settleTo(targetFor(velocity, sheetHeight.value))
                        },
                    ),
            ) {
                DragHandle(Modifier.align(Alignment.TopCenter))
                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                    content(mode)
                }
            }
        }
    }
}

@Composable
private fun DragHandle(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .padding(top = 8.dp)
                .size(width = 36.dp, height = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(AppColors.current.accentColor),
        )
    }
}

// ───────────── Content: stateless, только отрисовка ─────────────

private class RouteSegment(
    val icon: LineIcon,
    val lineName: String,
    val stations: List<MapStation>,
)

// подряд идущие станции одной линии образуют сегмент
private fun buildSegments(
    stations: List<MapStation>,
    lineIcons: Map<Int, LineIcon>,
    lines: Map<Int, MapLine>,
): List<RouteSegment> {
    val result = mutableListOf<RouteSegment>()
    var current = mutableListOf<MapStation>()

    fun flush() {
        val first = current.firstOrNull() ?: return
        val icon = lineIcons[first.lineNumber]
        if (icon != null) {
            result.add(RouteSegment(icon, lines[first.lineNumber]?.name.orEmpty(), current.toList()))
        }
        current = mutableListOf()
    }

    for (station in stations) {
        if (current.isNotEmpty() && current.last().lineNumber != station.lineNumber) flush()
        current.add(station)
    }
    flush()
    return result
}

// TODO: проверь, какая из directions соответствует росту id - я предположил, что second
private fun RouteSegment.towards(): String? {
    if (stations.size < 2) return null
    val forward = stations[1].id > stations[0].id
    val directions = stations[0].directions
    return if (forward) directions.second else directions.first
}

@Composable
fun RouteInfoContent(
    route: MapRoute,
    lineIcons: Map<Int, LineIcon>,
    lines: Map<Int, MapLine>,
    mode: RouteInfoMode,
    modifier: Modifier = Modifier,
) {
    val segments = remember(route, lineIcons, lines) {
        buildSegments(route.stations, lineIcons, lines)
    }
    val icons = remember(segments) { segments.map { it.icon } }
    // хвостик у последней линии, если маршрут не заканчивается на пересадочной станции
    val showTail = route.stations.lastOrNull()?.transitGroup == null

    when (mode) {
        RouteInfoMode.Normal -> RouteInfoCompact(
            timeMins = route.timeMins,
            icons = icons,
            showTail = showTail,
            modifier = modifier,
        )
        RouteInfoMode.Expanded -> RouteInfoExpanded(
            segments = segments,
            modifier = modifier,
        )
    }
}

// ───────────── Compact ─────────────

@Composable
private fun RouteInfoCompact(
    timeMins: Int,
    icons: List<LineIcon>,
    showTail: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "$timeMins min",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = AppColors.current.textLightColor,
        )

        RouteLineChain(
            icons = icons,
            showTail = showTail,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
}

// иконки линий, между ними коннекты, в конце опциональный хвостик
@Composable
private fun RouteLineChain(
    icons: List<LineIcon>,
    showTail: Boolean,
    modifier: Modifier = Modifier,
) {
    if (icons.isEmpty()) return

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icons.forEachIndexed { i, icon ->
            if (i > 0) {
                LineConnector(from = icons[i - 1].brush.value, length = ConnectorLength)
            }
            LineIconBadge(icon)
        }
        if (showTail) LineTail(color = icons.last().brush.value)
    }
}

// короткая линия + кольцо радиуса R/2, возвращает правый край кольца
private fun DrawScope.drawConnectorHead(color: Color, cy: Float): Float {
    val stroke = RingStroke.toPx()
    val smallR = RingRadius.toPx()
    val ringCx = ConnectorLineLength.toPx() + smallR

    drawLine(
        color = color,
        start = Offset(0f, cy),
        end = Offset(ringCx - smallR, cy),
        strokeWidth = stroke,
    )
    drawCircle(
        color = color,
        radius = smallR,
        center = Offset(ringCx, cy),
        style = Stroke(width = stroke),
    )
    return ringCx + smallR + stroke / 2f
}

// хвостик без точек
@Composable
private fun LineTail(color: Color) {
    Box(
        modifier = Modifier
            .width(ConnectorLineLength + RingRadius + RingStroke / 2)
            .height(LineIconSize)
            .drawBehind { drawConnectorHead(color, size.height / 2f) },
    )
}

// хвостик -> пробел -> три серые точки -> такой же пробел
@Composable
private fun LineConnector(
    from: Color,
    length: Dp,
) {
    Box(
        modifier = Modifier
            .width(length)
            .height(LineIconSize)
            .drawBehind {
                val cy = size.height / 2f
                val ringEnd = drawConnectorHead(from, cy)

                val dotR = DotRadius.toPx()
                val spacing = DotSpacing.toPx()
                val clusterWidth = spacing * 2f + dotR * 2f
                val gap = ((size.width - ringEnd - clusterWidth) / 2f).coerceAtLeast(0f)
                val firstCx = ringEnd + gap + dotR

                repeat(3) { i ->
                    drawCircle(
                        color = Color.Gray,
                        radius = dotR,
                        center = Offset(firstCx + spacing * i, cy),
                    )
                }
            },
    )
}

// LineIcon (path + цифра) вписывается в квадрат size
@Composable
private fun LineIconBadge(icon: LineIcon, size: Dp = LineIconSize) {
    Box(
        modifier = Modifier
            .size(size)
            .drawBehind {
                val b = icon.path.getBounds()
                val side = max(b.width, b.height)
                if (side <= 0f) return@drawBehind
                val s = this.size.width / side

                withTransform({
                    translate((this.size.width - b.width * s) / 2f, (this.size.height - b.height * s) / 2f)
                    scale(s, s, Offset.Zero)
                    translate(-b.left, -b.top)
                }) {
                    drawPath(icon.path, icon.brush)
                    drawText(icon.textLayout, topLeft = icon.textOffset)
                }
            },
    )
}

// ───────────── Expanded: вертикальный таймлайн ─────────────

private val TimelineWidth = 40.dp   // колонка с маркерами
private val TimelineGap = 12.dp     // между колонкой и текстом
private val MarkerRowHeight = 26.dp // высота строки с маркером (иконка линии / кольцо)

private enum class TimelineMarker { None, Ring, GrayRing, Dot, SmallDot, WalkDots }

@Composable
private fun RouteInfoExpanded(
    segments: List<RouteSegment>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 18.dp),
    ) {
        item(key = "enter") {
            TimelineRow(cell = { TimelineCell(Color.Gray, TimelineMarker.GrayRing) }) {
                MarkerLabel("Enter")
            }
        }

        segments.forEachIndexed { i, segment ->
            item(key = "link_$i") {
                if (i == 0) WalkGapRow() else TransferRow()
            }
            item(key = "segment_$i") {
                SegmentBlock(segment)
            }
        }

        item(key = "exit_gap") { WalkGapRow() }
        item(key = "exit") {
            TimelineRow(cell = { TimelineCell(Color.Gray, TimelineMarker.GrayRing) }) {
                MarkerLabel("Exit the station")
            }
        }
    }
}

@Composable
private fun SegmentBlock(segment: RouteSegment) {
    val color = segment.icon.brush.value
    val stations = segment.stations
    val hasLine = stations.size > 1
    val middle = remember(stations) { stations.drop(1).dropLast(1) }
    val towards = remember(segment) { segment.towards() }
    var showMiddle by rememberSaveable { mutableStateOf(false) }

    Column {
        // первая станция сегмента + иконка линии
        TimelineRow(
            cell = { TimelineCell(color, TimelineMarker.None, lineBelow = hasLine, icon = segment.icon) },
        ) {
            MarkerLabel(stations.first().label.text)
        }

        if (hasLine && segment.lineName.isNotEmpty()) {
            TimelineRow(cell = { TimelineCell(color, TimelineMarker.None, lineAbove = true, lineBelow = true) }) {
                Text(
                    text = segment.lineName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.current.textLightColor,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        if (hasLine && towards != null) {
            TimelineRow(cell = { TimelineCell(color, TimelineMarker.None, lineAbove = true, lineBelow = true) }) {
                Text(
                    text = "Towards $towards",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.current.textWarmColor,
                    modifier = Modifier.padding(top = 14.dp, bottom = 14.dp),
                )
            }
        }

        // чип "N stations": линия прерывается, вместо нее точка
        if (middle.isNotEmpty()) {
            TimelineRow(cell = { TimelineCell(color, TimelineMarker.Dot, centered = true) }) {
                StationsChip(
                    count = middle.size,
                    expanded = showMiddle,
                    onClick = { showMiddle = !showMiddle },
                )
            }

            if (showMiddle) {
                middle.forEach { station ->
                    TimelineRow(
                        cell = {
                            TimelineCell(color, TimelineMarker.SmallDot, lineAbove = true, lineBelow = true)
                        },
                    ) {
                        MarkerLabel(station.label.text, secondary = true)
                    }
                }
            }
        }

        // последняя станция сегмента
        if (hasLine) {
            TimelineRow(cell = { TimelineCell(color, TimelineMarker.Ring, lineAbove = true) }) {
                MarkerLabel(stations.last().label.text)
            }
        }
    }
}

@Composable
private fun WalkGapRow() {
    TimelineRow(cell = { TimelineCell(Color.Gray, TimelineMarker.WalkDots, centered = true) }) {
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun TransferRow() {
    TimelineRow(cell = { TimelineCell(Color.Gray, TimelineMarker.WalkDots, centered = true) }) {
        Box(Modifier.height(44.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                text = "Transfer",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Normal,
                color = AppColors.current.accentColor,
            )
        }
    }
}

// строка таймлайна: слева колонка маркеров на всю высоту строки, справа контент
@Composable
private fun TimelineRow(
    cell: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(TimelineGap),
    ) {
        cell()
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun MarkerLabel(text: String, secondary: Boolean = false) {
    Box(Modifier.height(MarkerRowHeight), contentAlignment = Alignment.CenterStart) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (secondary) FontWeight.Normal else FontWeight.SemiBold,
            color = if (secondary) AppColors.current.textWarmColor else AppColors.current.textLightColor,
        )
    }
}

@Composable
private fun StationsChip(
    count: Int,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(AppColors.current.deepBackColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (count == 1) "1 station" else "$count stations",
            color = AppColors.current.textColdColor,
            fontSize = 14.sp,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (expanded) "▴" else "▾",
            color = AppColors.current.textColdColor,
            fontSize = 12.sp,
        )
    }
}

// колонка маркеров: вертикальная линия сверху/снизу от центра маркера + сам маркер
@Composable
private fun TimelineCell(
    color: Color,
    marker: TimelineMarker,
    lineAbove: Boolean = false,
    lineBelow: Boolean = false,
    centered: Boolean = false,
    icon: LineIcon? = null,
) {
    Box(
        modifier = Modifier
            .width(TimelineWidth)
            .fillMaxHeight()
            .drawBehind {
                val cx = size.width / 2f
                val cy = if (centered) size.height / 2f else MarkerRowHeight.toPx() / 2f
                val stroke = RingStroke.toPx()
                val ringR = TailRadius.toPx()
                // у кольца линия упирается в обводку, а не заходит внутрь
                val lineEndY = if (marker == TimelineMarker.Ring) cy - ringR else cy

                if (lineAbove) {
                    drawLine(color = color, start = Offset(cx, 0f), end = Offset(cx, lineEndY), strokeWidth = stroke, cap = StrokeCap.Round)
                }
                if (lineBelow) {
                    drawLine(color = color, start = Offset(cx, cy), end = Offset(cx, size.height), strokeWidth = stroke)
                }

                when (marker) {
                    TimelineMarker.Ring, TimelineMarker.GrayRing -> drawCircle(
                        color = if (marker == TimelineMarker.GrayRing) Color.Gray else color,
                        radius = ringR,
                        center = Offset(cx, cy),
                        style = Stroke(width = RingStroke.toPx()),
                    )
                    TimelineMarker.Dot -> drawCircle(color, radius = 3.dp.toPx(), center = Offset(cx, cy))
                    TimelineMarker.SmallDot -> drawCircle(color, radius = 2.dp.toPx(), center = Offset(cx, cy))
                    TimelineMarker.WalkDots -> repeat(3) { i ->
                        drawCircle(
                            color = Color.Gray,
                            radius = DotRadius.toPx(),
                            center = Offset(cx, cy + (i - 1) * DotSpacing.toPx()),
                        )
                    }
                    TimelineMarker.None -> Unit
                }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        if (icon != null) LineIconBadge(icon, MarkerRowHeight)
    }
}

// ───────────── Построение LineIcon из MapLine ─────────────

@Composable
private fun rememberLineIcons(lines: Map<Int, MapLine>): Map<Int, LineIcon> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val textStyle = MaterialTheme.typography.headlineLarge
    val textColor = AppColors.current.deepBackColor
    return remember(lines, measurer, density, textStyle, textColor) {
        lines.mapValues { (_, line) -> buildLineIcon(line, measurer, density, textStyle, textColor) }
    }
}

private fun buildLineIcon(
    line: MapLine,
    measurer: TextMeasurer,
    density: Density,
    baseStyle: TextStyle,
    textColor: Color,
): LineIcon {
    val layout = measurer.measure(
        text = line.number.toString(),
        // шрифт и начертание из headlineLarge, размер подгоняется под круг IconUnit
        style = baseStyle.copy(
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = with(density) { (IconUnit * 0.55f).toSp() },
            lineHeight = TextUnit.Unspecified,
        ),
    )
    return LineIcon(
        number = line.number,
        path = Path().apply { addOval(Rect(0f, 0f, IconUnit, IconUnit)) },
        brush = SolidColor(line.color),
        textLayout = layout,
        textOffset = Offset(
            (IconUnit - layout.size.width) / 2f,
            (IconUnit - layout.size.height) / 2f,
        ),
    )
}