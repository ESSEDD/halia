package app.halia.words

import android.content.res.Resources
import app.halia.R

/** "Reels, escondidos", "Explorar, escondido". [name] is the resource with the name. */
fun Resources.hidden(name: Int): String {
    val text = if (name == R.string.explore) R.string.hidden_one else R.string.hidden_many
    return getString(text, getString(name))
}
