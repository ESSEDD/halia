package app.halia.settings

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.halia.design.BasicRow
import app.halia.design.Halia
import app.halia.design.HaliaType
import app.halia.design.button
import app.halia.words.clock

/** A time of the day, in minutes from midnight, chosen in Android's own clock. */
@Composable
fun TimeRow(title: String, minutes: Int, onChange: (Int) -> Unit) {
    val context = LocalContext.current
    val isDark = Halia.colors.isDark
    BasicRow(
        title,
        null,
        Modifier.button(
            RoundedCornerShape(12.dp),
            { pickTime(context, isDark, minutes, onChange) }
        ),
        trailing = { Text(clock(minutes), style = HaliaType.line) }
    )
}

private fun pickTime(context: Context, isDark: Boolean, minutes: Int, onChange: (Int) -> Unit) {
    val theme = if (isDark) {
        android.R.style.Theme_DeviceDefault_Dialog_Alert
    } else {
        android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
    }
    TimePickerDialog(
        context,
        theme,
        { _, hour, minute -> onChange(hour * 60 + minute) },
        minutes / 60,
        minutes % 60,
        true
    ).show()
}
