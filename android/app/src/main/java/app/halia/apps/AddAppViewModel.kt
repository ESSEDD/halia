package app.halia.apps

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.halia.SupervisedApps
import app.halia.data.settings.CustomApp
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class AddAppViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val supervised: SupervisedApps
) : ViewModel() {

    /** The apps on this phone that Halia does not accompany yet. Null while they are read. */
    val candidates: StateFlow<List<CustomApp>?> =
        flow { emit(supervised.candidates(context)) }.flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun add(app: CustomApp) = supervised.add(app.packageName, app.label)
}
