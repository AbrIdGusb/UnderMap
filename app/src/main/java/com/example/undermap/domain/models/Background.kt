package com.example.undermap.domain.models


data class BackgroundLines(
    val border: RoundedBorder,
    val borderLake: RoundedBorder,
    val lake: RoundedBorder,
)

data class RoundedBorder(
    val lineStraight: List<Pair<Int, Int>>,
    val lineRounded: RoundedPolylineResult
)