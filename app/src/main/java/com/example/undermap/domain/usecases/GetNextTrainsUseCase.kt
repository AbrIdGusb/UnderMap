package com.example.undermap.domain.usecases

import com.example.undermap.domain.models.GraphCache
import com.example.undermap.domain.repos.NextTrainTimeRepos

class GetNextTrainsUseCase(
    private val repos: NextTrainTimeRepos
) {

    suspend operator fun invoke(id: Int): Result<Pair<Int, Int>> {
        return runCatching {
            val station = GraphCache.dataGraph.stationsById[id]!!
            Pair(
                repos.getNextTrainTime(station.codeL.toInt()),
                repos.getNextTrainTime(station.codeR.toInt())
            )
        }
    }
}