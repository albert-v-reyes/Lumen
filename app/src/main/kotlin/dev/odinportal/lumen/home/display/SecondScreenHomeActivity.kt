package dev.odinportal.lumen.home.display

/**
 * The second screen's home (user, 2026-12-11: Home on the Thor's lower panel, after an app opened from the dock, showed
 * the device's own app drawer, not Lumen). Android opens the default home app's second-screen home on Home there; its
 * alias `SecondScreenHome` is on only while [SecondScreen.target] names a display. The same view as
 * [SecondScreenActivity], but a home takes keys and touches, and stays when Lumen is behind a game.
 */
class SecondScreenHomeActivity : SecondScreenActivity() {
    override val isHome: Boolean = true
}
