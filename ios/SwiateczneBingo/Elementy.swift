import SwiftUI

extension Color {
    init(hex: UInt32) {
        self.init(red: Double(hex >> 16 & 255) / 255, green: Double(hex >> 8 & 255) / 255, blue: Double(hex & 255) / 255)
    }
    static let papier = Color(hex: 0xF6EFDF)
    static let atrament = Color(hex: 0x23302B)
    static let malina = Color(hex: 0xE11D48)
    static let zloto = Color(hex: 0xFFC93C)
    static let mgla = Color(hex: 0xFFD9D2)
}

private let wszystkieLinie = [
    [0, 1, 2], [3, 4, 5], [6, 7, 8], [0, 3, 6], [1, 4, 7], [2, 5, 8], [0, 4, 8], [2, 4, 6],
]

private func wLinii(_ pola: [Pole]) -> Set<Int> {
    Set(wszystkieLinie.filter { $0.allSatisfy { pola[$0].done } }.flatMap { $0 })
}

private let barwyPol: [Color] = [
    0x0B7A43, 0x1D5FC4, 0xC2186B, 0xC2410C, 0x7A35B8, 0x00747C, 0xC2186B, 0x0B7A43, 0x1D5FC4,
].map { Color(hex: $0) }

/// Pola są kolorowymi prezentami. Zgłoszone się trzęsą, zaliczone są złote, a w ukończonej linii błyszczą.
struct Plansza: View {
    let pola: [Pole]
    let zacheta: Bool
    let potrzebaGlosow: Int
    let klik: ((Int) -> Void)?

    var body: some View {
        let zlote = wLinii(pola)
        VStack(spacing: 8) {
            ForEach(0..<3, id: \.self) { r in
                HStack(spacing: 8) {
                    ForEach(0..<3, id: \.self) { k in
                        let i = r * 3 + k
                        Kratka(i: i, p: pola[i], wLinii: zlote.contains(i), zacheta: zacheta, potrzebaGlosow: potrzebaGlosow, klik: klik)
                            .wskok(i)
                    }
                }
            }
        }
        .padding(8)
        .background(Color.papier, in: RoundedRectangle(cornerRadius: 16))
        .padding(11)
        .background { LaskaCukrowa().clipShape(RoundedRectangle(cornerRadius: 24)) }
    }
}

private struct Kratka: View {
    let i: Int
    let p: Pole
    let wLinii: Bool
    let zacheta: Bool
    let potrzebaGlosow: Int
    let klik: ((Int) -> Void)?
    @State private var podskok = 1.0

    private var czeka: Bool { p.claimedAt != nil }

    var body: some View {
        Button {
            UIImpactFeedbackGenerator(style: .medium).impactOccurred()
            klik?(i)
        } label: {
            Zegar { t in prezent(t) }
        }
        .buttonStyle(Ugiecie())
        .scaleEffect(podskok)
        .rotationEffect(.degrees((1 - podskok) * 25))
        .onChange(of: p.done) { zaliczone in
            guard zaliczone else { return }
            podskok = 0.4
            withAnimation(.spring(response: 0.5, dampingFraction: 0.3)) { podskok = 1 }
        }
        .allowsHitTesting(klik != nil)
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .accessibilityIdentifier("pole\(i)")
        .accessibilityLabel(p.text.isEmpty ? (zacheta ? "Wpisz" : "Puste") : p.text)
        .accessibilityValue(p.done ? "Odhaczone" : czeka ? "Czeka na potwierdzenie, głosy: \(p.votes) z \(potrzebaGlosow)" : "")
    }

    private func prezent(_ t: Double) -> some View {
        let n = Double(i)
        let oddech = p.text.isEmpty && zacheta ? 1 + 0.035 * sin(t * 3.5 + n * 0.8) : wLinii ? 1 + 0.025 * sin(t * 4 - n * 0.7) : 1
        let ksztalt = RoundedRectangle(cornerRadius: 14)
        return ksztalt
            .fill(p.done ? Color.zloto : barwyPol[i])
            .aspectRatio(0.92, contentMode: .fit)
            .overlay {
                GeometryReader { g in
                    let s = g.size
                    if !p.done {
                        // Wstążka prezentu.
                        Rectangle().fill(.white.opacity(0.13)).frame(width: s.width * 0.16).position(x: s.width / 2, y: s.height / 2)
                        Rectangle().fill(.white.opacity(0.13)).frame(height: s.width * 0.16).position(x: s.width / 2, y: s.height / 2)
                    }
                    if wLinii {
                        let faza = t * 0.55 - n * 0.12
                        LinearGradient(colors: [.clear, .white.opacity(0.75), .clear], startPoint: .leading, endPoint: .trailing)
                            .frame(width: s.width * 0.45, height: s.height * 1.6)
                            .rotationEffect(.degrees(20))
                            .position(x: ((faza - faza.rounded(.down)) * 2.6 - 0.8) * s.width, y: s.height / 2)
                    }
                }
            }
            .overlay { tresc(t).padding(8) }
            .clipShape(ksztalt)
            .overlay {
                if czeka {
                    ksztalt.strokeBorder(Color.zloto.opacity(0.75 + 0.25 * sin(t * 7)), lineWidth: 4)
                } else if wLinii {
                    ksztalt.strokeBorder(Color.malina, lineWidth: 3)
                }
            }
            .scaleEffect(oddech)
            .rotationEffect(.degrees(czeka ? 2.6 * sin(t * 11 + n) : 0))
    }

    private func tresc(_ t: Double) -> some View {
        VStack(spacing: 2) {
            if p.done {
                Gwiazda().fill(Color.malina).frame(width: 18, height: 18).rotationEffect(.degrees(12 * sin(t * 3 + Double(i))))
            }
            Text(p.text.isEmpty ? (zacheta ? "Wpisz" : "Puste") : p.text)
                .font(.system(.callout, design: .rounded).weight(.bold))
                .foregroundColor(p.done ? .atrament : .white)
                .multilineTextAlignment(.center)
                .minimumScaleFactor(0.6)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            if czeka {
                Text("Głosy: \(p.votes) z \(potrzebaGlosow)")
                    .font(.caption.weight(.heavy))
                    .foregroundColor(.white)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
        }
    }
}

/// Podgląd postępu. `wpisane` podajemy, zanim zacznie się odhaczanie.
struct MiniPlansza: View {
    let pola: [Pole]
    let wpisane: Int?

    var body: some View {
        let zlote = wLinii(pola)
        VStack(spacing: 3) {
            ForEach(0..<3, id: \.self) { r in
                HStack(spacing: 3) {
                    ForEach(0..<3, id: \.self) { k in
                        Rectangle().fill(kolor(r * 3 + k, zlote))
                    }
                }
            }
        }
        .frame(width: 40, height: 40)
        .accessibilityHidden(true)
    }

    private func kolor(_ i: Int, _ zlote: Set<Int>) -> Color {
        if let wpisane { return i < wpisane ? .papier : .papier.opacity(0.22) }
        return zlote.contains(i) ? .zloto : pola[i].done ? Color(hex: 0xFF8A3D) : .papier.opacity(0.22)
    }
}

private func format(_ wzor: String, _ d: Date) -> String {
    let f = DateFormatter()
    f.locale = Locale(identifier: "pl_PL")
    f.dateFormat = wzor
    return f.string(from: d)
}

func godzina(_ ms: Int64) -> String {
    let d = Date(ms: ms)
    return format(Calendar.current.isDateInToday(d) ? "HH:mm" : "d.MM, HH:mm", d)
}

func zostalo(_ ms: Int64) -> String {
    let s = (max(0, ms) + 999) / 1000
    if s >= 3600 { return "\(s / 3600)\u{A0}godz. \(s % 3600 / 60)\u{A0}min" }
    if s >= 60 { return "\(s / 60)\u{A0}min \(s % 60)\u{A0}s" }
    return "\(s)\u{A0}s"
}

func linie(_ n: Int) -> String {
    switch n {
    case 1: return "1 linia"
    case 2...4: return "\(n) linie"
    default: return "\(n) linii"
    }
}
