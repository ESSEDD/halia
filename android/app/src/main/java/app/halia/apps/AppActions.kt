package app.halia.apps

import app.halia.data.settings.AppSettings
import app.halia.wait.Lowering

/** What the screen of an app can do, apart from the settings that wait (see [Lowering]). */
class AppActions(
    val onBack: () -> Unit,
    val onChange: ((AppSettings) -> AppSettings) -> Unit,
    val onLower: (Lowering) -> Unit,
    val onLevel: () -> Unit,
    val onEndSession: () -> Unit
)
