package app.halia.domain.shortform

/**
 * Reels / Shorts decisions that do not depend on the viewer state. Rules as in v1.
 */
object ShortFormRules {

    /** The bottom navigation bar is looked for below this share of the screen height. */
    const val BOTTOM_NAV_ZONE = 0.78f

    /** Delay before going back after a tap on the Reels / Shorts tab (lets the tap land). */
    const val TAB_BACK_DELAY_MS = 160L

    /** What the daily quota of Reels or Shorts lasts, for who prefers one to hiding them. */
    const val QUOTA_MINUTES = 10

    fun isQuotaSpent(seconds: Int): Boolean = seconds >= QUOTA_MINUTES * 60

    /** Top edge (px) of the zone where the bottom navigation tabs are expected. */
    fun bottomNavTop(screenHeight: Int): Int = (screenHeight * BOTTOM_NAV_ZONE).toInt()

    /** A tapped Reels / Shorts element counts as the navigation tab only inside the bottom zone. */
    fun isInBottomNav(top: Int, screenHeight: Int): Boolean = top >= bottomNavTop(screenHeight)
}
