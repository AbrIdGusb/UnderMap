package com.example.undermap.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.undermap.R

val RobotoFamily = FontFamily(
    Font(R.font.roboto, FontWeight.Normal),
)
val MPlusFamily = FontFamily(
    Font(R.font.mplus2_light, FontWeight.Light),
    Font(R.font.mplus2, FontWeight.Normal),
)
val VarelaFamily = FontFamily(
    Font(R.font.varela, FontWeight.Normal),
)

val ArimoFamily = FontFamily(
    Font(R.font.arimo_variable, FontWeight.Normal),
)




val Typography = Typography(
    labelMedium = TextStyle(
        fontFamily = RobotoFamily,
        fontWeight = FontWeight.W500,
        fontSize = 5.2.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = MPlusFamily,
        fontWeight = FontWeight.W400,
        fontSize = 7.5.sp,
        lineHeight = 24.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = VarelaFamily,
        fontWeight = FontWeight.W400,
        fontSize = 15.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = VarelaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 7.5.sp,
        lineHeight = 20.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = VarelaFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = VarelaFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 20.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = ArimoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 5.6.sp,
        lineHeight = 10.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = ArimoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 12.sp,
    )
)