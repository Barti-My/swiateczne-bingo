package pl.bingo.swiateczne

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

class BingoModel(app: Application) : AndroidViewModel(app) {
    private val pamiec = app.getSharedPreferences("bingo", Context.MODE_PRIVATE)

    var adres by mutableStateOf(pamiec.getString("adres", "")!!)
        private set
    var token by mutableStateOf(pamiec.getString("token", null))
        private set
    var gra by mutableStateOf<Gra?>(null)
        private set
    var brakPolaczenia by mutableStateOf(false)
        private set
    var szuka by mutableStateOf(false)
        private set
    var zajety by mutableStateOf(false)
        private set
    val komunikaty = Channel<String>(Channel.BUFFERED)

    // Odliczamy według zegara serwera, bo zegary telefonów mogą się różnić.
    private var przesuniecie = 0L
    fun teraz() = if (gra == null) System.currentTimeMillis() else SystemClock.elapsedRealtime() + przesuniecie

    fun ustawAdres(v: String) {
        adres = v.trim().removePrefix("http://").trimEnd('/')
        pamiec.edit { putString("adres", adres) }
    }

    private fun pelnyAdres() = if (':' in adres) adres else "$adres:$PORT"

    private fun przyjmij(nowa: Gra) {
        brakPolaczenia = false
        // Odpowiedzi mogą przyjść w złej kolejności; starsza nie może nadpisać nowszej.
        if (nowa.rev < (gra?.rev ?: 0)) return
        gra = nowa
        przesuniecie = nowa.now - SystemClock.elapsedRealtime()
    }

    private fun wyloguj(powod: String) {
        token = null
        gra = null
        pamiec.edit { remove("token") }
        komunikaty.trySend(powod)
    }

    fun szukaj(naZyczenie: Boolean = false) {
        if (szuka) return
        viewModelScope.launch {
            szuka = true
            val przed = adres
            val znaleziony = Siec.znajdz()
            // Nie nadpisujemy adresu, który gracz wpisał w trakcie szukania.
            if (znaleziony != null && adres == przed) ustawAdres(znaleziony)
            if (znaleziony == null && naZyczenie) {
                komunikaty.trySend("Nie znalazłem komputera. Wpisz adres widoczny w oknie serwera.")
            }
            szuka = false
        }
    }

    /** Działa, dopóki aplikacja jest na ekranie. */
    suspend fun odswiezaj() {
        var bledy = 0
        while (true) {
            val t = token
            if (t != null) {
                try {
                    val nowa = Siec.stan(pelnyAdres(), t)
                    if (t == token) przyjmij(nowa)
                    bledy = 0
                } catch (e: OdmowaSerwera) {
                    if (e.status == 401 && t == token) wyloguj(e.message!!)
                } catch (_: IOException) {
                    bledy++
                    if (bledy >= 2) brakPolaczenia = true
                    // Komputer mógł dostać inny adres w sieci.
                    if (bledy % 5 == 2) szukaj()
                }
            }
            delay(1000)
        }
    }

    private fun wyslij(nazwa: String, dane: JSONObject = JSONObject(), poSukcesie: () -> Unit = {}) {
        viewModelScope.launch {
            zajety = true
            try {
                val (t, nowa) = Siec.akcja(pelnyAdres(), nazwa, token, dane)
                if (t != token) {
                    token = t
                    pamiec.edit { putString("token", t) }
                }
                przyjmij(nowa)
                poSukcesie()
            } catch (e: OdmowaSerwera) {
                if (e.status == 401) wyloguj(e.message!!) else komunikaty.trySend(e.message!!)
            } catch (_: IOException) {
                komunikaty.trySend("Brak połączenia z komputerem. Sprawdź Wi-Fi i spróbuj ponownie.")
            } finally {
                zajety = false
            }
        }
    }

    fun dolacz(imie: String) = wyslij("join", JSONObject().put("name", imie))
    fun wpisz(pole: Int, tekst: String, ok: () -> Unit) =
        wyslij("cell", JSONObject().put("index", pole).put("text", tekst), ok)
    fun odhacz(pole: Int, tak: Boolean) = wyslij("mark", JSONObject().put("index", pole).put("done", tak))
    fun potwierdz(id: String, pole: Int) = wyslij("confirm", JSONObject().put("id", id).put("index", pole))
    fun ustawGodziny(wpisywanie: Long, koniec: Long, ok: () -> Unit) =
        wyslij("times", JSONObject().put("fillUntil", wpisywanie).put("playUntil", koniec), ok)
    fun zacznij() = wyslij("start")
    fun usun(id: String, ok: () -> Unit) = wyslij("kick", JSONObject().put("id", id), ok)
    fun nowaGra() = wyslij("new")
}
