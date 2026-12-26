package com.example.undermap.ui.screens.map

import android.annotation.SuppressLint
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.undermap.ui.models.MapGraphCache
import com.example.undermap.ui.models.MapStation
import com.example.undermap.ui.reuse.StationCircleIcon
import com.example.undermap.ui.theme.AppColors
import com.example.undermap.ui.viewmodels.MapViewModel
import com.example.undermap.R

// вынесено на уровень файла: раньше пересоздавалось при каждом вызове NextTrainTimeView
// (вызывается дважды на карточку x N карточек в пейджере - лишние аллокации на каждый кадр свайпа)
private val DIRECTION_MAP: Map<String, Pair<Int, String>> = mapOf(
    "S" to Pair(R.drawable.ic_arrow_down, "Southbound"),
    "N" to Pair(R.drawable.ic_arrow_up, "Northbound"),
    "E" to Pair(R.drawable.ic_arrow_left, "Eastbound"),
    "W" to Pair(R.drawable.ic_arrow_right, "Westbound"),
    "Ly" to Pair(R.drawable.ic_arrow_up, "Yonge Line"),
    "Lu" to Pair(R.drawable.ic_arrow_up, "University Line")
)

private fun formatTime(mins: Int?): String {
    Log.d("times", "formatTime: $mins")
    if (mins == null || mins < 0) return "<3";
    if (mins == 0) return "<1 min";
    return if (mins % 10 == 1 && mins != 11) "$mins min" else "$mins mins"
}

@OptIn(ExperimentalFoundationApi::class)
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun StationDialog(
    viewModel: MapViewModel = viewModel(),
    onDismiss: () -> Unit,
) {
    val popupData = viewModel.popupData.value
    val isShown = popupData.isActive
    val stations = popupData.stations
    val numStations = popupData.numStations

    // перехватываем back только пока попап виден
    BackHandler(enabled = isShown) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = isShown,
        enter = slideInVertically(
            initialOffsetY = { fullHeight -> fullHeight },
            animationSpec = tween(durationMillis = 600)
        ),
        exit = slideOutVertically(
            targetOffsetY = { fullHeight -> fullHeight },
            animationSpec = tween(durationMillis = 600)
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val maxPanelWidth = maxHeight / 2

            if (numStations <= 1) {
                // старое поведение - одна карточка, без пейджера
                StationCard(
                    station = popupData.activeStation,
                    viewModel = viewModel,
                    modifier = Modifier
                        .padding(horizontal = 21.dp, vertical = 21.dp)
                        .height(264.dp)
                        .widthIn(max = maxPanelWidth - 42.dp)
                        .fillMaxWidth(),
                    onClose = onDismiss
                )
            } else {
                // несколько станций - горизонтальный пейджер с выглядывающими соседями
                val clusterKey = remember(stations) { stations?.map { it?.id } }

                key(clusterKey) {
                    val initialPage = stations!!
                        .indexOf(popupData.activeStation)
                        .coerceAtLeast(0)

                    val pagerState = rememberPagerState(initialPage = initialPage) { stations.size }

                    val currentStationId = viewModel.popupData.value.activeStation?.id
                    val updatedStations by rememberUpdatedState(stations)

                    LaunchedEffect(Unit) {
                        snapshotFlow { pagerState.isScrollInProgress }
                            .collect { scrolling ->
                                if (!scrolling) {
                                    val page = pagerState.currentPage
                                    updatedStations.getOrNull(page)?.id?.let {
                                        viewModel.setActiveStation(it)
                                    }
                                }
                            }
                    }

                    LaunchedEffect(currentStationId) {
                        val targetPage = stations
                            ?.indexOfFirst { it?.id == currentStationId }
                            ?.takeIf { it >= 0 }
                            ?: return@LaunchedEffect

                        if (targetPage != pagerState.currentPage) {
                            pagerState.animateScrollToPage(targetPage)
                        }
                    }

                    val sidePadding = 0.dp
                    val peekWidth = 21.dp
                    val pageSpacing = 12.dp

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .widthIn(max = maxPanelWidth)
                            .padding(vertical = 21.dp),
                        contentPadding = PaddingValues(horizontal = sidePadding + peekWidth),
                        pageSpacing = pageSpacing,
                        key = { page -> stations[page]?.id ?: page },
                        flingBehavior = PagerDefaults.flingBehavior(
                            state = pagerState,
                            snapAnimationSpec = tween(durationMillis = 100, easing = EaseOutCubic)
                        )
                    ) { page ->
                        StationCard(
                            station = stations[page],
                            viewModel = viewModel,
                            modifier = Modifier
                                .height(264.dp)
                                .widthIn(max = maxPanelWidth)
                                .fillMaxWidth(),
                            onClose = onDismiss
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StationCard(
    station: MapStation?,
    viewModel: MapViewModel,
    modifier: Modifier = Modifier,
    onClose: () -> Unit
) {
    val lineNumber = station?.lineNumber
    val lineData = remember(lineNumber) {
        val line = MapGraphCache.mapGraph.lines.get(lineNumber)
        Pair(line?.color ?: Color.Unspecified, line?.name ?: "")
    }
    val (lineColor, lineName) = lineData

    val labelText = remember(station) { station?.label?.text ?: "stat" }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.current.deepBackColor),
        border = BorderStroke(0.5.dp, AppColors.current.accentColor)
    ) {
        Log.w("card", "popupCalled: ${station?.id}")
        Column(modifier = Modifier.fillMaxSize()) {

            // Box нужен, чтобы крестик лежал оверлеем поверх шапки и не двигал layout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        shadowElevation = 10.dp.toPx()
                        shape = RoundedCornerShape(14.dp)
                        clip = true
                    }
                    .background(AppColors.current.shallowBackColor)
                    .height(128.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp, 16.dp, 16.dp, 8.dp),
                ) {
                    Text(
                        text = labelText,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        color = AppColors.current.textLightColor,
                        // место под крестик, чтобы длинное название не залезало под него
                        modifier = Modifier.padding(end = 32.dp)
                    )
                    Row(
                        modifier = Modifier.padding(3.dp, 6.dp, 3.dp, 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StationCircleIcon(
                            lineColor = lineColor,
                            r = 7f,
                            modifier = Modifier.size(12.dp)
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = lineName,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = AppColors.current.textWarmColor
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                    ) {
                        Button(
                            onClick = { viewModel.setRouteEnd(station?.id ?: -1, true); viewModel.callDialog(null)},
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.current.textLightColor,
                                contentColor = AppColors.current.textDarkColor
                            )
                        ) {
                            Text(text = "From Here", fontSize = 12.sp, fontWeight = MaterialTheme.typography.labelMedium.fontWeight)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = { viewModel.setRouteEnd(station?.id ?: -1, false); viewModel.callDialog(null) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.current.textLightColor,
                                contentColor = AppColors.current.textDarkColor
                            )
                        ) {
                            Text(text = "To Here", fontSize = 12.sp, fontWeight = MaterialTheme.typography.labelMedium.fontWeight)
                        }
                    }
                }

                // центр кнопки (6 + 20 = 26.dp сверху) совпадает с центром строки названия (16 + 10 = 26.dp)
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = AppColors.current.textLightColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer {
                        shadowElevation = 10.dp.toPx()
                        shape = RoundedCornerShape(14.dp)
                        clip = true
                    }
                    .background(AppColors.current.shallowBackColor)
                    .height(128.dp)
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.height(40.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NextTrainTimeView(station, true, viewModel.popupData.value.timeLeft)
                    } // left
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .width(1.dp)
                            .height(24.dp)
                            .background(AppColors.current.accentColor)
                    ) // divider
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NextTrainTimeView(station, false, viewModel.popupData.value.timeRight)
                    } // right
                }
                Button(
                    onClick = { /*TODO*/ },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.current.deepBackColor,
                        contentColor = AppColors.current.textLightColor
                    )
                ) {
                    Text(text = "STATION INFO",)
                }
            }
        }
    }
}

@Composable
fun NextTrainTimeView(station: MapStation?, dir: Boolean, mins: Int?) {

    // кэшируем результат подстановки dirKey -> (иконка, подпись), чтобы не пересчитывать
    // и не переиндексировать DIRECTION_MAP на каждую рекомпозицию (пейджер триггерит их часто)
    val dirEntry = remember(station, dir) {
        val dirKey = if (dir) station?.directions?.first ?: "N" else station?.directions?.second ?: "N"
        if (dirKey == "O") null else DIRECTION_MAP[dirKey]
    }

    if (dirEntry == null) {
        return
    }
    val (iconRes, label) = dirEntry

    val timeText = formatTime(mins)

    Column (
        modifier = Modifier.padding(0.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ){
        Row(
            verticalAlignment = Alignment.CenterVertically
        ){
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = AppColors.current.textLightColor
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = AppColors.current.textLightColor,
                style = MaterialTheme.typography.titleSmall,
            )
        }
        Row(modifier = Modifier.padding(0.dp)){
            Text(
                text = timeText,
                color = AppColors.current.textWarmColor,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}