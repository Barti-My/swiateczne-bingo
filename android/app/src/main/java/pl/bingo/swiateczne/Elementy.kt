package pl.bingo.swiateczne

import android.app.DatePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.floor
import kotlin.math.sin
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

val Papier = Color(0xFFF6EFDF)
val Atrament = Color(0xFF23302B)
val Zurawina = Color(0xFFB3262E)
val Zloto = Color(0xFFFFC93C)
val Mgla = Color(0xFFFFD9D2)
val Rog = RoundedCornerShape(8.dp)

@Composable
fun BingoTheme(tresc: @Composable () -> Unit) = MaterialTheme(
    lightColorScheme(
        primary = Zurawina, onPrimary = Color.White, surface = Papier, onSurface = Atrament,
        surfaceContainerHigh = Papier, onSurfaceVariant = Color(0xFF4C5A54), outline = Color(0xFF7C8780),
    ),
    content = tresc,
)

private val LINIE = listOf(
    listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), listOf(0, 3, 6),
    listOf(1, 4, 7), listOf(2, 5, 8), listOf(0, 4, 8), listOf(2, 4, 6),
)

private fun wLinii(c: List<Pole>) = LINIE.filter { l -> l.all { c[it].done } }.flatten().toSet()

private val BarwyPol = listOf(
    Color(0xFF0B7A43), Color(0xFF1D5FC4), Color(0xFFC2186B),
    Color(0xFFC2410C), Color(0xFF7A35B8), Color(0xFF00747C),
    Color(0xFFC2186B), Color(0xFF0B7A43), Color(0xFF1D5FC4),
)

/** Pola są kolorowymi prezentami. Zgłoszone się trzęsą, zaliczone są złote, a w ukończonej linii błyszczą. */
@Composable
fun Plansza(cells: List<Pole>, zacheta: Boolean = false, klik: ((Int) -> Unit)?) {
    val zlote = wLinii(cells)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).laskaCukrowa(LocalCzas.current).padding(11.dp)
            .background(Papier, RoundedCornerShape(16.dp)).padding(8.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        for (r in 0..2) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in 0..2) Kratka(r * 3 + k, cells[r * 3 + k], r * 3 + k in zlote, zacheta, klik, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Kratka(i: Int, c: Pole, wLinii: Boolean, zacheta: Boolean, klik: ((Int) -> Unit)?, modifier: Modifier) {
    val czas = LocalCzas.current
    val drgnij = LocalHapticFeedback.current
    val dotyk = remember { MutableInteractionSource() }
    val wcisniete by dotyk.collectIsPressedAsState()
    val ugiecie by animateFloatAsState(if (wcisniete) .88f else 1f, spring(.35f, 700f), label = "ugiecie")
    val podskok = remember { Animatable(1f) }
    var bylo by remember { mutableStateOf(c.done) }
    LaunchedEffect(c.done) {
        if (c.done && !bylo) {
            podskok.snapTo(.4f)
            podskok.animateTo(1f, spring(.3f, 260f))
        }
        bylo = c.done
    }
    val pusty = c.text.isEmpty()
    val czeka = c.zgloszono != null
    val ksztalt = RoundedCornerShape(14.dp)
    val tlo by animateColorAsState(if (c.done) Zloto else BarwyPol[i], tween(350), label = "tlo")
    Box(
        modifier.aspectRatio(.92f).wskok(i)
            .graphicsLayer {
                val t = czas.value
                val oddech = when {
                    pusty && zacheta -> 1 + .035f * sin(t * 3.5f + i * .8f)
                    wLinii -> 1 + .025f * sin(t * 4f - i * .7f)
                    else -> 1f
                }
                scaleX = ugiecie * podskok.value * oddech
                scaleY = scaleX
                rotationZ = if (czeka) 2.6f * sin(t * 11f + i) else (1 - podskok.value) * 25f
            }
            .clip(ksztalt)
            .drawBehind {
                drawRect(tlo)
                // Wstążka prezentu.
                if (!c.done) {
                    val w = size.width * .16f
                    drawRect(Color.White.copy(alpha = .13f), Offset((size.width - w) / 2, 0f), Size(w, size.height))
                    drawRect(Color.White.copy(alpha = .13f), Offset(0f, (size.height - w) / 2), Size(size.width, w))
                }
                if (wLinii) {
                    val x = ((czas.value * .55f - i * .12f).let { it - floor(it) } * 2.6f - .8f) * size.width
                    val pas = size.width * .45f
                    drawRect(Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = .75f), Color.Transparent),
                        Offset(x, 0f), Offset(x + pas, pas * .5f),
                    ))
                }
            }
            .then(
                when {
                    czeka -> Modifier.drawWithContent {
                        drawContent()
                        drawRoundRect(
                            Zloto.copy(alpha = .75f + .25f * sin(czas.value * 7f)),
                            cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(8.dp.toPx()),
                        )
                    }
                    wLinii -> Modifier.border(3.dp, Color(0xFFE11D48), ksztalt)
                    else -> Modifier
                },
            )
            .then(
                if (klik != null) Modifier.clickable(dotyk, null) {
                    drgnij.performHapticFeedback(HapticFeedbackType.LongPress)
                    klik(i)
                } else Modifier,
            )
            .semantics { if (c.done) stateDescription = "Odhaczone" else if (czeka) stateDescription = "Czeka na potwierdzenie" }
            .padding(8.dp),
        Alignment.Center,
    ) {
        if (czeka) Text(
            "Głosy: ${c.glosy} z 2", Modifier.align(Alignment.BottomCenter),
            color = Color.White, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.ExtraBold,
        )
        if (c.done) Canvas(Modifier.align(Alignment.TopCenter).size(18.dp)) {
            rotate(12f * sin(czas.value * 3f + i)) { gwiazda(center, size.width / 2, Color(0xFFE11D48)) }
        }
        BasicText(
            if (!pusty) c.text else if (zacheta) "Wpisz" else "Puste",
            Modifier.padding(top = if (c.done) 18.dp else 0.dp, bottom = if (czeka) 16.dp else 0.dp),
            style = TextStyle(
                color = if (c.done) Atrament else Color.White,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
            ),
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(10.sp, 16.sp, 1.sp),
        )
    }
}

/** Podgląd postępu; [wpisane] podajemy, gdy treść pól jest jeszcze ukryta. */
@Composable
fun MiniPlansza(cells: List<Pole>, wpisane: Int?) {
    val zlote = wLinii(cells)
    Canvas(Modifier.size(40.dp)) {
        val odstep = 3.dp.toPx()
        val bok = (size.width - 2 * odstep) / 3
        for (i in 0..8) drawRect(
            when {
                wpisane != null -> if (i < wpisane) Papier else Papier.copy(alpha = .22f)
                i in zlote -> Zloto
                cells[i].done -> Color(0xFFFF8A3D)
                else -> Papier.copy(alpha = .22f)
            },
            Offset((i % 3) * (bok + odstep), (i / 3) * (bok + odstep)), Size(bok, bok),
        )
    }
}

@Composable
fun Potwierdzenie(tytul: String, opis: String, przycisk: String, zamknij: () -> Unit, tak: () -> Unit) = AlertDialog(
    zamknij, title = { Text(tytul) }, text = { Text(opis) },
    confirmButton = { TextButton(tak) { Text(przycisk) } },
    dismissButton = { TextButton(zamknij) { Text("Anuluj") } },
)

@Composable
fun OknoWpisu(pole: Int, tekst: String, zajety: Boolean, zamknij: () -> Unit, zapisz: (String) -> Unit) {
    var v by remember(pole) { mutableStateOf(TextFieldValue(tekst, TextRange(tekst.length))) }
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fokus.requestFocus() }
    AlertDialog(
        zamknij,
        title = { Text("Co się wydarzy?") },
        text = {
            OutlinedTextField(
                v, { if (it.text.length <= 60) v = it }, Modifier.fillMaxWidth().focusRequester(fokus),
                placeholder = { Text("Wujek zaśnie przy stole") },
                supportingText = { Text("${v.text.length} z 60 znaków") },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { if (!zajety) zapisz(v.text) },
            )
        },
        confirmButton = { TextButton({ zapisz(v.text) }, enabled = !zajety) { Text("Zapisz") } },
        dismissButton = { TextButton(zamknij) { Text("Anuluj") } },
    )
}

@Composable
fun OknoGracza(p: Gracz, wpisywanie: Boolean, zamknij: () -> Unit, usun: (() -> Unit)?) {
    var pewny by remember { mutableStateOf(false) }
    AlertDialog(
        zamknij,
        title = { Text(p.name) },
        text = {
            Text(
                when {
                    pewny -> "Usunąć tego gracza z gry? Jego plansza przepadnie."
                    wpisywanie -> "Wpisane pola: ${p.filled} z 9."
                    else -> "Wynik: ${linie(p.lines)} i ${p.done} z 9 pól."
                } + if (pewny) "" else "\n\nWpisy widzi tylko ich autor. Inni zobaczą dany wpis dopiero wtedy, gdy zostanie zgłoszony do potwierdzenia.",
            )
        },
        confirmButton = { TextButton(zamknij) { Text(if (pewny) "Anuluj" else "Zamknij") } },
        dismissButton = usun?.let { { TextButton({ if (pewny) it() else pewny = true }) { Text("Usuń gracza") } } },
    )
}

private val strefa get() = ZoneId.systemDefault()
private fun Long.data() = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), strefa)
private fun LocalDateTime.ms() = atZone(strefa).toInstant().toEpochMilli()

/** Domyślnie Wigilia: wpisywanie do 17:00, koniec o 22:00. */
private fun domyslne(teraz: Long): Pair<Long, Long> {
    val t = teraz.data()
    val wigilia = LocalDate.of(t.year, 12, 24)
    val wpisy = wigilia.atTime(17, 0)
    if (t.isBefore(wpisy)) return wpisy.ms() to wigilia.atTime(22, 0).ms()
    val za = t.plusHours(1).withMinute(0).withSecond(0).withNano(0).plusHours(1)
    return za.ms() to za.plusHours(4).ms()
}

@Composable
fun OknoGodzin(gra: Gra, zajety: Boolean, teraz: Long, zamknij: () -> Unit, zapisz: (Long, Long) -> Unit) {
    val d = remember { domyslne(teraz) }
    var wpisy by remember { mutableStateOf(gra.fillUntil ?: d.first) }
    var koniec by remember { mutableStateOf(gra.playUntil ?: d.second) }
    val wpisywanie = gra.phase == "fill"
    val blad = when {
        wpisywanie && wpisy <= teraz -> "Koniec wpisywania musi być w przyszłości."
        wpisywanie && koniec <= wpisy -> "Koniec gry musi być później niż koniec wpisywania."
        koniec <= teraz -> "Koniec gry musi być w przyszłości."
        else -> null
    }
    AlertDialog(
        zamknij,
        title = { Text(if (wpisywanie) "Godziny gry" else "Koniec gry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (wpisywanie) Termin("Koniec wpisywania", wpisy) { wpisy = it }
                Termin("Koniec gry", koniec) { koniec = it }
                if (blad != null) Text(blad, color = Zurawina)
            }
        },
        confirmButton = { TextButton({ zapisz(wpisy, koniec) }, enabled = blad == null && !zajety) { Text("Zapisz") } },
        dismissButton = { TextButton(zamknij) { Text("Anuluj") } },
    )
}

@Composable
private fun Termin(nazwa: String, ms: Long, zmien: (Long) -> Unit) {
    val ctx = LocalContext.current
    val t = ms.data()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(nazwa, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                DatePickerDialog(ctx, { _, r, m, d -> zmien(t.with(LocalDate.of(r, m + 1, d)).ms()) }, t.year, t.monthValue - 1, t.dayOfMonth).show()
            }, Modifier.weight(1f), shape = Rog) { Text(t.format(DateTimeFormatter.ofPattern("d.MM.yyyy")), maxLines = 1) }
            OutlinedButton({
                TimePickerDialog(ctx, { _, h, m -> zmien(t.with(LocalTime.of(h, m)).ms()) }, t.hour, t.minute, true).show()
            }, shape = Rog) { Text(t.format(DateTimeFormatter.ofPattern("HH:mm"))) }
        }
    }
}

fun godzina(ms: Long): String {
    val t = ms.data()
    val g = t.format(DateTimeFormatter.ofPattern("HH:mm"))
    return if (t.toLocalDate() == LocalDate.now()) g else "${t.format(DateTimeFormatter.ofPattern("d.MM"))}, $g"
}

fun zostalo(ms: Long): String {
    val s = (ms.coerceAtLeast(0) + 999) / 1000
    return when {
        s >= 3600 -> "${s / 3600}\u00A0godz. ${s % 3600 / 60}\u00A0min"
        s >= 60 -> "${s / 60}\u00A0min ${s % 60}\u00A0s"
        else -> "$s s"
    }
}

fun linie(n: Int) = when (n) {
    1 -> "1 linia"
    in 2..4 -> "$n linie"
    else -> "$n linii"
}
