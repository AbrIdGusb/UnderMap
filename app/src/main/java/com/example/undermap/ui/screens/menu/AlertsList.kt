package com.example.undermap.ui.screens.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.undermap.domain.models.Alert
import com.example.undermap.ui.models.MapGraphCache
import com.example.undermap.ui.models.MapLine
import com.example.undermap.ui.theme.AppColors
import com.example.undermap.ui.viewmodels.MapViewModel
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Верхний "матовый" блок с алертами.
 *
 * ВАЖНО про блюр: Modifier.blur (API 31+) блюрит только то, что нарисовано
 * ВНУТРИ этого же composable-поддерева. Он не блюрит контент, который лежит
 * ниже в дереве (например, карту под этим Box), если она не является частью
 * той же иерархии. Если тебе нужен настоящий "backdrop blur" сквозь карту -
 * потребуется либо рисовать карту и этот блок в одном graphicsLayer с общим
 * RenderNode, либо использовать библиотеку Haze. Здесь реализован
 * классический вариант: полупрозрачная "стеклянная" подложка + блюр,
 * что даёт корректный эффект матового стекла, если под ним есть контент.
 */

enum class AlertListValue { Hidden, Shown }

private const val SHOW_DURATION_MS = 350
private const val HIDE_DURATION_MS = 250

private const val HEIGHT_FRACTURE = 0.55f

/**
 * Состояние появления/скрытия [AlertList] - по аналогии с SearchCurtainState:
 * логическое состояние (Hidden/Shown) отделено от анимационной величины
 * (offsetX), и оба защищены transitionToken'ом от гонки, если show()/hide()
 * вызовут друг друга до того как предыдущий переход доиграл.
 */
@Stable
class AlertListState(initialValue: AlertListValue = AlertListValue.Shown) {

    var currentValue by mutableStateOf(initialValue)
        private set

    internal val offsetX = Animatable(0f)

    // Ширина контейнера в px, известна только после первого onSizeChanged.
    // mutableStateOf - чтение реагирует и на recomposition (alpha-гейт),
    // и на snapshotFlow внутри show() независимо от recomposition.
    internal var containerWidthPx: Float by mutableStateOf(0f)
        private set

    internal fun updateContainerWidth(widthPx: Float) {
        if (widthPx > 0f) containerWidthPx = widthPx
    }

    private var transitionToken = 0

    // ВАЖНО: isVisible НЕ зависит от containerWidthPx. Раньше зависимость
    // была здесь, из-за чего получался замкнутый круг: Box с onSizeChanged
    // не композился, пока ширина неизвестна, а ширина не могла стать
    // известной, пока Box не скомпозится. На первом запуске это приводило
    // к "анимации из 0 в 0" - offsetX.isRunning мелькал на кадр, элементы
    // просто появлялись без видимого слайда. Сокрытие до измерения теперь
    // делается через alpha в AlertListShell, а не через отсутствие в дереве.
    val isVisible: Boolean by derivedStateOf {
        currentValue == AlertListValue.Shown || offsetX.isRunning
    }

    /** Выезд слева направо на исходную позицию (offsetX -> 0). */
    suspend fun show() {
        val myToken = ++transitionToken
        currentValue = AlertListValue.Shown

        offsetX.stop()
        if (myToken != transitionToken) return

        // Если ширина ещё не измерена (самый первый вызов после запуска
        // приложения) - дожидаемся реального onSizeChanged через
        // snapshotFlow, а не читаем containerWidthPx синхронно. Именно
        // синхронное чтение нуля здесь и было причиной бага: стартовая
        // позиция считалась как -0f вместо -containerWidthPx.
        if (containerWidthPx <= 0f) {
            snapshotFlow { containerWidthPx }.first { it > 0f }
        }
        if (myToken != transitionToken) return

        offsetX.snapTo(-containerWidthPx)
        if (myToken != transitionToken) return

        offsetX.animateTo(0f, tween(SHOW_DURATION_MS, easing = FastOutSlowInEasing))
    }

    /** Уезд обратно влево за пределы экрана. */
    suspend fun hide() {
        ++transitionToken
        currentValue = AlertListValue.Hidden

        val target = if (containerWidthPx > 0f) -containerWidthPx else -2000f
        offsetX.animateTo(target, tween(HIDE_DURATION_MS, easing = FastOutSlowInEasing))
    }
}

@Composable
fun rememberAlertListState(
    initialValue: AlertListValue = AlertListValue.Shown,
): AlertListState = remember { AlertListState(initialValue) }

/**
 * Корневой компонент. Занимает всю ширину и 40% высоты экрана,
 * приклеен к верху. Появление/скрытие управляется через [state] - по
 * умолчанию сразу видим, но можно держать компонент в дереве постоянно и
 * дёргать state.show()/state.hide() (например, из coroutineScope.launch
 * { ... }), тогда блок будет выезжать слева при появлении новых алертов.
 */

@Composable
fun AlertList(
    mapViewModel: MapViewModel = viewModel(),
    hazeState: HazeState,
    allLines: Collection<MapLine>,
) {
    val scope = rememberCoroutineScope()
    val alertListState = rememberAlertListState(initialValue = AlertListValue.Hidden)

    val isAlertsVisible by mapViewModel.alertsVisible
    val alerts by mapViewModel.alerts.collectAsStateWithLifecycle()
    val onLinePressed: (LineAlertsUiModel) -> Unit = { _ ->
        mapViewModel.setAlertsVisible(false)
    }

    LaunchedEffect(isAlertsVisible) {
        if (isAlertsVisible) {
            alertListState.show()
        } else if (alertListState.currentValue == AlertListValue.Shown) {
            alertListState.hide()
        }
    }

    AlertListShell(
        scope = scope,
        state = alertListState,
        onDismissRequest = { mapViewModel.setAlertsVisible(false) },
        hazeState = hazeState
    ) {
        AlertListContent(
            alerts = alerts,
            allLines = allLines,
            cardColor = AppColors.current.shallowBackColor,
            cardTextColor = AppColors.current.textColdColor,
            cardBorderColor = AppColors.current.accentColor,
            modifier = Modifier.fillMaxSize(),
            onLinePressed = onLinePressed
        )
    }
}

@Composable
fun AlertListShell(
    hazeState: HazeState,
    scope: CoroutineScope,
    modifier: Modifier = Modifier,
    state: AlertListState = rememberAlertListState(),
    onDismissRequest: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    if (!state.isVisible) {
        return
    }

    BackHandler(enabled = state.currentValue == AlertListValue.Shown) {
        scope.launch { state.hide() }
        onDismissRequest()
    }

    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp) // Ваша форма при необходимости

    val maskBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.Black,
                0.65f to Color.Black,
                1f to Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(HEIGHT_FRACTURE)
            .onSizeChanged { size -> state.updateContainerWidth(size.width.toFloat()) }
            .graphicsLayer {
                // Прячем весь блок целиком, пока ширина не измерена -
                // без выкидывания из дерева, чтобы onSizeChanged успел
                // отработать. Как только containerWidthPx > 0, эта alpha
                // больше не меняется (measure происходит один раз).
                alpha = if (state.containerWidthPx > 0f) 1f else 0f
            }
    ) {
        // Слой матового стекла: только альфа (затухание к краю), без сдвига
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (state.containerWidthPx > 0f) {
                        (1f - kotlin.math.abs(state.offsetX.value) / state.containerWidthPx)
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                }
                .hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = AppColors.current.bkgColor,
                        tints = listOf(HazeTint(Color.Black.copy(alpha = 0.1f))),
                        blurRadius = 20.dp,
                        noiseFactor = 0.15f,
                        fallbackTint = HazeTint(Color.Black.copy(alpha = 0.6f)) // на API < 31, где блюра нет
                    )
                ) {
                    inputScale = HazeInputScale.Auto
                    mask = maskBrush
                }
        )

        // Контент: сдвиг (translationX) + затухание только нижних 20 dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = state.offsetX.value
                    // Offscreen нужен, чтобы DstIn применялся только к контенту,
                    // а не к тому, что нарисовано под ним
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    val fadePx = 20.dp.toPx()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Black,
                                1f to Color.Transparent
                            ),
                            startY = size.height - fadePx,
                            endY = size.height
                        ),
                        topLeft = Offset(0f, size.height - fadePx),
                        size = Size(size.width, fadePx),
                        blendMode = BlendMode.DstIn
                    )
                },
            content = content
        )
    }
}

// ---------------------------------------------------------------------
// Контентная часть: отображение по UI-моделям (AlertUiModels.kt).
// ---------------------------------------------------------------------

/**
 * Скроллируемый список секций по типу алерта, внутри каждой секции -
 * строки по линиям (одна строка на линию, у которой есть алерты этого
 * типа). Линии без алертов не рисуются. Группировка/маппинг из домена
 * в UI-модели делает buildAlertSections - эта функция только рисует
 * уже готовую структуру.
 *
 * [allLines] - линии графа метро (MapGraphCache.mapGraph.lines.values);
 * порядок отображения - порядок элементов коллекции.
 * [typeLabel] - резолвер человекочитаемого названия типа алерта;
 * передай сюда реальный источник (string-ресурсы), когда будет готов.
 */
@Composable
fun AlertListContent(
    alerts: List<Alert>,
    allLines: Collection<MapLine>,
    typeLabel: (Int) -> String = ::defaultAlertTypeLabel,
    modifier: Modifier = Modifier,
    cardColor: Color,
    cardBorderColor: Color = Color.Unspecified,
    cardTextColor: Color = Color.Unspecified,
    onLinePressed: (LineAlertsUiModel) -> Unit = {},
) {
    val sections = remember(alerts, allLines) {
        buildAlertSections(alerts, allLines, typeLabel)
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        sections.forEach { section ->
            item(key = "header_${section.type}") {
                AlertsBlockHeader(label = section.typeLabel)
            }
            item(key = "block_${section.type}") {
                AlertsBlockCard(
                    lines = section.lines,
                    cardColor = cardColor,
                    cardTextColor = cardTextColor,
                    cardBorderColor = cardBorderColor,
                    onLinePressed = onLinePressed
                )
            }
        }
    }
}

/** Заголовок группы - надпись на прозрачном фоне. */
@Composable
private fun AlertsBlockHeader(label: String) {
    Text(
        text = label,
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
    )
}

/**
 * Единая карточка блока: закруглённый прямоугольник с фоном/бордером
 * (тот же стиль, что раньше был у отдельной строки-алерты), внутри
 * которого построчно идут линии этого типа. Между строками - тонкий
 * разделитель, сами строки без собственного фона/бордера.
 *
 * Клик по строке линии её раскрывает/сворачивает: под строкой появляется
 * список [SingleAlert] по всем алертам этой линии (summary.alerts).
 * Раскрыта одновременно максимум одна строка в блоке - если нужно
 * разрешить несколько сразу, замени expandedIndex (Int?) на
 * remember { mutableStateListOf<Int>() } / mutableStateOf(Set<Int>()).
 */
@Composable
private fun AlertsBlockCard(
    lines: List<LineAlertsUiModel>,
    cardColor: Color,
    cardTextColor: Color,
    cardBorderColor: Color,
    onLinePressed: (LineAlertsUiModel) -> Unit,
) {
    var expandedIndex by remember(lines) { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (cardColor == Color.Unspecified) Color.Black else cardColor)
            .border(width = 1.dp, color = cardBorderColor, shape = RoundedCornerShape(12.dp))
    ) {
        lines.forEachIndexed { index, lineSummary ->
            val isExpanded = expandedIndex == index

            LineAlertsRow(
                summary = lineSummary,
                textColor = cardTextColor,
                expanded = isExpanded,
                onPressed = {
                    expandedIndex = if (isExpanded) null else index
                }
            )

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(140)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    lineSummary.alerts.forEach { alert ->
                        SingleAlert(
                            alert = alert,
                            textColor = cardTextColor,
                            accentColor = lineSummary.lineColor,
                            cardColor = AppColors.current.deepBackColor,
                        )
                    }
                }
            }

            if (index != lines.lastIndex) {
                HorizontalDivider(
                    color = cardTextColor.copy(alpha = 0.15f),
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }
    }
}

/**
 * Строка сводки по линии внутри AlertsBlockCard: круглая иконка-заглушка
 * в цвете линии, название линии, справа - количество алертов и шеврон,
 * который поворачивается на 180° при раскрытии. Без собственного
 * фона/бордера/скругления - их несёт родительская карточка.
 */
@Composable
private fun LineAlertsRow(
    summary: LineAlertsUiModel,
    textColor: Color,
    expanded: Boolean,
    onPressed: () -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "chevronRotation"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPressed)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Иконка линии - цветной кружок.
        Box(
            modifier = Modifier
                .size(20.dp)
                .drawBehind {
                    drawCircle(
                        color = summary.lineColor,
                        radius = 8.dp.toPx(),
                        style = Stroke(width = 3.47.dp.toPx()),
                    )
                },
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = summary.lineLabel,
            color = textColor,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = "${summary.count} alert${if (summary.count == 1) "" else "s"}",
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )

        Spacer(modifier = Modifier.width(10.dp))

        Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = if (expanded) "Свернуть" else "Развернуть",
            tint = textColor.copy(alpha = 0.7f),
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer { rotationZ = chevronRotation }
        )
    }
}

private val periodDateFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

private fun formatAlertPeriod(from: LocalDateTime, to: LocalDateTime): String =
    if (from.toLocalDate() == to.toLocalDate()) {
        from.format(periodDateFormatter)
    } else {
        "${from.format(periodDateFormatter)} - ${to.format(periodDateFormatter)}"
    }

/**
 * Один алерт внутри раскрытого блока линии: своя карточка.
 * Сверху - заголовок (без переноса строки) и период справа от него.
 * Ниже - начальная/конечная станция (два кольца, соединённые отрезком
 * в цвете линии) и круглая кнопка-шеврон по центру этой строки.
 * Клик по карточке разворачивает описание снизу.
 *
 * ВНИМАНИЕ: alert.header / alert.stopEnds / alert.content / activeFrom /
 * activeTo - поля из AlertUiModel (см. AlertUiModels.kt). Имена станций
 * резолвятся через MapGraphCache по id из stopEnds.
 */
@Composable
private fun SingleAlert(
    alert: AlertUiModel,
    textColor: Color,
    accentColor: Color,
    cardColor: Color,
    modifier: Modifier = Modifier,
) {
    var isExpanded by remember(alert.id) { mutableStateOf(false) }

    val fromName = remember(alert.stopEnds) {
        MapGraphCache.mapGraph.stations[alert.stopEnds.first]?.label?.text
    }
    val toName = remember(alert.stopEnds) {
        MapGraphCache.mapGraph.stations[alert.stopEnds.second]?.label?.text
    }
    val period = remember(alert.activeFrom, alert.activeTo) {
        formatAlertPeriod(alert.activeFrom, alert.activeTo)
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "alertChevronRotation"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .border(width = 1.dp, color = textColor.copy(alpha = 0.08f), shape = RoundedCornerShape(14.dp))
            .clickable(enabled = alert.content.isNotBlank()) { isExpanded = !isExpanded }
            .padding(12.dp),
    ) {
        // Заголовок (без переноса) + период
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (alert.header.isNotBlank()) {
                Text(
                    text = alert.header,
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            Text(
                text = period,
                color = textColor.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Станции + круглая кнопка-шеврон по центру строки
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (fromName != null && toName != null) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(IntrinsicSize.Min),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AlertNodeRing(color = accentColor, ringBackground = cardColor)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .width(3.dp)
                                .background(accentColor)
                        )
                        AlertNodeRing(color = accentColor, ringBackground = cardColor)
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = fromName,
                            color = textColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = toName,
                            color = textColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            if (alert.content.isNotBlank()) {
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(textColor.copy(alpha = 0.08f))
                        .border(width = 1.dp, color = textColor.copy(alpha = 0.15f), shape = RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowRight,
                        contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                        tint = textColor.copy(alpha = 0.8f),
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded && alert.content.isNotBlank(),
            enter = expandVertically(
                animationSpec = tween(220, easing = FastOutSlowInEasing)
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                animationSpec = tween(200, easing = FastOutSlowInEasing)
            ) + fadeOut(tween(140)),
        ) {
            Column {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = textColor.copy(alpha = 0.08f), thickness = 1.dp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = alert.content,
                    color = textColor.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun AlertNodeRing(
    color: Color,
    ringBackground: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(RoundedCornerShape(50))
            .background(ringBackground)
            .border(width = 3.dp, color = color, shape = RoundedCornerShape(50))
    )
}

private fun defaultAlertTypeLabel(type: Int): String = when (type) {
    0 -> "No Service"
    1 -> "Planned Service Change"
    2 -> "Технические работы"
    3 -> "Delays"
    6 -> "Normal Service"
    else -> "Тип $type"
}