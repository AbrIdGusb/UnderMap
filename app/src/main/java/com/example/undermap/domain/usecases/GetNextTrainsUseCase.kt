package com.example.undermap.domain.usecases

import com.example.undermap.data.repos.NextTrainTimeReposImpl
import com.example.undermap.domain.models.GraphCache

class GetNextTrainsUseCase {

    suspend operator fun invoke(id: Int): Result<Pair<Int, Int>> {
        return runCatching {
            val station = GraphCache.dataGraph.stationsById[id]!!
            val repos = NextTrainTimeReposImpl()
            Pair(
                repos.getNextTrainTime(station.codeL.toInt()),
                repos.getNextTrainTime(station.codeR.toInt())
            )
        }
    }
}