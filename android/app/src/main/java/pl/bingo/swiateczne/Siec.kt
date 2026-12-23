package pl.bingo.swiateczne

import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

const val PORT = 8765

/** [zgloszono] to czas zgłoszenia pola, które czeka na potwierdzenie przez innych. */
data class Pole(val text: String, val done: Boolean, val zgloszono: Long?, val glosy: Int, val mojGlos: Boolean)

data class Gracz(
    val id: String, val name: String, val filled: Int, val done: Int, val lines: Int, val cells: List<Pole>,
)

data class Wynik(val winners: List<String>, val full: Boolean)

data class Gra(
    val rev: Long, val now: Long, val phase: String, val fillUntil: Long?, val playUntil: Long?,
    val result: Wynik?, val me: String, val host: String, val maxPlayers: Int, val minPlayers: Int,
    val votesNeeded: Int, val players: List<Gracz>,
) {
    val ja get() = players.first { it.id == me }
    val gospodarz get() = players.first { it.id == host }
    val jestemGospodarzem get() = me == host
}

/** Odmowa serwera z komunikatem dla gracza. */
class OdmowaSerwera(val status: Int, message: String) : Exception(message)

private fun <T> JSONArray.lista(f: (Int) -> T) = List(length(), f)
private fun JSONObject.czas(k: String) = if (isNull(k)) null else getLong(k)

private fun gra(o: JSONObject) = Gra(
    rev = o.getLong("rev"), now = o.getLong("now"), phase = o.getString("phase"),
    fillUntil = o.czas("fillUntil"), playUntil = o.czas("playUntil"),
    result = o.optJSONObject("result")?.let { r ->
        val w = r.getJSONArray("winners")
        Wynik(w.lista { w.getString(it) }, r.getString("reason") == "full")
    },
    me = o.getString("me"), host = o.getString("host"), maxPlayers = o.getInt("maxPlayers"),
    minPlayers = o.getInt("minPlayers"), votesNeeded = o.getInt("votesNeeded"),
    players = o.getJSONArray("players").let { a ->
        a.lista { i ->
            val p = a.getJSONObject(i)
            val c = p.getJSONArray("cells")
            Gracz(
                p.getString("id"), p.getString("name"), p.getInt("filled"), p.getInt("done"), p.getInt("lines"),
                c.lista { j -> c.getJSONObject(j).let { Pole(it.getString("text"), it.getBoolean("done"), it.czas("claimedAt"), it.getInt("votes"), it.getBoolean("voted")) } },
            )
        }
    },
)

object Siec {
    private suspend fun zapytaj(adres: String, sciezka: String, token: String?, dane: JSONObject?): JSONObject =
        withContext(Dispatchers.IO) {
            val c = URL("http://$adres/api/$sciezka").openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 3000
                c.readTimeout = 4000
                token?.let { c.setRequestProperty("X-Token", it) }
                if (dane != null) {
                    c.requestMethod = "POST"
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(dane.toString().toByteArray()) }
                }
                val status = c.responseCode
                val tekst = (if (status < 400) c.inputStream else c.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val o = try {
                    JSONObject(tekst)
                } catch (e: JSONException) {
                    throw IOException("To nie jest serwer bingo", e)
                }
                if (status >= 400) throw OdmowaSerwera(status, o.optString("error", "Błąd serwera."))
                o
            } finally {
                c.disconnect()
            }
        }

    suspend fun stan(adres: String, token: String): Gra = gra(zapytaj(adres, "state", token, null))

    /** Zwraca token gracza i nowy stan gry. */
    suspend fun akcja(adres: String, nazwa: String, token: String?, dane: JSONObject): Pair<String, Gra> {
        val o = zapytaj(adres, nazwa, token, dane)
        return o.getString("token") to gra(o.getJSONObject("state"))
    }

    /** Szuka serwera w sieci lokalnej. Zwraca "adres:port" albo null. */
    suspend fun znajdz(): String? = withContext(Dispatchers.IO) {
        try {
            DatagramSocket().use { s ->
                s.broadcast = true
                s.soTimeout = 700
                val cele = NetworkInterface.getNetworkInterfaces().toList()
                    .filter { it.isUp && !it.isLoopback }
                    .flatMap { i -> i.interfaceAddresses.mapNotNull { it.broadcast } }
                    .plus(InetAddress.getByName("255.255.255.255")).distinct()
                val pytanie = "BINGO?".toByteArray()
                repeat(3) {
                    for (cel in cele) {
                        try {
                            s.send(DatagramPacket(pytanie, pytanie.size, cel, PORT))
                        } catch (_: IOException) {
                            // Ta karta sieciowa nie obsługuje rozgłaszania, próbujemy następnej.
                        }
                    }
                    try {
                        val p = DatagramPacket(ByteArray(64), 64)
                        s.receive(p)
                        val port = String(p.data, 0, p.length).removePrefix("BINGO!").toIntOrNull()
                        if (port != null) return@withContext "${p.address.hostAddress}:$port"
                    } catch (_: IOException) {
                        // Brak odpowiedzi w tej próbie.
                    }
                }
                null
            }
        } catch (_: IOException) {
            null
        }
    }
}
