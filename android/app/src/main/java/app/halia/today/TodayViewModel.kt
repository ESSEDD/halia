package app.halia.today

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
class TodayViewModel @Inject constructor(data: HaliaData, today: TodayReader) : ViewModel() {

    /** Null until the data is in memory. */
    val state: StateFlow<TodayState?> = data.ticks(everyMs = 5_000).map { today.read() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
}
