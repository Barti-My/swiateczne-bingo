import Foundation

@MainActor
final class BingoModel: ObservableObject {
    @Published var adres: String {
        didSet { UserDefaults.standard.set(adres, forKey: "adres") }
    }
    @Published private(set) var token: String?
    @Published private(set) var gra: Gra?
    @Published private(set) var brakPolaczenia = false
    @Published private(set) var szuka = false
    @Published private(set) var zajety = false
    @Published var komunikat: String?

    /// Odliczamy według zegara serwera, bo zegary telefonów mogą się różnić.
    private var przesuniecie: Int64 = 0
    var teraz: Int64 { Date().ms + przesuniecie }

    init() {
        adres = UserDefaults.standard.string(forKey: "adres") ?? ""
        token = UserDefaults.standard.string(forKey: "token")
    }

    private var pelnyAdres: String {
        var a = adres.trimmingCharacters(in: .whitespaces)
        if a.hasPrefix("http://") { a.removeFirst(7) }
        while a.hasSuffix("/") { a.removeLast() }
        return a.contains(":") ? a : "\(a):\(domyslnyPort)"
    }

    private func ustawToken(_ t: String?) {
        token = t
        UserDefaults.standard.set(t, forKey: "token")
    }

    private func przyjmij(_ nowa: Gra) {
        brakPolaczenia = false
        // Odpowiedzi mogą przyjść w złej kolejności; starsza nie może nadpisać nowszej.
        if let gra, nowa.rev < gra.rev { return }
        gra = nowa
        przesuniecie = nowa.now - Date().ms
    }

    private func wyloguj(_ powod: String) {
        ustawToken(nil)
        gra = nil
        komunikat = powod
    }

    func szukaj(naZyczenie: Bool = false) {
        guard !szuka else { return }
        szuka = true
        Task {
            let przed = adres
            let znaleziony = await Siec.znajdz()
            // Nie nadpisujemy adresu, który gracz wpisał w trakcie szukania.
            if let znaleziony, adres == przed { adres = znaleziony }
            if znaleziony == nil && naZyczenie {
                komunikat = "Nie znalazłem komputera. Sprawdź w Ustawieniach, czy ta aplikacja ma dostęp do sieci lokalnej, albo wpisz adres widoczny w oknie serwera."
            }
            szuka = false
        }
    }

    func odswiezaj() async {
        var bledy = 0
        while !Task.isCancelled {
            if let t = token {
                do {
                    let nowa = try await Siec.stan(pelnyAdres, token: t)
                    if t == token { przyjmij(nowa) }
                    bledy = 0
                } catch let e as OdmowaSerwera {
                    if e.status == 401 && t == token { wyloguj(e.komunikat) }
                } catch {
                    if Task.isCancelled { return }
                    bledy += 1
                    if bledy >= 2 { brakPolaczenia = true }
                    // Komputer mógł dostać inny adres w sieci.
                    if bledy % 5 == 2 { szukaj() }
                }
            }
            try? await Task.sleep(nanoseconds: 1_000_000_000)
        }
    }

    private func wyslij(_ nazwa: String, _ dane: [String: Any] = [:], poSukcesie: @escaping () -> Void = {}) {
        zajety = true
        komunikat = nil
        Task {
            defer { zajety = false }
            do {
                let o = try await Siec.akcja(pelnyAdres, nazwa, token: token, dane: dane)
                if o.token != token { ustawToken(o.token) }
                przyjmij(o.state)
                poSukcesie()
            } catch let e as OdmowaSerwera {
                if e.status == 401 { wyloguj(e.komunikat) } else { komunikat = e.komunikat }
            } catch {
                komunikat = "Brak połączenia z komputerem. Sprawdź Wi-Fi i spróbuj ponownie."
            }
        }
    }

    func dolacz(_ imie: String) { wyslij("join", ["name": imie]) }
    func wpisz(_ pole: Int, _ tekst: String, ok: @escaping () -> Void) {
        wyslij("cell", ["index": pole, "text": tekst], poSukcesie: ok)
    }
    func odhacz(_ pole: Int, _ tak: Bool) { wyslij("mark", ["index": pole, "done": tak]) }
    func potwierdz(_ id: String, _ pole: Int) { wyslij("confirm", ["id": id, "index": pole]) }
    func ustawGodziny(wpisywanie: Date, koniec: Date, ok: @escaping () -> Void) {
        wyslij("times", ["fillUntil": wpisywanie.ms, "playUntil": koniec.ms], poSukcesie: ok)
    }
    func zacznij() { wyslij("start") }
    func usun(_ id: String) { wyslij("kick", ["id": id]) }
    func nowaGra() { wyslij("new") }
}

extension Date {
    var ms: Int64 { Int64((timeIntervalSince1970 * 1000).rounded()) }
    init(ms: Int64) { self.init(timeIntervalSince1970: Double(ms) / 1000) }
}
