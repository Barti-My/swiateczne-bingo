import SwiftUI

extension Color {
    init(hex: UInt32) {
        self.init(red: Double(hex >> 16 & 255) / 255, green: Double(hex >> 8 & 255) / 255, blue: Double(hex & 255) / 255)
    }
    static let swierk = Color(hex: 0x12382F)
    static let papier = Color(hex: 0xF6EFDF)
    static let kratka = Color(hex: 0xE9DEC6)
    static let atrament = Color(hex: 0x23302B)
    static let zurawina = Color(hex: 0xB3262E)
    static let zloto = Color(hex: 0xE3B04B)
    static let mgla = Color(hex: 0xB3C9BD)
}

private let wszystkieLinie = [
    [0, 1, 2], [3, 4, 5], [6, 7, 8], [0, 3, 6], [1, 4, 7], [2, 5, 8], [0, 4, 8], [2, 4, 6],
]

private func wLinii(_ pola: [Pole]) -> Set<Int> {
    Set(wszystkieLinie.filter { $0.allSatisfy { pola[$0].done } }.flatMap { $0 })
}

/// Zgłoszone pole ma czerwoną ramkę, potwierdzone jest czerwone, a w ukończonej linii złote.
struct Plansza: View {
    let pola: [Pole]
    let zacheta: Bool
    let potrzebaGlosow: Int
    let klik: ((Int) -> Void)?

    var body: some View {
        let zlote = wLinii(pola)
        VStack(spacing: 6) {
            ForEach(0..<3, id: \.self) { r in
                HStack(spacing: 6) {
                    ForEach(0..<3, id: \.self) { k in
                        kratka(r * 3 + k, zlota: zlote.contains(r * 3 + k))
                    }
                }
            }
        }
        .padding(8)
        .background(Color.papier, in: RoundedRectangle(cornerRadius: 12))
    }

    private func kratka(_ i: Int, zlota: Bool) -> some View {
        let p = pola[i]
        let czeka = p.claimedAt != nil
        let ksztalt = RoundedRectangle(cornerRadius: 6)
        return Button { klik?(i) } label: {
            ksztalt
                .fill(zlota ? Color.zloto : p.done ? .zurawina : .kratka)
                .aspectRatio(0.92, contentMode: .fit)
                .overlay {
                    VStack(spacing: 2) {
                        Text(p.text.isEmpty ? (zacheta ? "Wpisz" : "Puste") : p.text)
                            .font(.callout.weight(p.text.isEmpty ? .regular : .medium))
                            .foregroundColor(p.text.isEmpty ? Color(hex: 0x6B6552) : p.done && !zlota ? .white : .atrament)
                            .multilineTextAlignment(.center)
                            .minimumScaleFactor(0.6)
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                        if czeka {
                            Text("Głosy: \(p.votes) z \(potrzebaGlosow)")
                                .font(.caption.weight(.semibold))
                                .foregroundColor(.zurawina)
                                .lineLimit(1)
                                .minimumScaleFactor(0.7)
                        }
                    }
                    .padding(7)
                }
                .overlay { if czeka { ksztalt.strokeBorder(Color.zurawina, lineWidth: 3) } }
        }
        .buttonStyle(.plain)
        .allowsHitTesting(klik != nil)
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .accessibilityIdentifier("pole\(i)")
        .accessibilityValue(p.done ? "Odhaczone" : czeka ? "Czeka na potwierdzenie, głosy: \(p.votes) z \(potrzebaGlosow)" : "")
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
        return zlote.contains(i) ? .zloto : pola[i].done ? Color(hex: 0xE0525A) : .papier.opacity(0.22)
    }
}

struct DuzyPrzycisk: ButtonStyle {
    var glowny = false
    @Environment(\.isEnabled) private var aktywny

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.body.weight(.semibold))
            .foregroundColor(aktywny ? (glowny ? .white : .papier) : .mgla)
            .frame(maxWidth: .infinity, minHeight: 50)
            .background(glowny ? (aktywny ? Color.zurawina : .papier.opacity(0.14)) : .clear, in: RoundedRectangle(cornerRadius: 8))
            .overlay { if !glowny { RoundedRectangle(cornerRadius: 8).strokeBorder(Color.mgla) } }
            .contentShape(Rectangle())
            .opacity(configuration.isPressed ? 0.7 : 1)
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
