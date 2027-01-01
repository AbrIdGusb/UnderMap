package com.example.undermap.domain.models

import com.example.undermap.domain.repos.GraphRepos
import java.util.Collections.emptyList

object GraphCache {
    var graph: Graph = Graph(emptyList())
    var dataGraph: DataGraph = DataGraph(emptyMap(), emptyMap())

    fun load(repos: GraphRepos){
        graph = repos.getGraph()
        dataGraph = repos.getDataGraph()
    }
}
