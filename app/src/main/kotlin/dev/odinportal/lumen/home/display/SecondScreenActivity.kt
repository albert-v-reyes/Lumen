package dev.odinportal.lumen.home.display

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.odinportal.lumen.home.LumenApp
import dev.odinportal.lumen.home.theme.Lumen
import dev.odinportal.lumen.home.theme.LumenTheme
import dev.odinportal.lumen.home.theme.su
import dev.odinportal.lumen.home.images.LumenImages
import dev.odinportal.lumen.home.ui.ArtImage
import dev.odinportal.lumen.home.ui.ArtOrGeneratedCover
import dev.odinportal.lumen.home.ui.GameLogo
import dev.odinportal.lumen.home.ui.LText
import kotlinx.coroutines.launch

/**
 * The second screen ([SecondScreen]): the game's art full screen under a soft dim, its logo or name and its play time.
 * Its window never takes keys, so the controller stays with Lumen or the game; it takes touches only while the dock
 * ([SecondScreenDock]) has apps, a tap opening one on this screen. It closes when it isn't where [SecondScreen.target]
 * says (the display went, the setting was turned off, Android moved it).
 */
open class SecondScreenActivity : ComponentActivity() {
    private var attachedTo: Int? = null

    /** [SecondScreenHomeActivity]: the second screen's home, started by Android, not by [SecondScreen.showFrom]. */
    protected open val isHome: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = LumenApp.graph(this)
        val second = graph.secondScreen
        val displayId = display.displayId
        if (isHome) {
            // a home takes keys and touches as any home does: Android gives it focus on its own
            attachedTo = displayId
            showContent(graph, second, alwaysTouchable = true)
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        if (!second.attach(displayId)) {
            finish()
            return
        }
        attachedTo = displayId
        lifecycleScope.launch { second.target.collect { if (it != displayId) close() } }
        showContent(graph, second, alwaysTouchable = false)
    }

    private fun showContent(graph: dev.odinportal.lumen.home.AppGraph, second: SecondScreen, alwaysTouchable: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        // touches only with a dock to tap: without one the panel stays as it was, display only
        val dockApps = graph.shellPreferences.dockApps
        if (!alwaysTouchable) lifecycleScope.launch {
            dockApps.collect { apps ->
                if (apps.isEmpty()) window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
            }
        }
        setContent {
            val settings by graph.uiSettings.collectAsStateWithLifecycle()
            val content by second.content.collectAsStateWithLifecycle()
            val dock by dockApps.collectAsStateWithLifecycle()
            val shown = remember(dock) { SecondScreenDock.shown(dock) { packageManager.getLaunchIntentForPackage(it) != null } }
            LumenTheme(settings = settings, reducedMotion = settings.reducedMotion) {
                SecondScreenView(content, shown, ::openDockApp)
            }
        }
    }

    /**
     * Opens a dock app on this screen. The window is focusable never, so a tap on it doesn't take the controller from the
     * game; the app opened here does (Android gives a new app focus), and a tap on the other screen gives it back.
     */
    private fun openDockApp(packageName: String) {
        val displayId = attachedTo ?: return
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return
        runCatching { startActivity(intent, ActivityOptions.makeBasic().setLaunchDisplayId(displayId).toBundle()) }
            .onFailure { Log.w(TAG, "dock app $packageName not opened on display $displayId", it) }
    }

    /**
     * This became the focused activity (its display the focused one), though its window takes no keys: a key now would
     * wait on it until Android called Lumen not responding. Lumen in front takes focus back; behind a game (Android
     * brought this forward on its own) it closes, which hands focus back to the game. It comes back with Lumen.
     */
    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        if (!isTopResumedActivity || attachedTo == null) return
        val second = LumenApp.graph(this).secondScreen
        // the home can hold focus (it takes keys), so behind a game it stays; Lumen in front takes focus back
        if (isHome) {
            if (second.isLumenInFront) second.refocusLumen(this)
            return
        }
        if (!second.onSecondScreenFocused(this)) close()
    }

    override fun onStart() {
        super.onStart()
        if (!isHome) attachedTo?.let { LumenApp.graph(this).secondScreen.setVisible(it, true) }
    }

    override fun onStop() {
        if (!isHome) attachedTo?.let { LumenApp.graph(this).secondScreen.setVisible(it, false) }
        super.onStop()
    }

    /** Android moves a removed display's tasks to the main display: this one never stays there. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (isHome) return
        if (attachedTo != null && display.displayId != attachedTo) close()
    }

    override fun onDestroy() {
        attachedTo?.let { LumenApp.graph(this).secondScreen.detach(it) }
        attachedTo = null
        super.onDestroy()
    }

    private fun close() {
        attachedTo?.let { LumenApp.graph(this).secondScreen.detach(it) }
        attachedTo = null
        if (!isFinishing) finishAndRemoveTask()
    }
}

/**
 * Selene's loading-screen look, still: the art, a radial dim, the logo (or name) and the play time under it; the dock's
 * apps ([dock], package names) in a row along the foot, with or without a game.
 */
@Composable
fun SecondScreenView(content: SecondScreenContent?, dock: List<String> = emptyList(), onOpen: (String) -> Unit = {}) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (content != null) GameArtView(content)
        if (dock.isNotEmpty()) Dock(dock, onOpen, Modifier.align(Alignment.BottomCenter).padding(bottom = DOCK_BOTTOM.su))
    }
}

/** The dock: each app's tile art in a rounded square on glass, a tap opening it. */
@Composable
private fun Dock(dock: List<String>, onOpen: (String) -> Unit, modifier: Modifier) {
    val colors = Lumen.colors
    val scale = Lumen.scale
    val shape = RoundedCornerShape(DOCK_RADIUS.su)
    val decode = scale.px(DOCK_TILE).toInt()
    Row(
        modifier
            .background(colors.glass86, RoundedCornerShape((DOCK_RADIUS + DOCK_PAD).su))
            .padding(DOCK_PAD.su)
            .testTag(DOCK_TAG),
        horizontalArrangement = Arrangement.spacedBy(DOCK_GAP.su),
    ) {
        dock.forEach { packageName ->
            Box(
                Modifier
                    .size(DOCK_TILE.su)
                    .clip(shape)
                    .background(colors.inkAt(0.12f))
                    .clickable { onOpen(packageName) }
                    .semantics { contentDescription = packageName }
                    .testTag(dockTileTag(packageName)),
            ) {
                ArtImage(LumenImages.appTileModel(packageName), Modifier.fillMaxSize(), decode, decode, fallback = {})
            }
        }
    }
}

/** The game's art full screen under the dim, its logo or name and its play time. */
@Composable
private fun GameArtView(content: SecondScreenContent) {
    Box(Modifier.fillMaxSize()) {
        val game = content.game
        val scale = Lumen.scale
        ArtOrGeneratedCover(game, content.art, Modifier.fillMaxSize(), decodeWidth = null, decodeHeight = scale.px(scale.viewHeightSu).toInt())
        val dim = remember {
            Brush.radialGradient(0f to Color.Black.copy(alpha = DIM_CENTRE), 1f to Color.Black.copy(alpha = DIM_EDGE))
        }
        Box(Modifier.fillMaxSize().background(dim))
        Column(
            Modifier.align(Alignment.Center).padding(48.su),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.su),
        ) {
            val name = @Composable {
                LText(
                    game.title,
                    Lumen.typography.display,
                    Modifier.widthIn(max = (scale.viewWidthSu * 0.8f).su),
                    maxLines = 3,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }
            val logo = game.logoArt
            if (logo != null) {
                GameLogo(
                    logo,
                    Modifier.widthIn(max = (scale.viewWidthSu * 0.7f).su).height((scale.viewHeightSu * 0.4f).su),
                    alignment = Alignment.Center,
                    fallback = name,
                )
            } else {
                name()
            }
            content.playTime?.let { LText(it, Lumen.typography.title, color = Lumen.colors.ink85, maxLines = 1) }
        }
    }
}

private const val DIM_CENTRE = 0.35f
private const val DIM_EDGE = 0.7f
private const val TAG = "LumenSecondScreen"

// su, on a 1080-line screen
private const val DOCK_TILE = 120f
private const val DOCK_GAP = 20f
private const val DOCK_PAD = 14f
private const val DOCK_RADIUS = 22f
private const val DOCK_BOTTOM = 36f

internal const val DOCK_TAG = "secondScreenDock"
internal fun dockTileTag(packageName: String) = "dockTile:$packageName"
