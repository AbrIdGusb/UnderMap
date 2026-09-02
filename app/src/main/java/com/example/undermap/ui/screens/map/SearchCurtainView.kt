package com.example.undermap.ui.screens.map

import android.R.attr.maxHeight
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.undermap.R
import com.example.undermap.ui.models.MapGraphCache
import com.example.undermap.ui.models.StationSearchResult
import com.example.undermap.ui.theme.AppColors
import com.example.undermap.ui.viewmodels.MapViewModel
import com.example.undermap.ui.viewmodels.SearchViewModel

enum class SearchCurtainValue { Closed, Open }

private val CloseByActionShift = 24.dp
private const val OPEN_DURATION_MS = 350
private const val SWIPE_CLOSE_DURATION_MS = 150
private const val SWIPE_OPEN_DURATION_MS = 300
private const val CLOSE_BY_ACTION_DURATION_MS = 220

private const val SWIPE_VELOCITY_THRESHOLD = 1000f // px/с
private const val DRAG_CONFIRM_FRACTION = 0.25f // доля высоты шторки для подтверждения свайпа

/**
 * Демпфирование остатка скролла в [onPostScroll], применяется только когда
 * source == Fling — то есть список докатывается до верхней границы уже по
 * инерции (палец отпущен), а не тащится напрямую пальцем (Drag, там 1:1).
 * Без этого резкий флик по списку долетал до верха и "выстреливал" шторку
 * вниз одним скачком вместо плавного гашения.
 */
private const val LIST_FLING_MOMENTUM_DAMPING = 0.35f

/**
 * Состояние [SearchCurtain]. Разделяет логическое состояние (Open/Closed)
 * и анимационные величины (offsetY, offsetX, alpha) — UI-слой их не трогает напрямую.
 */
@Stable
class SearchCurtainState(initialValue: SearchCurtainValue = SearchCurtainValue.Closed) {

    var currentValue by mutableStateOf(initialValue)
        private set

    internal val offsetY = Animatable(0f)
    internal val offsetX = Animatable(0f)
    internal val contentAlpha = Animatable(1f)

    // Плоские var вместо mutableStateOf: читаются только внутри suspend-функций
    // анимации, не в композиции — снапшот-состояние здесь не нужно, а значит
    // не нужен и LaunchedEffect для их установки (главный источник гонки).
    internal var sheetHeightPx: Float = 0f
    internal var closeShiftPx: Float = 0f

    val isVisible: Boolean by derivedStateOf {
        currentValue == SearchCurtainValue.Open ||
                offsetY.isRunning || offsetX.isRunning || contentAlpha.isRunning
    }

    suspend fun open() {
        currentValue = SearchCurtainValue.Open
        Log.w("SearchCurtainState", "open")
        offsetX.snapTo(0f)
        contentAlpha.snapTo(1f)
        offsetY.snapTo(if (sheetHeightPx > 0f) sheetHeightPx else offsetY.value)
        offsetY.animateTo(0f, tween(OPEN_DURATION_MS, easing = FastOutSlowInEasing))
    }

    /** Закрытие свайпом вниз: уезжает вниз за экран. */
    suspend fun closeBySwipe(initialVelocity: Float = 0f) {
        currentValue = SearchCurtainValue.Closed
        val target = if (sheetHeightPx > 0f) sheetHeightPx else offsetY.value + 2000f
        offsetY.animateTo(
            targetValue = target,
            animationSpec = tween(SWIPE_CLOSE_DURATION_MS, easing = FastOutSlowInEasing),
            initialVelocity = initialVelocity,
        )
    }

    /** Возврат в открытое положение, если свайп не дотянул до порога закрытия. */
    internal suspend fun settleBackToOpen() {
        offsetY.animateTo(0f, tween(SWIPE_OPEN_DURATION_MS, easing = FastOutSlowInEasing))
    }

    /** Закрытие по BackHandler / программному вызову: сдвиг вправо + fade out, без движения вниз. */
    suspend fun closeByAction() = coroutineScope {
        currentValue = SearchCurtainValue.Closed
        launch { offsetX.animateTo(closeShiftPx, tween(CLOSE_BY_ACTION_DURATION_MS, easing = FastOutSlowInEasing)) }
        launch { contentAlpha.animateTo(0f, tween(CLOSE_BY_ACTION_DURATION_MS, easing = LinearEasing)) }
    }
}

@Composable
fun rememberSearchCurtainState(
    initialValue: SearchCurtainValue = SearchCurtainValue.Closed,
): SearchCurtainState = remember { SearchCurtainState(initialValue) }

/**
 * Nested-scroll связка между содержимым шторки (весь LazyColumn — шапка,
 * FavRoutes и результаты вместе) и закрытием самой шторки. Пока список может
 * прокрутиться сам — весь жест уходит в него (шторка не двигается). Когда
 * список уже упёрся в свою верхнюю границу — остаток жеста (с сопротивлением
 * [PULL_RESISTANCE]) и завершающий флинг начинают двигать/закрывать шторку.
 */
/** Простой мутабельный контейнер без snapshot-семантики — для чисто внутренней бухгалтерии между колбэками жеста, которую не нужно наблюдать в композиции. */
private class FloatRef(var value: Float)

@Composable
private fun rememberSearchCurtainNestedScrollConnection(
    state: SearchCurtainState,
    onDismissRequest: () -> Unit,
): NestedScrollConnection {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val offsetRequests = remember(state) { Channel<Float>(Channel.CONFLATED) }

    LaunchedEffect(state, offsetRequests) {
        for (target in offsetRequests) {
            state.offsetY.snapTo(target)
        }
    }

    // state.offsetY.value теперь обновляется консьюмером асинхронно (на
    // следующий тик после trySend), поэтому использовать его же для расчёта
    // consumed/available внутри самих колбэков нельзя — набежит рассинхрон
    // на быстром свайпе. Держим отдельную синхронную "логическую" копию:
    // обычный var, без mutableStateOf — колбэки жеста и так вызываются на
    // UI-потоке синхронно, snapshot-запись здесь была бы лишним оверхедом.
    val pendingOffset = remember(state) { FloatRef(state.offsetY.value) }

    return remember(state, offsetRequests) {
        object : NestedScrollConnection {

            // Список уже прокрутил всё, что мог, и упёрся в верх — остаток
            // тянем как движение шторки вниз. Палец (Drag) — 1:1, как раньше.
            // Инерция после отпускания (Fling) — гасим, иначе резкий флик по
            // списку долетает до границы и "выстреливает" шторку вниз одним скачком.
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (state.currentValue != SearchCurtainValue.Open) return Offset.Zero
                val leftover = available.y
                if (leftover <= 0f) return Offset.Zero

                val damping = if (source == NestedScrollSource.Fling) LIST_FLING_MOMENTUM_DAMPING else 1f
                val dampened = leftover * damping

                pendingOffset.value += dampened
                offsetRequests.trySend(pendingOffset.value)
                return Offset.Zero
            }

            // Если шторка уже частично утянута вниз (offsetY > 0) — забираем
            // скролл на неё раньше списка. Возврат вверх — без сопротивления
            // (отзывчивый), дальнейшее утягивание вниз — с сопротивлением.
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (pendingOffset.value <= 0f) return Offset.Zero
                val dy = available.y

                return if (dy < 0f) {
                    val consumed = (-dy).coerceAtMost(pendingOffset.value)
                    pendingOffset.value = (pendingOffset.value - consumed).coerceAtLeast(0f)
                    offsetRequests.trySend(pendingOffset.value)
                    Offset(0f, -consumed)
                } else {
                    pendingOffset.value += dy
                    offsetRequests.trySend(pendingOffset.value)
                    Offset(0f, dy)
                }
            }

            // Флинг на границе списка — тоже решаем закрыть/вернуть шторку,
            // а не отдаём его списку на инерционную прокрутку. onPreFling
            // suspend по интерфейсу (в отличие от onPre/PostScroll), поэтому
            // здесь можно звать offsetY.stop()/closeBySwipe()/settleBackToOpen()
            // напрямую — без launch, как и было.
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.currentValue != SearchCurtainValue.Open) return Velocity.Zero
                if (pendingOffset.value <= 0f) return Velocity.Zero

                val threshold = state.sheetHeightPx * DRAG_CONFIRM_FRACTION
                val shouldClose = available.y > SWIPE_VELOCITY_THRESHOLD || pendingOffset.value > threshold

                Log.w("FLING", "onPreFling: ${available.y}, shouldClose: $shouldClose")

                state.offsetY.stop()
                if (shouldClose) {
                    keyboardController?.hide()
                    focusManager.clearFocus()

                    state.closeBySwipe(available.y.coerceAtLeast(0f))
                    onDismissRequest()
                } else {
                    state.settleBackToOpen()
                }
                pendingOffset.value = 0f // на следующее открытие offsetY снова стартует с 0 через state.open()
                return available
            }
        }
    }
}

/**
 * Полноэкранная поисковая шторка (весь экран кроме status bar).
 *
 * Держите [SearchCurtain] в дереве композиции постоянно (не под внешним if) —
 * видимостью управляет [SearchCurtainState.isVisible], чтобы анимация закрытия
 * успевала доиграть. Открытие/закрытие — через методы [state].
 *
 * @param onDismissRequest вызывается в момент, когда шторка решила закрыться
 *   (свайп прошёл порог, либо BackHandler/closeByAction). Сюда кладите сброс
 *   внешнего флага "шторка открыта" — сама анимация при этом доиграет сама.
 * @param content слот для содержимого; логика анимаций от него не зависит.
 */

private val CurtainTopRadius = 20.dp

@Composable
fun SearchCurtain(
    state: SearchCurtainState,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    mapVM: MapViewModel = viewModel(),
    searchVM: SearchViewModel = viewModel(),
    content: @Composable BoxScope.() -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val nestedScrollConnection = rememberSearchCurtainNestedScrollConnection(state, onDismissRequest)

    state.closeShiftPx = with(density) { CloseByActionShift.toPx() }
    if (windowInfo.containerSize.height > 0) {
        state.sheetHeightPx = windowInfo.containerSize.height.toFloat()
    }

    if (!state.isVisible) {
        return
    }

    BackHandler(enabled = state.currentValue == SearchCurtainValue.Open) {
        scope.launch { state.closeByAction() }
        onDismissRequest()
    }

    // Форма угла шторки не зависит ни от чего кроме CurtainTopRadius, но
    // раньше пересоздавалась на каждой рекомпозиции Box'а (а рекомпозиции
    // тут частые — offsetX/offsetY/alpha меняются на каждом кадре анимации).
    // remember без ключей — считаем один раз на весь жизненный цикл композиции.
    val curtainShape = remember { RoundedCornerShape(topStart = CurtainTopRadius, topEnd = CurtainTopRadius) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter // Центрируем шторку по горизонтали, если она шире maxPanelWidth
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 550.dp) // Ограничиваем максимальную ширину
                .fillMaxHeight()
                .fillMaxWidth()
                .onSizeChanged { size -> if (size.height > 0) state.sheetHeightPx = size.height.toFloat() }
                .offset { IntOffset(state.offsetX.value.roundToInt(), state.offsetY.value.roundToInt()) }
                .alpha(state.contentAlpha.value)
                .clip(curtainShape)
                .background(AppColors.current.deepBackColor)
                .nestedScroll(nestedScrollConnection),
            content = content,
        )
    }
}

private val HeaderBottomRadius = 20.dp

// Как и curtainShape выше: форма шапки не зависит от параметров композиции —
// незачем пересоздавать RoundedCornerShape на каждый кадр скролла/анимации.
private val headerShape = RoundedCornerShape(bottomStart = HeaderBottomRadius, bottomEnd = HeaderBottomRadius)

/**
 * Вся шторка — один [LazyColumn]: шапка (handle/поле/FavRoutes) и результаты
 * скроллятся вместе, единым списком. Свайп вниз закрывает шторку только когда
 * этот список уже доскроллен до самого верха — см. [rememberSearchCurtainNestedScrollConnection].
 */
@Composable
fun SearchCurtainContent(
    routes: List<Pair<StationSearchResult, StationSearchResult>>,
    recents: List<StationSearchResult>,
    results: List<StationSearchResult>,
    isSearch: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    isOpen: Boolean, // searchCurtainState.currentValue == SearchCurtainValue.Open — триггер автофокуса
    onStationClick: (Int) -> Unit,
    onRouteClick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isOpen) {
        if (isOpen) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            },
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(headerShape)
                    .background(AppColors.current.shallowBackColor)
                    .padding(bottom = 16.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(AppColors.current.accentColor),
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StationSearchField(
                        query = query,
                        onQueryChange = onQueryChange,
                        focusRequester = focusRequester,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(24.dp))
                    Text(
                        text = "Cancel",
                        color = AppColors.current.textColdColor,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {
                                focusManager.clearFocus() // снимаем фокус до закрытия шторки
                                onBackClick()
                            },
                        ),
                    )
                }
                AnimatedVisibility(
                    visible = !isSearch,
                    enter = expandVertically(
                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                        expandFrom = Alignment.Top,
                    ) + fadeIn(tween(300)),
                    exit = shrinkVertically(
                        animationSpec = tween(0, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Top,
                    ) + fadeOut(tween(150)),
                ) {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        FavRoutes(
                            routes = routes,
                            onClick = {fromId, toId ->
                                focusManager.clearFocus()
                                onRouteClick(fromId, toId)
                            }
                        )
                    }
                }
            }
        }

        if (isSearch) {
            item(key = "results_spacer") {
                Spacer(Modifier.height(12.dp))
            }
        } else {
            item(key = "recents_icon") {
                Spacer(Modifier.height(24.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_recents),
                        contentDescription = null,
                        tint = AppColors.current.textColdColor,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Recent",
                        color = AppColors.current.textColdColor,
                        fontSize = 18.sp,
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
        }

        val stationList = if (isSearch) results else recents

        itemsIndexed(stationList, key = { _, station -> station.id }) { index, station ->
            // MapGraphCache.mapGraph.lines[...] — это лукап в HashMap домена,
            // плюс он раньше выполнялся дважды (цвет и имя) на каждую
            // рекомпозицию строки. Каждый item LazyColumn — своя область
            // композиции с ключом station.id, поэтому remember(station.lineNumber)
            // реально живёт, пока элемент не пересоздан/не проскроллен за экран,
            // и лукап не повторяется зря на каждый чих родителя.
            val line = remember(station.lineNumber) { MapGraphCache.mapGraph.lines[station.lineNumber] }

            // Форма угла результата зависит только от index/results.size —
            // кэшируем, а не пересоздаём RoundedCornerShape на каждую рекомпозицию.
            val shape = remember(index, stationList.size) {
                when {
                    stationList.size == 1 -> RoundedCornerShape(CurtainTopRadius)
                    index == 0 -> RoundedCornerShape(topStart = CurtainTopRadius, topEnd = CurtainTopRadius)
                    index == stationList.lastIndex -> RoundedCornerShape(bottomStart = CurtainTopRadius, bottomEnd = CurtainTopRadius)
                    else -> RoundedCornerShape(0.dp)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(AppColors.current.shallowBackColor),
            ) {
                StationResult(
                    name = station.name,
                    lineColor = line?.color ?: Color.Gray,
                    lineName = line?.name ?: "",
                    onClick = {
                        focusManager.clearFocus()
                        onStationClick(station.id)
                    }
                )

                if (index != stationList.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        thickness = 1.dp,
                        color = AppColors.current.accentColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun StationSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val cursorAlpha = rememberCursorBlinkAlpha(enabled = isFocused)

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
        cursorBrush = SolidColor(Color.Transparent), // дефолтный (толстый) курсор скрыт
        interactionSource = interactionSource,
        // onTextLayout вызывается фреймворком при каждом новом TextLayoutResult
        // (сама Compose Text уже не пересчитывает layout, если текст/стиль/ширина
        // не менялись — то есть кэширование самого layout уже на её стороне;
        // здесь мы только сохраняем готовый результат для ThinCursor, ничего лишнего не считаем).
        onTextLayout = { textLayoutResult = it },
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(AppColors.current.deepBackColor)
            .border(
                width = if (isFocused) 1.dp else 0.dp,
                color = if (isFocused) AppColors.current.textColdColor else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 14.dp)
            .focusRequester(focusRequester),
        decorationBox = { innerTextField ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxHeight(),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_lupa),
                    contentDescription = null,
                    tint = AppColors.current.textColdColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text("Enter station name", color = AppColors.current.textSearchColor, fontSize = 17.sp)
                    }
                    Box {
                        innerTextField()
                        if (isFocused) {
                            ThinCursor(
                                textLayoutResult = textLayoutResult,
                                cursorIndex = query.length,
                                alpha = cursorAlpha,
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun BoxScope.ThinCursor( // receiver BoxScope — нужен для matchParentSize()
    textLayoutResult: TextLayoutResult?,
    cursorIndex: Int,
    alpha: Float,
    color: Color = Color.White,
    widthDp: Dp = 1.dp,
) {
    val density = LocalDensity.current
    // toPx() зависит только от density и widthDp, которые практически никогда
    // не меняются за время жизни курсора — remember, чтобы не гонять
    // конвертацию на каждый blink (каждые 530мс) и на каждую перерисовку.
    val widthPx = remember(density, widthDp) { with(density) { widthDp.toPx() } }

    Canvas(modifier = Modifier.matchParentSize()) {
        val layout = textLayoutResult ?: return@Canvas
        val cursorRect = layout.getCursorRect(cursorIndex.coerceIn(0, layout.layoutInput.text.length))
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(cursorRect.left, cursorRect.top),
            end = Offset(cursorRect.left, cursorRect.bottom),
            strokeWidth = widthPx,
        )
    }
}

/** Простой бесконечный blink для кастомного курсора, без дефекта "проскок кадра" от tween(0). */
@Composable
private fun rememberCursorBlinkAlpha(enabled: Boolean): Float {
    var visible by remember { mutableStateOf(true) }

    LaunchedEffect(enabled) {
        if (!enabled) {
            visible = false
            return@LaunchedEffect
        }
        visible = true // курсор появляется сразу, без паузы
        while (true) {
            delay(530)
            visible = !visible
        }
    }

    return if (visible) 1f else 0f
}

@Composable
fun StationResult(
    name: String,
    lineColor: Color,
    lineName: String,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .drawBehind {
                    drawCircle(
                        color = lineColor,
                        radius = 9.dp.toPx(),
                        style = Stroke(width = 3.9.dp.toPx())
                    )
                }
        )

        Column {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = AppColors.current.textLightColor
            )
            Spacer(modifier.height(4.dp))
            Text(
                text = lineName,
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.current.textWarmColor,
            )
        }
    }
}

@Composable
private fun FavRoutes(
    routes: List<Pair<StationSearchResult, StationSearchResult>>,
    onClick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(routes) { route ->
            FavRoute(
                route = route,
                onClick = {
                    onClick(route.first.id, route.second.id)
                }
            )
        }
    }
}

@Composable
private fun FavRoute(
    route: Pair<StationSearchResult, StationSearchResult>,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .wrapContentWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(AppColors.current.deepBackColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        FavRouteStation(station = route.first, lineDirection = LineDirection.Down)
        FavRouteStation(station = route.second, lineDirection = LineDirection.Up)
    }
}

private enum class LineDirection { Up, Down }

// Геометрия иконки-линии: кружок радиусом circleRadius + хвостик,
// уходящий в сторону соседней станции и растворяющийся в градиенте
private object RouteLineSpec {
    val rowHeight = 32.dp
    val iconWidth = 12.dp
    val gap = 12.dp
    val circleRadius = 6.dp
    val circleStrokeWidth = 2.6.dp
    val lineStrokeWidth = 8.dp
}

@Composable
private fun FavRouteStation(
    station: StationSearchResult,
    lineDirection: LineDirection,
    modifier: Modifier = Modifier,
) {
    // Тот же лукап, что и в результатах поиска — кэшируем по station.id,
    // чтобы не бить по HashMap'у графа на каждую рекомпозицию строки.
    val line = remember(station.id) { MapGraphCache.mapGraph.lines[station.id] }
    val lineColor = line?.color ?: Color.Gray

    // Центр текста по вертикали в координатах строки. Меряем реальный layout,
    // а не предполагаем высоту шрифта — так кружок всегда точно по центру текста.
    var textCenterY by remember { mutableFloatStateOf(0f) }

    Row(
        modifier = modifier
            .widthIn(min = 200.dp)
            .height(RouteLineSpec.rowHeight),
        verticalAlignment = if (lineDirection == LineDirection.Down) Alignment.Top else Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(RouteLineSpec.gap),
    ) {
        RouteLineIcon(
            color = lineColor,
            direction = lineDirection,
            centerY = { textCenterY },
            modifier = Modifier
                .width(RouteLineSpec.iconWidth)
                .fillMaxHeight(),
        )

        Text(
            text = station.name,
            style = MaterialTheme.typography.bodyLarge,
            color = AppColors.current.textLightColor,
            modifier = Modifier.onGloballyPositioned { coords ->
                // Box-иконка и Text — соседи в одном Row, поэтому их Y отсчитывается
                // от одной и той же точки, и это значение можно использовать в drawBehind иконки как есть
                textCenterY = coords.positionInParent().y + coords.size.height / 2f
            },
        )
    }
}

@Composable
private fun RouteLineIcon(
    color: Color,
    direction: LineDirection,
    centerY: () -> Float,
    modifier: Modifier = Modifier,
) {
    // drawBehind выполняется на каждый кадр отрисовки (в т.ч. при скролле
    // LazyRow с избранными маршрутами), а list-литерал listOf(...) внутри
    // него раньше аллоцировался заново каждый такой кадр. remember() тут —
    // обычная композиция, не draw-фаза, так что кэшировать можно свободно;
    // пересчитываем только когда реально меняются color/direction.
    val gradientColors = remember(color, direction) {
        if (direction == LineDirection.Down) listOf(color, Color.Transparent) else listOf(Color.Transparent, color)
    }

    Box(
        modifier = modifier.drawBehind {
            val cy = centerY()
            if (cy == 0f) return@drawBehind // текст ещё не отмерен на первом кадре — просто не рисуем

            val cx = size.width / 2f
            val radiusPx = RouteLineSpec.circleRadius.toPx()

            // +1, если хвост уходит вниз (маршрут "сверху вниз"), -1 если вверх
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