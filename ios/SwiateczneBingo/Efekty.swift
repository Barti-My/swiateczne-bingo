import SwiftUI

let barwy: [Color] = [
    Color(hex: 0xFFC93C), Color(hex: 0x3DDC84), Color(hex: 0x4DB8FF), Color(hex: 0xFF6FB5), Color(hex: 0xFF8A3D), .white,
]

/// Zegar ciągłych animacji, w sekundach. Stoi, gdy w iPhonie włączono ograniczenie ruchu.
struct Zegar<Tresc: View>: View {
    @Environment(\.accessibilityReduceMotion) private var mniejRuchu
    @ViewBuilder let tresc: (Double) -> Tresc

    var body: some View {
        let stoi = mniejRuchu || spokojnyTryb
        TimelineView(.animation(minimumInterval: 1 / 60, paused: stoi)) { k in
            tresc(stoi ? 0 : k.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 3600))
        }
    }
}

/// Test w symulatorze zatrzymuje animacje, bo inaczej czekałby na ich koniec.
let spokojnyTryb = UserDefaults.standard.bool(forKey: "spokoj")

/// Powtarzalna "losowa" liczba od 0 do 1.
private func los(_ i: Int, _ k: Int) -> Double { reszta(sin(Double(i) * 127.1 + Double(k) * 311.7) * 43758.547) }
private func reszta(_ x: Double) -> Double { x - x.rounded(.down) }

struct Gwiazda: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            for i in 0..<10 {
                let promien = min(r.width, r.height) / 2 * (i.isMultiple(of: 2) ? 1 : 0.45)
                let a = Double(i) * .pi / 5
                let punkt = CGPoint(x: r.midX + promien * sin(a), y: r.midY - promien * cos(a))
                if i == 0 { p.move(to: punkt) } else { p.addLine(to: punkt) }
            }
            p.closeSubpath()
        }
    }
}

struct Tlo: View {
    var body: some View {
        LinearGradient(colors: [Color(hex: 0x5E0A2A), Color(hex: 0xB0163E), Color(hex: 0x7D0F3A)], startPoint: .top, endPoint: .bottom)
            .overlay {
                Zegar { t in
                    Canvas { c, s in
                        for i in 0..<70 {
                            let glebia = 0.35 + 0.65 * los(i, 1)
                            let x = los(i, 2) * s.width + sin(t * (0.4 + los(i, 3)) + Double(i)) * 14
                            let y = reszta(los(i, 4) + t * 0.055 * (glebia + 0.3)) * (s.height + 20) - 10
                            let r = 3.6 * glebia
                            c.fill(Path(ellipseIn: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r)),
                                   with: .color(.white.opacity(0.2 + 0.45 * glebia)))
                        }
                    }
                }
            }
            .ignoresSafeArea()
            .accessibilityHidden(true)
    }
}

struct Lampki: View {
    var body: some View {
        Zegar { t in
            Canvas { c, s in
                let zwis = { (x: Double) in 6 + 12 * sin(reszta(x / s.width * 3) * .pi) }
                var drut = Path()
                drut.move(to: CGPoint(x: 0, y: 6))
                for i in 1...60 {
                    let x = s.width * Double(i) / 60
                    drut.addLine(to: CGPoint(x: x, y: zwis(x - 0.01)))
                }
                c.stroke(drut, with: .color(Color(hex: 0x0B5D3B)), lineWidth: 3)
                for i in 0..<9 {
                    let x = s.width / 9 * (Double(i) + 0.5)
                    let y = zwis(x) + 9
                    let jasnosc = 0.5 + 0.5 * sin(t * 3.2 + Double(i) * 2.1)
                    func kolko(_ r: Double, _ dx: Double, _ k: Color) {
                        c.fill(Path(ellipseIn: CGRect(x: x + dx - r, y: y + dx - r, width: 2 * r, height: 2 * r)), with: .color(k))
                    }
                    kolko(17, 0, barwy[i % 5].opacity(0.38 * jasnosc))
                    kolko(7, 0, barwy[i % 5].opacity(0.55 + 0.45 * jasnosc))
                    kolko(2.2, -2, .white.opacity(0.8 * jasnosc))
                }
            }
        }
        .frame(height: 46)
        .accessibilityHidden(true)
    }
}

/// Ruchome paski jak na świątecznej lasce cukrowej.
struct LaskaCukrowa: View {
    var body: some View {
        Zegar { t in
            Canvas { c, s in
                c.fill(Path(CGRect(origin: .zero, size: s)), with: .color(.white))
                let pas = 15.0
                var x = -s.height - 2 * pas + reszta(t * 0.8) * 2 * pas
                while x < s.width {
                    c.fill(Path { p in
                        p.move(to: CGPoint(x: x, y: s.height))
                        p.addLine(to: CGPoint(x: x + s.height, y: 0))
                        p.addLine(to: CGPoint(x: x + s.height + pas, y: 0))
                        p.addLine(to: CGPoint(x: x + pas, y: s.height))
                        p.closeSubpath()
                    }, with: .color(.malina))
                    x += 2 * pas
                }
            }
        }
    }
}

/// Tytuł, w którym litery mają różne kolory i podskakują jedna po drugiej.
struct SkaczacyTytul: View {
    let tekst: String
    init(_ tekst: String) { self.tekst = tekst }

    var body: some View {
        let litery = Array(tekst.enumerated())
        Zegar { t in
            HStack(spacing: 0) {
                ForEach(litery, id: \.offset) { i, litera in
                    let fala = sin(t * 4 - Double(i) * 0.55)
                    Text(String(litera))
                        .foregroundColor(barwy[i % barwy.count])
                        .offset(y: -max(0, fala) * 9)
                        .rotationEffect(.degrees(fala * 4))
                }
            }
            .font(.system(size: 42, weight: .black, design: .rounded))
            .lineLimit(1)
            .minimumScaleFactor(0.5)
        }
        .frame(maxWidth: .infinity, minHeight: 60, alignment: .leading)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tekst)
        .accessibilityAddTraits([.isHeader, .isStaticText])
    }
}

/// Element wskakuje na ekran ze sprężyną, z opóźnieniem zależnym od kolejności.
private struct Wskok: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var mniejRuchu
    let kolejnosc: Int
    @State private var widac = false

    func body(content: Content) -> some View {
        content.scaleEffect(widac || mniejRuchu ? 1 : 0.3).onAppear {
            withAnimation(.spring(response: 0.45, dampingFraction: 0.5).delay(Double(kolejnosc) * 0.055)) { widac = true }
        }
    }
}

extension View {
    func wskok(_ kolejnosc: Int) -> some View { modifier(Wskok(kolejnosc: kolejnosc)) }
}

struct Ugiecie: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.88 : 1)
            .animation(.spring(response: 0.25, dampingFraction: 0.4), value: configuration.isPressed)
    }
}

/// Przycisk z wypukłą krawędzią, który ugina się pod palcem.
struct DuzyPrzycisk: ButtonStyle {
    var glowny = false
    var szeroki = true
    @Environment(\.isEnabled) private var aktywny

    func makeBody(configuration: Configuration) -> some View {
        let ksztalt = RoundedRectangle(cornerRadius: 16)
        let gora = !aktywny ? Color(hex: 0x8C3350) : glowny ? Color(hex: 0x0B7F45) : Color(hex: 0x1D5FC4)
        let dol = !aktywny ? Color(hex: 0x8C3350) : glowny ? Color(hex: 0x05502A) : Color(hex: 0x123C80)
        configuration.label
            .font(.system(.body, design: .rounded).weight(.heavy))
            .foregroundColor(aktywny ? .white : .mgla)
            .padding(.horizontal, 16)
            .frame(maxWidth: szeroki ? .infinity : nil, minHeight: 46)
            .background(gora, in: ksztalt)
            .offset(y: configuration.isPressed ? 5 : 0)
            .padding(.bottom, 5)
            .background(dol, in: ksztalt)
            .contentShape(Rectangle())
            .animation(.spring(response: 0.2, dampingFraction: 0.45), value: configuration.isPressed)
    }
}

private struct Swieto {
    let tekst: String
    let duze: Bool
    let start = Date()

    /// Zwraca powód do świętowania, gdy zmiana stanu gry na niego zasługuje.
    static func powod(_ przed: Gra?, _ teraz: Gra) -> Swieto? {
        if teraz.phase == .ended {
            if przed?.phase == .ended { return nil }
            let wygrani = teraz.result?.winners ?? []
            if wygrani.contains(teraz.me) { return Swieto(tekst: wygrani.count == 1 ? "BINGO!" : "Remis!", duze: true) }
            return przed == nil ? nil : Swieto(tekst: "Koniec gry!", duze: false)
        }
        guard teraz.phase == .play, let przed, let a = przed.ja, let b = teraz.ja else { return nil }
        if przed.phase == .fill { return Swieto(tekst: "Start!", duze: false) }
        if b.lines > a.lines { return Swieto(tekst: b.lines == 1 ? "Masz linię!" : "Masz \(linie(b.lines))!", duze: true) }
        return b.done > a.done ? Swieto(tekst: "Zaliczone!", duze: false) : nil
    }
}

/// Konfetti i napis nad całym ekranem. Nie blokują dotyku.
struct Fajerwerki: View {
    @EnvironmentObject private var m: BingoModel
    @Environment(\.accessibilityReduceMotion) private var mniejRuchu
    @State private var poprzednia: Gra?
    @State private var swieto: Swieto?

    var body: some View {
        ZStack {
            if let s = swieto {
                let stoi = mniejRuchu || spokojnyTryb
                TimelineView(.animation(minimumInterval: 1 / 60, paused: stoi)) { k in
                    let c = stoi ? 0.6 : max(0, k.date.timeIntervalSince(s.start))
                    ZStack {
                        if !stoi { konfetti(s, c) }
                        napis(s, c)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .ignoresSafeArea()
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onReceive(m.$gra) { gra in
            if let gra, let s = Swieto.powod(poprzednia, gra) {
                swieto = s
                UINotificationFeedbackGenerator().notificationOccurred(.success)
            }
            poprzednia = gra
        }
        .task(id: swieto?.start) {
            guard let s = swieto else { return }
            let czas = mniejRuchu || spokojnyTryb ? 1.5 : s.duze ? 5 : 2.4
            try? await Task.sleep(nanoseconds: UInt64(czas * 1e9))
            if !Task.isCancelled { swieto = nil }
        }
    }

    private func napis(_ s: Swieto, _ c: Double) -> some View {
        // Sprężysty wjazd, potem szybkie zniknięcie.
        let wjazd = 1 - exp(-7 * c) * cos(13 * c)
        let zanik = min(1, max(0, ((s.duze ? 2.4 : 1.5) - c) / 0.25))
        return Text(s.tekst)
            .font(.system(size: s.duze ? 46 : 34, weight: .black, design: .rounded))
            .foregroundColor(.white)
            .padding(.horizontal, 26)
            .padding(.vertical, 14)
            .background(Color.malina, in: RoundedRectangle(cornerRadius: 20))
            .padding(6)
            .background(.white, in: RoundedRectangle(cornerRadius: 26))
            .scaleEffect(max(0.01, wjazd * (0.6 + 0.4 * zanik)))
            .rotationEffect(.degrees(-5 + 3 * sin(c * 6)))
            .opacity(zanik)
    }

    private func konfetti(_ s: Swieto, _ c: Double) -> some View {
        Canvas { ctx, r in
            let alfa = min(1, max(0, (s.duze ? 5 : 2.4) - c))
            for i in 0..<(s.duze ? 170 : 60) {
                let x: Double
                let y: Double
                // Część wybucha ze środka, a przy dużej okazji reszta sypie się z góry.
                if s.duze && i.isMultiple(of: 2) {
                    x = los(i, 1) * r.width + sin(c * 3 + Double(i)) * 18
                    y = -40 + (c - los(i, 2) * 2.2) * r.height * (0.35 + 0.25 * los(i, 3))
                } else {
                    let kat = los(i, 1) * 2 * .pi
                    let droga = (120 + 330 * los(i, 2)) * (1 - exp(-2.2 * c)) / 2.2 * 1.6
                    x = r.width / 2 + cos(kat) * droga
                    y = r.height * 0.4 + sin(kat) * droga + 90 * c * c
                }
                let p = 5 + 5 * los(i, 4)
                var k = ctx
                k.translateBy(x: x, y: y)
                k.rotate(by: .degrees(c * 600 * (los(i, 5) - 0.5) + Double(i) * 40))
                let ksztalt = i.isMultiple(of: 3)
                    ? Gwiazda().path(in: CGRect(x: -p * 1.3, y: -p * 1.3, width: p * 2.6, height: p * 2.6))
                    : Path(CGRect(x: -p, y: -p / 2, width: 2 * p, height: p))
                k.fill(ksztalt, with: .color(barwy[i % barwy.count].opacity(alfa)))
            }
        }
    }
}
