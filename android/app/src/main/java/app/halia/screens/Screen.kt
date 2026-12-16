package app.halia.screens

import android.view.Gravity
import android.widget.LinearLayout
import app.halia.MainActivity
import app.halia.PrefsManager
import app.halia.R
import app.halia.StatsManager
import app.halia.SupervisedApps
import app.halia.ui.AppMeta
import app.halia.ui.Palette
import app.halia.ui.Ui
import app.halia.ui.W
import app.halia.ui.WRAP
import app.halia.ui.lp

abstract class Screen(protected val act: MainActivity) {
    protected val ui: Ui get() = act.ui
    protected val prefs: PrefsManager get() = act.prefs
    protected val stats: StatsManager get() = act.stats
    protected val supervised: SupervisedApps get() = act.supervised
    protected val metas: List<AppMeta> get() = act.metas

    abstract fun render(root: LinearLayout)
    open fun onTick() {}

    protected fun dp(v: Number) = ui.dp(v)

    /** Big screen title + subtitle block used by Estadísticas / Ajustes / Protección. */
    protected fun LinearLayout.screenTitle(statusPill: String, title: String, subtitle: String, pillRight: String? = null) {
        addView(ui.hbox {
            addView(ui.pill(statusPill, Palette.PRIMARY, Palette.HIGH, iconRes = R.drawable.ic_lock, sp = 11f))
            addView(android.view.View(context).apply { lp(0, 1, 1f) })
            if (pillRight != null) addView(ui.hbox {
                addView(android.view.View(context).apply {
                    background = app.halia.ui.rounded(Palette.PRIMARY, dp(4).toFloat())
                }, LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) })
                addView(ui.text(pillRight, 12f, Palette.ON_VARIANT, W.MEDIUM))
            })
        }.apply { lp(top = dp(6)) })
        addView(ui.text(title, 32f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(top = dp(14)) })
        addView(ui.body(subtitle).apply { lp(top = dp(6), bottom = dp(20)) })
    }

    /** Card header with title, subtitle and an icon bubble on the left. */
    protected fun LinearLayout.cardHeader(icon: Int, title: String, subtitle: String?, iconColor: Int = Palette.PRIMARY, trailing: android.view.View? = null) {
        addView(ui.hbox(Gravity.CENTER_VERTICAL) {
            addView(ui.iconCircle(icon, iconColor, Palette.HIGH, 42, 22))
            addView(ui.vbox {
                addView(ui.headline(title, 19f))
                if (subtitle != null) addView(ui.small(subtitle).apply { lp(top = dp(2)) })
            }.apply { lp(0, WRAP, 1f, start = dp(12)) })
            if (trailing != null) addView(trailing)
        }.apply { lp(bottom = dp(18)) })
    }
}
