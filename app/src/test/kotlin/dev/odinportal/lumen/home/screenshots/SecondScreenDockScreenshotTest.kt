package dev.odinportal.lumen.home.screenshots

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.request.allowHardware
import dev.odinportal.lumen.core.library.GameArtwork
import dev.odinportal.lumen.core.library.GameEntry
import dev.odinportal.lumen.core.library.GameSource
import dev.odinportal.lumen.core.settings.UiSettings
import dev.odinportal.lumen.home.display.SecondScreenContent
import dev.odinportal.lumen.home.display.SecondScreenView
import dev.odinportal.lumen.home.images.PackageIconFetcher
import dev.odinportal.lumen.home.images.PackageIconKeyer
import dev.odinportal.lumen.home.theme.LumenTheme
import dev.odinportal.lumen.home.ui.GameView
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The AYN Thor's lower panel (3.92", 1080x1240) with the second screen's dock: a game's art and three dock apps, and the
 * dock alone with no game selected. Written to `app/build/screenshots/`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w412dp-h473dp-port-419dpi")
class SecondScreenDockScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val outDir = File("build/screenshots")
    private val artDir = File("build/screenshot-art")
    private val dock = listOf("sample.trackpad" to 0xFF3F7BE0.toInt(), "sample.keyboard" to 0xFFE0703F.toInt(), "sample.recorder" to 0xFF4FB86A.toInt())

    @Test
    fun withGame() = shoot("second-screen-dock", withGame = true)

    @Test
    fun dockOnly() = shoot("second-screen-dock-empty", withGame = false)

    private fun shoot(name: String, withGame: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .allowHardware(false)
                .components {
                    add(PackageIconFetcher.Factory())
                    add(PackageIconKeyer())
                    add(dev.odinportal.lumen.home.images.AppTileFetcher.Factory())
                    add(dev.odinportal.lumen.home.images.AppTileKeyer())
                }
                .build(),
        )
        dev.odinportal.lumen.home.images.AppIcons.clear()
        val packages = shadowOf(context.packageManager)
        dock.forEach { (pkg, color) ->
            packages.installPackage(android.content.pm.PackageInfo().apply { packageName = pkg; applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg } })
            packages.setApplicationIcon(pkg, android.graphics.drawable.AdaptiveIconDrawable(android.graphics.drawable.ColorDrawable(color), Mark()))
        }
        val content = if (withGame) {
            val game = GameEntry(
                "hollow", "Hollow Knight", "com.example.hollow", null, GameSource.ANDROID_NATIVE, null,
                TimeUnit.HOURS.toMillis(41), GameArtwork(heroUri = hero()),
            )
            SecondScreenContent(GameView(game, null), playing = false)
        } else {
            null
        }
        compose.setContent {
            LumenTheme(settings = UiSettings(), reducedMotion = true) {
                Box(Modifier.fillMaxSize().testTag(SHOT)) { SecondScreenView(content, dock.map { it.first }) }
            }
        }
        repeat(6) {
            compose.waitForIdle()
            Thread.sleep(150)
        }
        compose.mainClock.advanceTimeBy(2_000L)
        compose.waitForIdle()
        val bitmap = compose.onNodeWithTag(SHOT).captureToImage().asAndroidBitmap()
        outDir.mkdirs()
        File(outDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** A stand-in hero: a diagonal blue-to-violet gradient. */
    private fun hero(): String {
        artDir.mkdirs()
        val file = File(artDir, "dock-hero.png")
        val bitmap = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { shader = LinearGradient(0f, 0f, 960f, 540f, 0xFF1D3B6E.toInt(), 0xFF6A2C7A.toInt(), Shader.TileMode.CLAMP) }
        Canvas(bitmap).drawRect(0f, 0f, 960f, 540f, paint)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }

    private class Mark : android.graphics.drawable.Drawable() {
        override fun draw(canvas: Canvas) {
            val b = bounds
            val r = b.width() * 0.2f
            canvas.drawRoundRect(b.exactCenterX() - r, b.exactCenterY() - r, b.exactCenterX() + r, b.exactCenterY() + r, r / 3, r / 3, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
        }
        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) = Unit
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
    }

    private companion object {
        const val SHOT = "secondScreenShot"
    }
}
