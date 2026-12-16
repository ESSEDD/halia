package app.halia.settings

import app.halia.data.settings.Settings
import app.halia.wait.Lowering

/** What a page of the settings can do. */
class PageActions(
    val onBack: () -> Unit,
    val onChange: ((Settings) -> Settings) -> Unit,
    val onLower: (Lowering) -> Unit
)
