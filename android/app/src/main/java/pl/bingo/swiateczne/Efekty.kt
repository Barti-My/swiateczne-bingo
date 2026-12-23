package pl.bingo.swiateczne

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay

val TloEkranu = Brush.verticalGradient(listOf(Color(0xFF5E0A2A), Color(0xFFB0163E), Color(0xFF7D0F3A)))
val Barwy = listOf(
    Color(0xFFFFC93C), Color(0xFF3DDC84), Color(0xFF4DB8FF), Color(0xFFFF6FB5), Color(0xFFFF8A3D), Color.White,
)

/** Wspólny zegar ciągłych animacji, w sekundach. Stoi, gdy w telefonie wyłączono animacje. */
val LocalCzas = staticCompositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }

private suspend fun animacjeWylaczone() = currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f

@Composable
fun rememberCzas(): State<Float> {
    val czas = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (animacjeWylaczone()) return@LaunchedEffect
        val start = withInfiniteAnimationFrameNanos { it }
        while (true) withInfiniteAnimationFrameNanos { czas.floatValue = (it - start) / 1e9f }
    }
    return czas
}

/** Powtarzalna "losowa" liczba od 0 do 1. */
private fun los(i: Int, k: Int): Float {
    val x = sin(i * 127.1f + k * 311.7f) * 43758.547f
    return x - floor(x)
}

private fun reszta(x: Float) = x - floor(x)

fun DrawScope.gwiazda(srodek: Offset, r: Float, kolor: Color) {
    val p = Path()
    for (i in 0 until 10) {
        val promien = if (i % 2 == 0) r else r * .45f
        val a = i * PI.toFloat() / 5
        val x = srodek.x + promien * sin(a)
        val y = srodek.y - promien * cos(a)
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, kolor)
}

@Composable
fun Snieg() {
    val czas = LocalCzas.current
    Canvas(Modifier.fillMaxSize()) {
        val t = czas.value
        for (i in 0 until 70) {
            val glebia = .35f + .65f * los(i, 1)
            val x = los(i, 2) * size.width + sin(t * (.4f + los(i, 3)) + i) * 14.dp.toPx()
            val y = reszta(los(i, 4) + t * .055f * (glebia + .3f)) * (size.height + 20.dp.toPx()) - 10.dp.toPx()
            drawCircle(Color.White.copy(alpha = .2f + .45f * glebia), 3.6.dp.toPx() * glebia, Offset(x, y))
        }
    }
}

@Composable
fun Lampki() {
    val czas = LocalCzas.current
    Canvas(Modifier.fillMaxWidth().height(46.dp)) {
        val t = czas.value
        val n = 9
        val krok = size.width / n
        val zwis = { x: Float -> 6.dp.toPx() + 12.dp.toPx() * sin(reszta(x / size.width * 3) * PI.toFloat()) }
        val drut = Path().apply {
            moveTo(0f, zwis(0f))
            for (i in 1..60) (size.width * i / 60).let { lineTo(it, zwis(it - .01f)) }
        }
        drawPath(drut, Color(0xFF0B5D3B), style = Stroke(3.dp.toPx()))
        for (i in 0 until n) {
            val x = krok * (i + .5f)
            val y = zwis(x) + 9.dp.toPx()
            val jasnosc = .5f + .5f * sin(t * 3.2f + i * 2.1f)
            val kolor = Barwy[i % 5]
            drawCircle(kolor.copy(alpha = .38f * jasnosc), 17.dp.toPx(), Offset(x, y))
            drawCircle(kolor.copy(alpha = .55f + .45f * jasnosc), 7.dp.toPx(), Offset(x, y))
            drawCircle(Color.White.copy(alpha = .8f * jasnosc), 2.2.dp.toPx(), Offset(x - 2.dp.toPx(), y - 2.dp.toPx()))
        }
    }
}

/** Ruchome paski jak na świątecznej lasce cukrowej. */
fun Modifier.laskaCukrowa(czas: State<Float>) = drawBehind {
    drawRect(Color.White)
    val pas = 15.dp.toPx()
    val przesuniecie = reszta(czas.value * .8f) * 2 * pas
    var x = -size.height - 2 * pas + przesuniecie
    while (x < size.width) {
        drawPath(
            Path().apply {
                moveTo(x, size.height); lineTo(x + size.height, 0f)
                lineTo(x + size.height + pas, 0f); lineTo(x + pas, size.height); close()
            },
            Color(0xFFE11D48),
        )
        x += 2 * pas
    }
}

/** Tytuł, w którym litery mają różne kolory i podskakują jedna po drugiej. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkaczacyTytul(tekst: String) {
    val czas = LocalCzas.current
    FlowRow(
        Modifier.clearAndSetSemantics { text = AnnotatedString(tekst); heading() },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        var n = 0
        tekst.split(" ").forEach { slowo ->
            Row {
                slowo.forEach { litera ->
                    val i = n++
                    Text(
                        litera.toString(),
                        Modifier.graphicsLayer {
                            val fala = sin(czas.value * 4f - i * .55f)
                            translationY = -fala.coerceAtLeast(0f) * 9.dp.toPx()
                            rotationZ = fala * 4f
                        },
                        color = Barwy[i % Barwy.size], fontWeight = FontWeight.Black, fontSize = 42.sp, lineHeight = 50.sp,
                    )
                }
            }
        }
    }
}

/** Przycisk z wypukłą krawędzią, który ugina się pod palcem. */
@Composable
fun Przycisk(tekst: String, klik: () -> Unit, modifier: Modifier = Modifier, glowny: Boolean = true, enabled: Boolean = true) {
    val dotyk = remember { MutableInteractionSource() }
    val wcisniety by dotyk.collectIsPressedAsState()
    val drgnij = LocalHapticFeedback.current
    val zapas by animateDpAsState(if (wcisniety || !enabled) 0.dp else 5.dp, spring(dampingRatio = .4f, stiffness = 900f), label = "przycisk")
    val ksztalt = RoundedCornerShape(16.dp)
    val (gora, dol) = when {
        !enabled -> Color(0xFF8C3350) to Color(0xFF8C3350)
        glowny -> Color(0xFF0B7F45) to Color(0xFF05502A)
        else -> Color(0xFF1D5FC4) to Color(0xFF123C80)
    }
    Box(
        modifier.clip(ksztalt).background(dol)
            .clickable(dotyk, null, enabled, role = Role.Button) {
                drgnij.performHapticFeedback(HapticFeedbackType.LongPress)
                klik()
            },
    ) {
        Box(
            Modifier.matchParentSize().padding(bottom = 5.dp).offset { androidx.compose.ui.unit.IntOffset(0, (5.dp - zapas).roundToPx()) }
                .background(gora, ksztalt),
        )
        Text(
            tekst,
            Modifier.align(Alignment.Center).padding(horizontal = 18.dp).padding(top = 11.dp, bottom = 16.dp)
                .offset { androidx.compose.ui.unit.IntOffset(0, (5.dp - zapas).roundToPx()) },
            color = if (enabled) Color.White else Color(0xFFFFD9D2),
            fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
        )
    }
}

/** Element wskakuje na ekran ze sprężyną, z opóźnieniem zależnym od kolejności. */
@Composable
fun Modifier.wskok(kolejnosc: Int): Modifier {
    val skala = remember { Animatable(.3f) }
    LaunchedEffect(Unit) {
        delay(kolejnosc * 55L)
        skala.animateTo(1f, spring(.45f, Spring.StiffnessMediumLow))
    }
    return graphicsLayer { scaleX = skala.value; scaleY = skala.value }
}

class Swieto(val tekst: String, val duze: Boolean)

/** Zwraca powód do świętowania, gdy zmiana stanu gry na niego zasługuje. */
fun powodDoSwietowania(przed: Gra?, teraz: Gra): Swieto? {
    if (teraz.phase == "ended") {
        if (przed?.phase == "ended") return null
        val wygrani = teraz.result?.winners.orEmpty()
        return when {
            teraz.me in wygrani && wygrani.size == 1 -> Swieto("BINGO!", true)
            teraz.me in wygrani -> Swieto("Remis!", true)
            przed != null -> Swieto("Koniec gry!", false)
            else -> null
        }
    }
    if (przed == null || teraz.phase != "play") return null
    return when {
        przed.phase == "fill" -> Swieto("Start!", false)
        teraz.ja.lines > przed.ja.lines -> Swieto(if (teraz.ja.lines == 1) "Masz linię!" else "Masz ${linie(teraz.ja.lines)}!", true)
        teraz.ja.done > przed.ja.done -> Swieto("Zaliczone!", false)
        else -> null
    }
}

/** Konfetti i napis nad całym ekranem. Nie blokują dotyku. */
@Composable
fun BoxScope.Fajerwerki(gra: Gra?) {
    var poprzednia by remember { mutableStateOf<Gra?>(null) }
    var swieto by remember { mutableStateOf<Swieto?>(null) }
    val t = remember { mutableFloatStateOf(0f) }
    val drgnij = LocalHapticFeedback.current

    LaunchedEffect(gra) {
        if (gra != null) powodDoSwietowania(poprzednia, gra)?.let {
            swieto = it
            drgnij.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        poprzednia = gra
    }
    val s = swieto ?: return
    LaunchedEffect(s) {
        t.floatValue = 0f
        if (animacjeWylaczone()) {
            t.floatValue = .6f
            delay(1800)
        } else {
            val start = withFrameNanos { it }
            while (t.floatValue < if (s.duze) 5f else 2.4f) withFrameNanos { t.floatValue = (it - start) / 1e9f }
        }
        swieto = null
    }
    Canvas(Modifier.matchParentSize()) {
        val c = t.floatValue
        val srodek = Offset(size.width / 2, size.height * .4f)
        for (i in 0 until if (s.duze) 170 else 60) {
            // Część wybucha ze środka, a przy dużej okazji reszta sypie się z góry.
            val deszcz = s.duze && i % 2 == 0
            val x: Float
            val y: Float
            if (deszcz) {
                x = los(i, 1) * size.width + sin(c * 3 + i) * 18.dp.toPx()
                y = -40.dp.toPx() + (c - los(i, 2) * 2.2f) * size.height * (.35f + .25f * los(i, 3))
            } else {
                val kat = los(i, 1) * 2 * PI.toFloat()
                val sila = (120 + 330 * los(i, 2)).dp.toPx()
                val hamowanie = (1 - kotlin.math.exp(-2.2f * c)) / 2.2f * 1.6f
                x = srodek.x + cos(kat) * sila * hamowanie
                y = srodek.y + sin(kat) * sila * hamowanie + 150.dp.toPx() * c * c * .6f
            }
            val alfa = ((if (s.duze) 5f else 2.4f) - c).coerceIn(0f, 1f)
            val kolor = Barwy[i % Barwy.size].copy(alpha = alfa)
            val r = (5 + 5 * los(i, 4)).dp.toPx()
            rotate(c * 300 * (los(i, 5) - .5f) * 2 + i * 40, Offset(x, y)) {
                if (i % 3 == 0) gwiazda(Offset(x, y), r * 1.3f, kolor)
                else drawRect(kolor, Offset(x - r, y - r / 2), Size(2 * r, r))
            }
        }
    }
    Box(
        Modifier.align(Alignment.Center).clearAndSetSemantics { }.graphicsLayer {
            val c = t.floatValue
            val koniec = if (s.duze) 2.4f else 1.5f
            // Sprężysty wjazd, potem szybkie zniknięcie.
            val wjazd = 1 - kotlin.math.exp(-7 * c) * cos(13 * c)
            val zanik = ((koniec - c) / .25f).coerceIn(0f, 1f)
            scaleX = wjazd * (.6f + .4f * zanik); scaleY = scaleX
            alpha = zanik
            rotationZ = -5f + 3 * sin(c * 6)
        }.background(Color.White, RoundedCornerShape(26.dp)).padding(6.dp)
            .background(Color(0xFFE11D48), RoundedCornerShape(20.dp)).padding(horizontal = 26.dp, vertical = 14.dp)
            .heightIn(min = 40.dp),
    ) {
        Text(s.tekst, color = Color.White, fontWeight = FontWeight.Black, fontSize = if (s.duze) 46.sp else 34.sp, textAlign = TextAlign.Center, lineHeight = 50.sp)
    }
}
