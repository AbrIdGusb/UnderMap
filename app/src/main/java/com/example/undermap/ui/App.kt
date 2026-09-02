package com.example.undermap.ui

import android.R.attr.maxHeight
import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.undermap.domain.usecases.ProcessAlertsUseCase
import com.example.undermap.ui.models.MapDecorationDataCache
import com.example.undermap.ui.models.MapGraphCache
import com.example.undermap.ui.screens.map.BottomBarView
import com.example.undermap.ui.screens.map.MetroMapScreen
import com.example.undermap.ui.screens.map.SearchCurtain
import com.example.undermap.ui.screens.map.SearchCurtainContent
import com.example.undermap.ui.screens.map.SearchCurtainValue
import com.example.undermap.ui.screens.map.StationDialog
import com.example.undermap.ui.screens.map.TopButtonsView
import com.example.undermap.ui.screens.map.rememberSearchCurtainState
import com.example.undermap.ui.theme.AppColors
import com.example.undermap.ui.theme.AppTheme
import com.example.undermap.ui.viewmodels.MapViewModel
import com.example.undermap.ui.viewmodels.SearchViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun App(
        context: Context,
        mapViewModel: MapViewModel = viewModel(),
        searchViewModel: SearchViewModel = viewModel()
    ) {

    AppTheme {
        Box(modifier = Modifier.fillMaxSize()) {

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                MetroMapScreen(MapGraphCache.mapGraph, MapDecorationDataCache.mapDecor, mapViewModel)
                BottomBarView()
                StationDialog(onDismiss = {})
                TopButtonsView()

                val searchCurtainState = rememberSearchCurtainState()
                val curtainState by mapViewModel.curtainState
                val isCurtainOpen = curtainState.first
                Log.w("App", "isCurtainOpen: $isCurtainOpen")
                val isCurtainFirst = curtainState.second

                LaunchedEffect(isCurtainOpen) {
                    if (isCurtainOpen) {
                        searchCurtainState.open()
                    } else if (searchCurtainState.currentValue == SearchCurtainValue.Open) {
                        searchCurtainState.closeByAction()
                    }
                    Log.d("SearchCurtain", "isCurtainOpen: $isCurtainOpen")
                }

                val scope = rememberCoroutineScope()   // <-- scope
                var query by remember { mutableStateOf("") }
                SearchCurtain(
                    state = searchCurtainState,
                    onDismissRequest = { mapViewModel.closeCurtain() },
                ) {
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
                            query = it
                            searchViewModel.onQueryChange(query)
                            searchViewModel.onSearchStart(query)
                        },
                        onBackClick = {
                            scope.launch { searchCurtainState.closeByAction() }
                            mapViewModel.closeCurtain()
                            query = ""
                            searchViewModel.onSearchEnd()
                        },
                        isOpen = searchCurtainState.currentValue == SearchCurtainValue.Open,
                        onStationClick = {
                            mapViewModel.setRouteEnd(it, isCurtainFirst)
                            query = ""
                            mapViewModel.closeCurtain()
                            searchViewModel.onSearchEnd()
                        },
                        onRouteClick = { fromId, toId ->
                            mapViewModel.setRouteEnd(fromId, true)
                            mapViewModel.setRouteEnd(toId, false)
                            query = ""
                            mapViewModel.closeCurtain()
                            searchViewModel.onSearchEnd()
                        }
                    )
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