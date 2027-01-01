package com.example.undermap.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.undermap.onStart.UnderMapApplication
import com.example.undermap.ui.models.MapDecorationDataCache
import com.example.undermap.ui.models.MapGraphCache
import com.example.undermap.ui.screens.map.BottomBarView
import com.example.undermap.ui.screens.map.MetroMapScreen
import com.example.undermap.ui.screens.map.SearchCurtain
import com.example.undermap.ui.screens.map.StationDialog
import com.example.undermap.ui.screens.menu.TopButtonsView
import com.example.undermap.ui.screens.menu.AlertList
import com.example.undermap.ui.theme.AppColors
import com.example.undermap.ui.theme.AppTheme
import com.example.undermap.ui.viewmodels.MapViewModel
import com.example.undermap.ui.viewmodels.SearchViewModel
import com.example.undermap.ui.screens.map.RouteInfo
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun App() {
    val context = LocalContext.current
    val app = context.applicationContext as UnderMapApplication

    val searchViewModel: SearchViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                SearchViewModel(
                    app.container.searchHistoryUseCase,
                    app.container.searchStationsUseCase
                )
            }
        }
    )
    val mapViewModel: MapViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                MapViewModel(
                    app.container.findRouteUseCase,
                    app.container.getNextTrainsUseCase,
                    app.container.processAlertsUseCase
                )
            }
        }
    )

    AppTheme {
        Box(modifier = Modifier.fillMaxSize()) {

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {

                val hazeState = remember { HazeState() }

                MetroMapScreen(
                    MapGraphCache.mapGraph,
                    MapDecorationDataCache.mapDecor,
                    modifier = Modifier.hazeSource(state = hazeState)
                )
                BottomBarView()
                StationDialog(onDismiss = { mapViewModel.callDialog(null) })
                TopButtonsView()
                RouteInfo(
                    route = mapViewModel.routeState.value.route,
                    onBackClick = {
                        mapViewModel.nullifyRouteEnd(true)
                        mapViewModel.nullifyRouteEnd(false)
                    },
                    lines = MapGraphCache.mapGraph.lines
                )

                SearchCurtain()
                AlertList(
                    hazeState = hazeState,
                    allLines = MapGraphCache.mapGraph.lines.values
                )

                val routeEnds by mapViewModel.routeState
                LaunchedEffect(routeEnds.firstSelectedId, routeEnds.secondSelectedId) {
                    if (routeEnds.firstSelectedId != -1 && routeEnds.secondSelectedId != -1) {
                        searchViewModel.updateRoutes(routeEnds.firstSelectedId,routeEnds.secondSelectedId)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .height(
                        with(LocalDensity.current) {
                            WindowInsets.navigationBars.getBottom(this).toDp()
                        }
                    )
                    .background(AppColors.current.navigationBarColor)
            )
        }
    }
}
