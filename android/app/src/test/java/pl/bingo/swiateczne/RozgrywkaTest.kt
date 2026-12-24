package pl.bingo.swiateczne

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.IdlingPolicies
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** Cała gra na prawdziwych ekranach aplikacji i z prawdziwym serwerem (wymaga Node). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "pl-w400dp-h880dp-xhdpi")
class RozgrywkaTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val adres = "127.0.0.1:8799"
    private val zapis = File.createTempFile("bingo", ".json").also { it.delete() }
    private lateinit var serwer: Process

    @Before fun start() {
        IdlingPolicies.setMasterPolicyTimeout(8, TimeUnit.SECONDS)
        serwer = ProcessBuilder("node", File("../../serwer/serwer.js").canonicalPath)
            .redirectErrorStream(true).redirectOutput(File("build/serwer-test.log"))
            .apply { environment()["PORT"] = "8799"; environment()["PLIK_GRY"] = zapis.path }.start()
    }

    @After fun stop() {
        serwer.destroy()
        serwer.waitFor()
        zapis.delete()
    }

    private fun api(nazwa: String, token: String?, vararg dane: Pair<String, Any>) = runBlocking {
        Siec.akcja(adres, nazwa, token, JSONObject(dane.toMap()))
    }

    private fun widac(tekst: String) = ui.onAllNodesWithText(tekst, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun czekaj(opis: String, warunek: () -> Boolean) {
        repeat(150) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
            ui.mainClock.advanceTimeBy(300)
            ui.waitForIdle()
            if (warunek()) return
            Thread.sleep(40)
        }
        zrzut("blad")
        throw AssertionError("Nie doczekałem się: $opis")
    }

    private fun czekajNa(tekst: String) = czekaj(tekst) { widac(tekst) }
    private fun klik(tekst: String) = ui.onNodeWithText(tekst).performClick()

    private fun zrzut(nazwa: String, okno: Boolean = false) {
        val widok = if (okno) ShadowDialog.getLatestDialog().window!!.decorView else ui.activity.window.decorView
        val obraz = Bitmap.createBitmap(widok.width, widok.height, Bitmap.Config.ARGB_8888)
        widok.draw(Canvas(obraz))
        val plik = File("build/zrzuty/$nazwa.png").apply { parentFile!!.mkdirs() }
        plik.outputStream().use { obraz.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun calaGra() {
        // Zegar przesuwamy sami, w metodzie czekaj().
        ui.mainClock.autoAdvance = false
        czekajNa("Dołącz do gry")
        zrzut("1-dolaczanie")
        ui.onNode(hasSetTextAction() and hasText("Twoje imię")).performTextInput("Marek")
        ui.onNode(hasSetTextAction() and hasText("Adres komputera", substring = true)).performTextReplacement(adres)
        czekaj("start serwera") { runCatching { java.net.Socket("127.0.0.1", 8799).close() }.isSuccess }
        ui.onNodeWithText("Dołącz do gry").performScrollTo().performClick()
        czekajNa("Wpisz swoje typy")

        val ania = api("join", null, "name" to "Ania").first
        val ola = api("join", null, "name" to "Ola").first
        for (i in 0..8) for (t in listOf(ania, ola)) api("cell", t, "index" to i, "text" to "Sekret $i")

        val typy = listOf(
            "Wujek zaśnie przy stole", "Ktoś przypali pierogi", "Kot wejdzie na choinkę",
            "Babcia zapyta o ślub", "Kevin sam w domu w telewizji", "Zabraknie barszczu",
            "Ktoś dostanie skarpetki", "Spadnie śnieg", "Dziadek opowie historię z wojska o czołgu",
        )
        // Okno wpisu sprawdza OknoWpisuTest; tutaj wpisy trafiają na planszę przez serwer.
        val moj = ui.activity.getSharedPreferences("bingo", 0).getString("token", null)
        czekajNa("Ola")
        ui.mainClock.advanceTimeBy(1500)
        zrzut("4a-pusta-plansza")
        typy.forEachIndexed { i, typ ->
            api("cell", moj, "index" to i, "text" to typ)
            if (i == 3) {
                czekajNa(typ)
                zrzut("4b-w-trakcie")
            }
        }
        czekajNa(typy[8])
        czekajNa("Ola")
        ui.onNodeWithText("Ustaw godziny").performScrollTo().performClick()
        czekajNa("Godziny gry")
        if (LocalDateTime.now().isBefore(LocalDate.now().withMonth(12).withDayOfMonth(24).atTime(16, 0))) {
            assertEquals("koniec wpisywania", true, widac("16:00"))
            assertEquals("koniec gry", true, widac("19:45"))
        }
        zrzut("3-godziny", okno = true)
        klik("Zapisz")
        czekajNa("Zacznij od razu")
        zrzut("4-wpisywanie")
        ui.onNodeWithText("Zacznij od razu").performScrollTo().performClick()
        czekajNa("Zacznij grę")
        klik("Zacznij grę")
        czekajNa("Gra trwa")
        assertEquals("cudze wpisy są ukryte", false, widac("Sekret"))

        // Zgłoszenie innego gracza potwierdzamy z ekranu aplikacji.
        api("mark", ania, "index" to 4, "done" to true)
        czekajNa("Sekret 4")
        val ja = api("mark", ola, "index" to 0, "done" to false).second.host
        fun zaliczMoje(i: Int) {
            ui.onNodeWithText(typy[i]).performScrollTo().performClick()
            czekajNa("Czeka")
            if (i == 3) zrzut("5-gra")
            api("confirm", ania, "id" to ja, "index" to i)
            czekaj("zaliczone $i") { !widac("Czeka") }
            if (i == 2) { ui.mainClock.advanceTimeBy(500); zrzut("5a-linia") }
        }
        for (i in 0..3) zaliczMoje(i)
        ui.onNodeWithText("Potwierdź").performScrollTo().performClick()
        czekaj("zgłoszenie znika") { !widac("Sekret") }
        for (i in 4..8) zaliczMoje(i)
        czekajNa("Wygrywasz!")
        ui.mainClock.advanceTimeBy(700)
        zrzut("6-koniec")
        ui.onNodeWithText("Nowa gra").performScrollTo().performClick()
        czekajNa("Zacząć nową grę?")
        ui.onAllNodesWithText("Nowa gra")[1].performClick()
        czekajNa("Wpisz swoje typy")
    }
}
