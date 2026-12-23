package pl.bingo.swiateczne

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** Bez reguły testowej Compose, bo ta zawiesza się na każdym oknie dialogowym z polem tekstowym. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-w400dp-h880dp-xhdpi")
class OknoWpisuTest {
    private fun widoki(v: View): List<View> =
        listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { widoki(v.getChildAt(it)) } else emptyList()

    private fun wezly(): List<SemanticsNode> = widoki(ShadowDialog.getLatestDialog().window!!.decorView)
        .filterIsInstance<RootForTest>().flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }

    private fun chwila() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))

    @Test fun wpisanyTekstTrafiaDoZapisu() {
        var zapisane: String? = null
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent { BingoTheme { OknoWpisu(0, "", false, {}) { zapisane = it } } }
        chwila()
        fun wpisz(t: String) {
            wezly().first { SemanticsActions.SetText in it.config }.config[SemanticsActions.SetText].action!!(AnnotatedString(t))
            chwila()
        }
        wpisz("Wujek zaśnie przy stole")
        wpisz("x".repeat(61)) // za długi tekst jest odrzucany
        val widok = ShadowDialog.getLatestDialog().window!!.decorView
        val obraz = Bitmap.createBitmap(widok.width, widok.height, Bitmap.Config.ARGB_8888)
        widok.draw(Canvas(obraz))
        File("build/zrzuty").mkdirs()
        File("build/zrzuty/2-wpis.png").outputStream().use { obraz.compress(Bitmap.CompressFormat.PNG, 100, it) }
        wezly().first { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Zapisz" } == true }
            .config[SemanticsActions.OnClick].action!!()
        assertEquals("Wujek zaśnie przy stole", zapisane)
    }
}
