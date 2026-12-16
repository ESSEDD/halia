package app.halia.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.halia.data.HaliaData
import app.halia.ticks
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ProgressViewModel @Inject constructor(data: HaliaData, week: WeekReader) : ViewModel() {

    /** Null until the data is in memory. */
    val state: StateFlow<ProgressState?> = data.ticks(everyMs = 60_000).map { week.read() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
}
