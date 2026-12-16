package app.halia.words

import android.content.res.Resources
import app.halia.R
import app.halia.data.settings.AppSettings
import app.halia.wait.shortFormName

/** "Reels, escondidos", "Explorar, escondido". [name] is the resource with the name. */
fun Resources.hidden(name: Int): String {
    val text = if (name == R.string.explore) R.string.hidden_one else R.string.hidden_many
    return getString(text, getString(name))
}

/** "Shorts, escondidos", or "Shorts, cupo gastado" for who has a quota. */
fun Resources.hiddenShortForm(app: String, chosen: AppSettings): String {
    val name = shortFormName(app)
    return if (chosen.shortFormQuota) {
        getString(R.string.short_quota_spent, getString(name))
    } else {
        hidden(name)
    }
}
