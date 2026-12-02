package com.itetsu.ma.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.itetsu.ma.data.StatsStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class StatsViewModel(stats: StatsStore) : ViewModel() {
    val summary = combine(stats.events, stats.active) { events, active ->
        StatsStore.summarize(events, active)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsStore.summarize(emptyList(), emptyList()))
}
