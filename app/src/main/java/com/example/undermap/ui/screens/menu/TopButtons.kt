package com.example.undermap.ui.screens.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.undermap.R
import com.example.undermap.ui.theme.AppColors
import com.example.undermap.ui.viewmodels.MapViewModel

@Composable
fun TopButtonsView(
    mapVM: MapViewModel = viewModel(),
) {
    val isShown = !mapVM.alertsVisible.value


    Row(
        modifier = Modifier.Companion
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.Companion.statusBars)
            .padding(top = 12.dp, start = 12.dp, end = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Companion.Top
    ) {
        // Левая круглая кнопка (radius 16dp = 32dp diameter )
        Box(
            modifier = Modifier.Companion
                .size(44.dp)
                .clip(CircleShape)
                .background(AppColors.current.shallowBackColor)
                .clickable(onClick = { mapVM.setAlertsVisible(true) }),
            contentAlignment = Alignment.Companion.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_exclamation_mark),
                contentDescription = null,
                tint = AppColors.current.textLightColor,
                modifier = Modifier.Companion.size(26.dp) // Ваша иконка внутри
            )
        }

        AnimatedVisibility(
            visible = isShown,
            enter = slideInHorizontally(
                initialOffsetX = { fullWidth -> fullWidth + 200 },
                animationSpec = tween(durationMillis = 550)
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { fullWidth -> fullWidth + 200 },
                animationSpec = tween(durationMillis = 250)
            )
        ) {

            Column(
                modifier = Modifier.Companion
                    .width(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppColors.current.shallowBackColor)
            ) {
                // Первая кнопка
                Box(
                    modifier = Modifier.Companion
                        .padding(start = 2.dp, top = 2.dp)
                        .size(40.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { /*TODO*/ },
                        ),
                    contentAlignment = Alignment.Companion.Center
                ) {
                    // Icon(...)
                }

                Spacer(modifier = Modifier.Companion.height(2.dp)) // Исправлено: height вместо width для Column

                // Вторая кнопка
                Box(
                    modifier = Modifier.Companion
                        .padding(start = 2.dp, bottom = 2.dp)
                        .size(40.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { /*TODO*/ },
                        ),
                    contentAlignment = Alignment.Companion.Center
                ) {
                    // Icon(...)
                }
            }
        }
    }
}