package pl.bingo.swiateczne

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun Aplikacja(m: BingoModel) {
    Box(Modifier.fillMaxSize().background(Swierk).safeDrawingPadding(), Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            val gra = m.gra
            when {
                m.token == null -> Dolaczanie(m)
                gra == null -> Laczenie(m)
                else -> Rozgrywka(m, gra)
            }
        }
    }
}

@Composable
private fun Naglowek(tekst: String) =
    Text(tekst, color = Papier, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp)

@Composable
private fun PoleTekstowe(wartosc: String, zmien: (String) -> Unit, etykieta: String) = OutlinedTextField(
    wartosc, zmien, Modifier.fillMaxWidth(), label = { Text(etykieta) }, singleLine = true,
    colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Papier, unfocusedTextColor = Papier, cursorColor = Papier,
        focusedBorderColor = Papier, unfocusedBorderColor = Mgla,
        focusedLabelColor = Papier, unfocusedLabelColor = Mgla,
    ),
)

@Composable
private fun AdresKomputera(m: BingoModel) {
    PoleTekstowe(m.adres, m::ustawAdres, "Adres komputera, np. 192.168.1.10")
    TextButton({ m.szukaj(naZyczenie = true) }, enabled = !m.szuka, colors = ButtonDefaults.textButtonColors(contentColor = Zloto, disabledContentColor = Mgla)) {
        Text(if (m.szuka) "Szukam komputera w sieci…" else "Znajdź automatycznie")
    }
}

@Composable
private fun Dolaczanie(m: BingoModel) {
    var imie by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { m.szukaj() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(24.dp))
        Naglowek("Świąteczne bingo")
        Text(
            "Wpisz dziewięć rzeczy, które Twoim zdaniem wydarzą się w święta. Odhaczaj je, gdy się spełnią.",
            color = Mgla, fontSize = 17.sp, lineHeight = 24.sp,
        )
        Spacer(Modifier.height(8.dp))
        PoleTekstowe(imie, { imie = it.take(16) }, "Twoje imię")
        AdresKomputera(m)
        Button(
            { m.dolacz(imie) }, Modifier.fillMaxWidth().height(52.dp), shape = Rog,
            enabled = imie.isNotBlank() && m.adres.isNotBlank() && !m.zajety,
            colors = ButtonDefaults.buttonColors(disabledContainerColor = Papier.copy(alpha = .14f), disabledContentColor = Mgla),
        ) { Text("Dołącz do gry", fontSize = 17.sp) }
    }
}

@Composable
private fun Laczenie(m: BingoModel) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(24.dp))
        Naglowek("Łączenie z grą")
        if (m.brakPolaczenia) {
            Text(
                "Nie widzę komputera z grą. Sprawdź, czy serwer jest włączony, a telefon jest w tej samej sieci Wi-Fi.",
                color = Mgla, fontSize = 17.sp, lineHeight = 24.sp,
            )
            AdresKomputera(m)
        } else {
            CircularProgressIndicator(color = Zloto)
        }
    }
}

private sealed interface Okno {
    data class Wpis(val pole: Int) : Okno
    data class Cofnij(val pole: Int) : Okno
    data class OGraczu(val id: String) : Okno
    data object Godziny : Okno
    data object Start : Okno
    data object Nowa : Okno
}

@Composable
private fun Rozgrywka(m: BingoModel, gra: Gra) {
    var okno by remember { mutableStateOf<Okno?>(null) }
    var teraz by remember { mutableLongStateOf(m.teraz()) }
    LaunchedEffect(Unit) {
        while (true) {
            teraz = m.teraz()
            delay(250)
        }
    }
    val ja = gra.ja

    if (m.brakPolaczenia) {
        Column(Modifier.fillMaxWidth().clip(Rog).background(Zurawina).padding(14.dp)) {
            Text("Brak połączenia z komputerem", color = Papier, fontWeight = FontWeight.SemiBold)
            Text("Próbuję połączyć się ponownie. Zmiany na razie się nie zapiszą.", color = Papier)
        }
        Spacer(Modifier.height(16.dp))
    }

    when (gra.phase) {
        "fill" -> {
            Naglowek("Wpisz swoje typy")
            Etap(
                if (gra.fillUntil == null) {
                    if (gra.jestemGospodarzem) "Ustaw godziny, żeby gra mogła się zacząć." else "Godziny ustawi ${gra.gospodarz.name}."
                } else "Wpisywanie do ${godzina(gra.fillUntil)}, zostało ${zostalo(gra.fillUntil - teraz)}",
                if (gra.players.size < gra.minPlayers) "Do gry potrzeba co najmniej ${gra.minPlayers} osób."
                else gra.playUntil?.let { "Koniec gry ${godzina(it)}" },
            )
        }
        "play" -> {
            Naglowek("Gra trwa")
            Etap("Koniec ${godzina(gra.playUntil!!)}, zostało ${zostalo(gra.playUntil - teraz)}", "Dotknij pola, gdy coś się wydarzy. Potwierdzić muszą to dwie osoby.")
        }
        else -> Koniec(gra)
    }
    Spacer(Modifier.height(20.dp))

    Plansza(
        ja.cells,
        zacheta = gra.phase == "fill",
        klik = when (gra.phase) {
            "fill" -> { i -> okno = Okno.Wpis(i) }
            "play" -> { i ->
                val c = ja.cells[i]
                when {
                    c.text.isEmpty() -> m.komunikaty.trySend("To pole zostało puste.")
                    c.done || c.zgloszono != null -> okno = Okno.Cofnij(i)
                    else -> m.odhacz(i, true)
                }
            }
            else -> null
        },
    )

    if (gra.phase == "play") DoPotwierdzenia(m, gra)

    if (gra.jestemGospodarzem) {
        Spacer(Modifier.height(20.dp))
        PrzyciskiGospodarza(m, gra) { okno = it }
    }

    Spacer(Modifier.height(28.dp))
    Text("Gracze (${gra.players.size} z ${gra.maxPlayers})", color = Papier, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    Spacer(Modifier.height(4.dp))
    val kolejnosc = if (gra.phase == "fill") gra.players
    else gra.players.sortedByDescending { it.lines * 100 + it.done + if (it.done == 9) 10_000 else 0 }
    kolejnosc.forEachIndexed { i, p ->
        if (i > 0) HorizontalDivider(color = Mgla.copy(alpha = .25f))
        WierszGracza(p, gra) { okno = Okno.OGraczu(p.id) }
    }

    val zamknij = { okno = null }
    when (val o = okno) {
        null -> Unit
        // Okna, które straciły sens po zmianie etapu, znikają same.
        is Okno.Wpis -> if (gra.phase == "fill") OknoWpisu(o.pole, ja.cells[o.pole].text, m.zajety, zamknij) { m.wpisz(o.pole, it, zamknij) }
        else LaunchedEffect(Unit) { zamknij() }
        is Okno.Cofnij -> if (gra.phase == "play") Potwierdzenie(
            if (ja.cells[o.pole].done) "Cofnąć odhaczenie?" else "Wycofać zgłoszenie?",
            "${ja.cells[o.pole].text}\n\nJeśli zgłosisz to ponownie, dwie osoby znów będą musiały potwierdzić.",
            if (ja.cells[o.pole].done) "Cofnij" else "Wycofaj", zamknij,
        ) { m.odhacz(o.pole, false); zamknij() } else LaunchedEffect(Unit) { zamknij() }
        is Okno.OGraczu -> gra.players.find { it.id == o.id }?.let { p ->
            OknoGracza(p, wpisywanie = gra.phase == "fill", zamknij,
                usun = if (gra.jestemGospodarzem && p.id != gra.me && gra.phase != "ended") ({ m.usun(p.id, zamknij) }) else null)
        }
        Okno.Godziny -> OknoGodzin(gra, m.zajety, teraz, zamknij) { a, b -> m.ustawGodziny(a, b, zamknij) }
        Okno.Start -> Potwierdzenie(
            "Zacząć od razu?", "Nikt nie będzie już mógł nic wpisać. Pustych pól nie da się odhaczyć.", "Zacznij grę", zamknij,
        ) { m.zacznij(); zamknij() }
        Okno.Nowa -> Potwierdzenie(
            "Zacząć nową grę?", "Gracze zostaną, ale wszystkie plansze i wyniki znikną.", "Nowa gra", zamknij,
        ) { m.nowaGra(); zamknij() }
    }
}

@Composable
private fun Etap(glowne: String, dodatkowe: String?) {
    Spacer(Modifier.height(6.dp))
    Text(glowne, color = Papier, fontSize = 17.sp, lineHeight = 23.sp)
    if (dodatkowe != null) Text(dodatkowe, color = Mgla, fontSize = 15.sp, lineHeight = 21.sp)
}

/** Zgłoszenia innych graczy, na które jeszcze nie odpowiedzieliśmy, od najstarszego. */
@Composable
private fun DoPotwierdzenia(m: BingoModel, gra: Gra) {
    val lista = gra.players.filter { it.id != gra.me }
        .flatMap { p -> p.cells.mapIndexed { i, c -> Triple(p, i, c) } }
        .filter { (_, _, c) -> c.zgloszono != null && !c.mojGlos }
        .sortedBy { it.third.zgloszono }
    if (lista.isEmpty()) return
    Spacer(Modifier.height(20.dp))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Papier).padding(16.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Text("Czy to się wydarzyło?", color = Atrament, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        lista.forEach { (p, i, c) ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(c.text, color = Atrament, fontSize = 16.sp, lineHeight = 21.sp)
                    Text("${p.name}, ${c.glosy} z ${gra.votesNeeded} potwierdzeń", color = Atrament.copy(alpha = .75f), fontSize = 14.sp)
                }
                Button({ m.potwierdz(p.id, i) }, shape = Rog, enabled = !m.zajety) { Text("Potwierdź") }
            }
        }
    }
}

@Composable
private fun Koniec(gra: Gra) {
    val w = gra.result!!
    val zwyciezcy = gra.players.filter { it.id in w.winners }
    val wygralem = gra.me in w.winners
    Naglowek(
        when {
            zwyciezcy.isEmpty() -> "Nikt nie wygrał"
            zwyciezcy.size > 1 -> "Remis"
            wygralem -> "Wygrywasz!"
            else -> "Wygrywa ${zwyciezcy[0].name}"
        },
    )
    val p = zwyciezcy.firstOrNull()
    Etap(
        when {
            p == null -> "Czas minął, a nikt niczego nie odhaczył."
            w.full -> "Pierwsza pełna plansza."
            zwyciezcy.size > 1 -> "${zwyciezcy.joinToString(", ") { it.name }}: po ${linie(p.lines)} i ${p.done} z 9 pól."
            else -> "Czas minął. Najlepszy wynik: ${linie(p.lines)} i ${p.done} z 9 pól."
        },
        if (gra.jestemGospodarzem) null else "Nową grę może zacząć ${gra.gospodarz.name}.",
    )
}

@Composable
private fun PrzyciskiGospodarza(m: BingoModel, gra: Gra, otworz: (Okno) -> Unit) {
    val obrys = ButtonDefaults.outlinedButtonColors(contentColor = Papier)
    val mod = Modifier.fillMaxWidth().heightIn(min = 50.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            gra.phase == "ended" -> Button({ otworz(Okno.Nowa) }, mod, !m.zajety, Rog) { Text("Nowa gra") }
            gra.playUntil == null -> Button({ otworz(Okno.Godziny) }, mod, shape = Rog) { Text("Ustaw godziny") }
            else -> {
                OutlinedButton({ otworz(Okno.Godziny) }, mod, shape = Rog, colors = obrys) {
                    Text(if (gra.phase == "fill") "Zmień godziny" else "Zmień koniec gry")
                }
                if (gra.phase == "fill") OutlinedButton({ otworz(Okno.Start) }, mod, shape = Rog, colors = obrys) { Text("Zacznij od razu") }
            }
        }
    }
}

@Composable
private fun WierszGracza(p: Gracz, gra: Gra, klik: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable(onClickLabel = "Szczegóły", onClick = klik)
            .padding(vertical = 12.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        MiniPlansza(p.cells, if (gra.phase == "fill") p.filled else null)
        Column(Modifier.weight(1f)) {
            Text(
                if (p.id == gra.me) "${p.name} (Ty)" else p.name,
                color = Papier, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (p.id == gra.host) Text("Gospodarz", color = Mgla, fontSize = 14.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (gra.phase == "fill") Text("${p.filled} z 9 wpisów", color = Mgla, fontSize = 15.sp)
            else {
                Text(linie(p.lines), color = if (p.lines > 0) Zloto else Papier, fontSize = 17.sp)
                Text("${p.done} z 9 pól", color = Mgla, fontSize = 14.sp)
            }
        }
    }
}
