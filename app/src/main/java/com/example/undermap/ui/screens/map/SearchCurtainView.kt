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
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.runtime.collectAsState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel.Factory.CONFLATED
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.undermap.R
import com.example.undermap.ui.models.CurtainRequest
import com.example.undermap.ui.models.LineDirection
import com.example.undermap.ui.models.MapGraphCache
import com.example.undermap.ui.models.RouteLineSpec
import com.example.undermap.ui.models.StationSearchResult
import com.example.undermap.ui.reuse.RouteLineIcon
import com.example.undermap.ui.reuse.StationCircleIcon
import com.example.undermap.ui.theme.AppColors
import com.example.undermap.ui.viewmodels.MapViewModel
import com.example.undermap.ui.viewmodels.SearchViewModel
import kotlinx.coroutines.android.awaitFrame

enum class SearchCurtainValue { Closed, Open }

private val CloseByActionShift = 24.dp
private const val OPEN_DURATION_MS = 350
private const val SWIPE_CLOSE_DURATION_MS = 150
private const val SWIPE_OPEN_DURATION_MS = 300
private const val CLOSE_BY_ACTION_DURATION_MS = 220

private const val SWIPE_VELOCITY_THRESHOLD = 1000f // px/с
private const val DRAG_CONFIRM_FRACTION = 0.25f // доля высоты шторки для подтверждения свайпа

/**
 * Демпфирование остатка скролла в [onPostScroll] — без изменений, см. исходные комментарии.
 */
private const val LIST_FLING_MOMENTUM_DAMPING = 0.35f

/**
 * Состояние [SearchCurtain]. Разделяет логическое состояние (Open/Closed)
 * и анимационные величины (offsetY, offsetX, alpha) — UI-слой их не трогает напрямую.
 *
 * ВАЖНО: это единственный владелец визуального "открыто/закрыто". VM ничего
 * не знает про Animatable/офсеты/жесты — она лишь просит открыть/закрыть
 * через mapViewModel.curtainState, а этот класс решает, как именно это
 * физически показать.
 */
@Stable
class SearchCurtainState(initialValue: SearchCurtainValue = SearchCurtainValue.Closed) {

    var currentValue by mutableStateOf(initialValue)
        private set

    internal val offsetY = Animatable(0f)
    internal val offsetX = Animatable(0f)
    internal val contentAlpha = Animatable(1f)

    internal var sheetHeightPx: Float = 0f
    internal var closeShiftPx: Float = 0f
    internal var navBarHeightPx: Float = 0f
    internal var statusBarHeightPx: Float = 0f

    private var transitionToken = 0

    val isVisible: Boolean by derivedStateOf {
        currentValue == SearchCurtainValue.Open ||
                offsetY.isRunning || offsetX.isRunning || contentAlpha.isRunning
    }

    suspend fun open() {
        val myToken = ++transitionToken
        currentValue = SearchCurtainValue.Open

        offsetX.stop()
        contentAlpha.stop()
        offsetY.stop()
        if (myToken != transitionToken) return

        offsetX.snapTo(0f)
        if (myToken != transitionToken) return
        contentAlpha.snapTo(1f)
        if (myToken != transitionToken) return

        val startY = if (sheetHeightPx > 0f) {
            (sheetHeightPx - navBarHeightPx - statusBarHeightPx).coerceAtLeast(0f)
        } else {
            0f
        }
        offsetY.snapTo(startY)
        if (myToken != transitionToken) return

        offsetY.animateTo(0f, tween(OPEN_DURATION_MS, easing = FastOutSlowInEasing))
    }

    /** Закрытие свайпом вниз: уезжает вниз за экран. */
    suspend fun closeBySwipe(initialVelocity: Float = 0f) {
        ++transitionToken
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
        ++transitionToken
        offsetY.animateTo(0f, tween(SWIPE_OPEN_DURATION_MS, easing = FastOutSlowInEasing))
    }

    /** Закрытие по BackHandler / программному вызову: сдвиг вправо + fade out, без движения вниз. */
    suspend fun closeByAction() = coroutineScope {
        val myToken = ++transitionToken
        currentValue = SearchCurtainValue.Closed

        offsetX.stop()
        contentAlpha.stop()
        if (myToken != transitionToken) return@coroutineScope

        if (offsetY.value != 0f) {
            launch {
                if (myToken == transitionToken) {
                    offsetY.animateTo(0f, tween(CLOSE_BY_ACTION_DURATION_MS, easing = FastOutSlowInEasing))
                }
            }
        }
        launch {
            if (myToken == transitionToken) {
                offsetX.animateTo(closeShiftPx, tween(CLOSE_BY_ACTION_DURATION_MS, easing = FastOutSlowInEasing))
            }
        }
        launch {
            if (myToken == transitionToken) {
                contentAlpha.animateTo(0f, tween(CLOSE_BY_ACTION_DURATION_MS, easing = LinearEasing))
            }
        }
    }
}

@Composable
fun rememberSearchCurtainState(
    initialValue: SearchCurtainValue = SearchCurtainValue.Closed,
): SearchCurtainState = remember { SearchCurtainState(initialValue) }

/**
 * Nested-scroll связка между содержимым шторки и закрытием самой шторки — без изменений.
 */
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

    val pendingOffset = remember(state) { FloatRef(state.offsetY.value) }

    return remember(state, offsetRequests) {
        object : NestedScrollConnection {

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
                pendingOffset.value = 0f
                return available
            }
        }
    }
}

private val CurtainTopRadius = 20.dp

/**
 * Единственная публичная точка входа фичи поисковой шторки.
 *
 * Раньше это было два отдельных composable (`CurtainWrap` + `SearchCurtain`),
 * которые оба претендовали на роль "stateful-обвязки" — теперь это одно место:
 * здесь и подписка на mapViewModel.curtainState, и владение SearchCurtainState,
 * и сборка колбэков для SearchCurtainContent. Снаружи вызывается просто
 * SearchCurtain() — без state/onDismissRequest/content/scope параметров.
 */
@Composable
fun SearchCurtain(
    modifier: Modifier = Modifier,
    mapViewModel: MapViewModel = viewModel(),
    searchViewModel: SearchViewModel = viewModel(),
) {
    val curtainRequest by mapViewModel.curtainState
    val isCurtainOpen = curtainRequest is CurtainRequest.Open

    val searchCurtainState = rememberSearchCurtainState()

    LaunchedEffect(isCurtainOpen) {
        if (isCurtainOpen) {
            searchCurtainState.open()
        } else if (searchCurtainState.currentValue == SearchCurtainValue.Open) {
            searchCurtainState.closeByAction()
        }
    }

    SearchCurtainShell(
        state = searchCurtainState,
        onDismissRequest = { mapViewModel.closeCurtain() },
        modifier = modifier,
    ) {
        val query = searchViewModel.query.collectAsState().value
        val favRoutes by searchViewModel.favRoutes.collectAsStateWithLifecycle()
        val recents by searchViewModel.recents.collectAsStateWithLifecycle()
        val results by searchViewModel.results.collectAsStateWithLifecycle()
        val isSearch by searchViewModel.runningSearch.collectAsStateWithLifecycle()

        SearchCurtainContent(
            routes = favRoutes,
            recents = recents,
            results = results,
            isSearch = isSearch,
            query = query,
            onQueryChange = {
                searchViewModel.onQueryChange(it)
                searchViewModel.onSearchStart(it)
            },
            onBackClick = {
                mapViewModel.closeCurtain()
                searchViewModel.onQueryChange("")
                searchViewModel.onSearchEnd()
            },
            isOpen = searchCurtainState.currentValue == SearchCurtainValue.Open,
            onStationClick = { stationId ->
                val isFirst = (curtainRequest as? CurtainRequest.Open)?.isFirst ?: true
                mapViewModel.setRouteEnd(stationId, isFirst)
                searchViewModel.onQueryChange("")
                mapViewModel.closeCurtain()
                searchViewModel.onSearchEnd()
                searchViewModel.updateRecents(stationId)
            },
            onRouteClick = { fromId, toId ->
                mapViewModel.setRouteEnd(fromId, true)
                mapViewModel.setRouteEnd(toId, false)
                searchViewModel.onQueryChange("")
                mapViewModel.closeCurtain()
                searchViewModel.onSearchEnd()
            },
        )
    }
}

/**
 * Полноэкранная поисковая шторка — чистая презентационная оболочка
 * (позиционирование, offset/alpha анимации, nestedScroll, BackHandler).
 * Ничего не знает ни про MapViewModel, ни про SearchViewModel — раньше эти
 * параметры были в сигнатуре, но не использовались внутри, теперь убраны.
 *
 * Держите её в дереве композиции постоянно (не под внешним if) — видимостью
 * управляет [SearchCurtainState.isVisible], чтобы анимация закрытия успевала
 * доиграть.
 */
@Composable
private fun SearchCurtainShell(
    state: SearchCurtainState,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val nestedScrollConnection = rememberSearchCurtainNestedScrollConnection(state, onDismissRequest)

    state.closeShiftPx = with(density) { CloseByActionShift.toPx() }
    state.navBarHeightPx = with(density) { WindowInsets.navigationBars.getBottom(this).toFloat() }
    state.statusBarHeightPx = with(density) { WindowInsets.statusBars.getTop(this).toFloat() }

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

    val curtainShape = remember { RoundedCornerShape(topStart = CurtainTopRadius, topEnd = CurtainTopRadius) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 550.dp)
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
private val headerShape = RoundedCornerShape(bottomStart = HeaderBottomRadius, bottomEnd = HeaderBottomRadius)

@Composable
fun SearchCurtainContent(
    routes: List<Pair<StationSearchResult, StationSearchResult>>,
    recents: List<StationSearchResult>,
    results: List<StationSearchResult>,
    isSearch: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    isOpen: Boolean,
    onStationClick: (Int) -> Unit,
    onRouteClick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isOpen) {
        if (isOpen) {
            awaitFrame()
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
                                focusManager.clearFocus()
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
                            onClick = { fromId, toId ->
                                focusManager.clearFocus()
                                onRouteClick(fromId, toId)
                            },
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
                    verticalAlignment = Alignment.CenterVertically,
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
            val line = remember(station.lineNumber) { MapGraphCache.mapGraph.lines[station.lineNumber] }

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
                    },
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
        cursorBrush = SolidColor(Color.Transparent),
        interactionSource = interactionSource,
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
private fun BoxScope.ThinCursor(
    textLayoutResult: TextLayoutResult?,
    cursorIndex: Int,
    alpha: Float,
    color: Color = Color.White,
    widthDp: Dp = 1.dp,
) {
    val density = LocalDensity.current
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

@Composable
private fun rememberCursorBlinkAlpha(enabled: Boolean): Float {
    var visible by remember { mutableStateOf(true) }

    LaunchedEffect(enabled) {
        if (!enabled) {
            visible = false
            return@LaunchedEffect
        }
        visible = true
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
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        StationCircleIcon(
            lineColor = lineColor,
            r = 9f,
            modifier = Modifier.size(20.dp)
        )

        Column {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = AppColors.current.textLightColor,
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
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        items(routes) { route ->
            FavRoute(
                route = route,
                onClick = {
                    onClick(route.first.id, route.second.id)
                },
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

@Composable
private fun FavRouteStation(
    station: StationSearchResult,
    lineDirection: LineDirection,
    modifier: Modifier = Modifier,
) {
    val line = remember(station.lineNumber) { MapGraphCache.mapGraph.lines[station.lineNumber] }
    val lineColor = line?.color ?: Color.Gray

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
                textCenterY = coords.positionInParent().y + coords.size.height / 2f
            },
        )
    }
}