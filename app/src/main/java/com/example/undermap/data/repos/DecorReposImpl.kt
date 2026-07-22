package com.example.undermap.data.repos

import android.content.Context
import com.example.undermap.data.sources.local.MapDecorManager
import com.example.undermap.domain.repos.DecorRepos
import com.example.undermap.ui.models.MapDecor

class DecorReposImpl: DecorRepos {

    override fun getDecorData(context: Context): MapDecor{
        return MapDecorManager().parse(context)
    }
}