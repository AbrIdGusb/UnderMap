package com.example.undermap.ui.screens.map

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults.containerColor
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonDefaults.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.undermap.ui.models.MapGraphCache
import com.example.undermap.ui.theme.AppColors
import com.example.undermap.ui.viewmodels.MapViewModel
import com.example.undermap.R

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun BottomBarView(
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = viewModel()
) {

    val routeEnds = viewModel.routeState.value

    val isShown = !viewModel.popupData.value.isActive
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
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val maxPanelWidth = maxHeight / 2

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 21.dp, vertical = 21.dp)
                    .widthIn(max = maxPanelWidth)
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .shadow(10.dp, RoundedCornerShape(7.dp))
                    .background(AppColors.current.shallowBackColor)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RouteEndButton(
                        stationId = routeEnds.firstSelectedId,
                        placeholderText = "From",
                        isStart = true,
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f)
                            .padding(3.5.dp, 3.5.dp, 2.dp, 3.5.dp)
                    )
                    RouteEndButton(
                        stationId = routeEnds.secondSelectedId,
                        placeholderText = "To",
                        isStart = false,
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f)
                            .padding(2.dp, 3.5.dp, 3.5.dp, 3.5.dp)
                    )
                }
            }
        }
    }
}
@Composable
private fun RouteEndButton(
    stationId: Int,
    placeholderText: String,
    isStart: Boolean,
    viewModel: MapViewModel,
    modifier: Modifier = Modifier,
) {
    val isSet = stationId != -1

    val (label, lineColor) = remember(stationId) {
        if (!isSet) {
            Pair(placeholderText, null as Color?)
        } else {
            val station = MapGraphCache.mapGraph.stations.get(stationId)
            val lineNumber = station?.lineNumber
            val line = lineNumber?.let { MapGraphCache.mapGraph.lines.get(it) }
            Pair(station?.label?.text ?: placeholderText, line?.color)
        }
    }

    Button(
        onClick = { viewModel.openCurtain(isStart) },
        modifier = modifier,
        shape = RoundedCornerShape(9.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = lineColor ?: AppColors.current.deepBackColor,
            contentColor = if (isSet) AppColors.current.textLightColor else AppColors.current.textColdColor
        ),
        contentPadding = PaddingValues(start = 7.dp, end = if (isSet) 4.dp else 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val iconId = if (isStart) R.drawable.bottom_circle_a else R.drawable.bottom_circle_b
            if (!isSet) {
                Icon(
                    painter = painterResource(id = iconId),
                    contentDescription = "Clear",
                    tint = AppColors.current.textColdColor,
                    modifier = Modifier.size(29.dp)
                )
            } else {
                val lineNumber = remember(stationId) {
                    MapGraphCache.mapGraph.stations.get(stationId)?.lineNumber
                }

                Box(
                    modifier = Modifier
                        .padding(2.75.dp)
                        .size(23.5.dp)
                        .clip(CircleShape)
                        .background(AppColors.current.textLightColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lineNumber?.toString() ?: "",
                        style = MaterialTheme.typography.headlineLarge,
                        color = lineColor ?: AppColors.current.deepBackColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(5.dp))

            Text(
                text = label,
                modifier = Modifier
                    .weight(1f)
                    .basicMarquee(),
                textAlign = TextAlign.Start,
                maxLines = 1,
                fontWeight = FontWeight.Normal
            )
            if (isSet) {
                IconButton(
                    onClick = { viewModel.nullifyRouteEnd(isStart) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.close),
                        contentDescription = "Clear",
                        tint = AppColors.current.textColdColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}