package com.example.undermap.domain.repos

import android.content.Context
import com.example.undermap.domain.models.Point
import com.example.undermap.ui.models.MapDecor

interface DecorRepos {

    fun getDecorData(jsonString: String): MapDecor
}