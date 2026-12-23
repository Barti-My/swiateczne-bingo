import SwiftUI

struct Aplikacja: View {
    @EnvironmentObject private var m: BingoModel

    var body: some View {
        ZStack {
            Color.swierk.ignoresSafeArea()
            ScrollView {
                Group {
                    if m.token == nil {
                        Dolaczanie()
                    } else if let gra = m.gra, let ja = gra.ja {
                        Rozgrywka(gra: gra, ja: ja)
                    } else {
                        Laczenie()
                    }
                }
                .frame(maxWidth: 520, alignment: .leading)
                .padding(.horizontal, 20)
                .padding(.vertical, 24)
                .frame(maxWidth: .infinity)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .foregroundColor(.papier)
    }
}

private struct Naglowek: View {
    let tekst: String
    init(_ tekst: String) { self.tekst = tekst }
    var body: some View {
        Text(tekst).font(.system(.largeTitle, design: .serif).bold()).accessibilityAddTraits(.isHeader)
    }
}

private struct PoleTekstowe: View {
    let etykieta: String
    let podpowiedz: String
    @Binding var tekst: String

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(etykieta).font(.subheadline).foregroundColor(.mgla)
            TextField(etykieta, text: $tekst, prompt: Text(podpowiedz).foregroundColor(.mgla.opacity(0.7)))
                .autocorrectionDisabled()
                .submitLabel(.done)
                .padding(14)
                .overlay { RoundedRectangle(cornerRadius: 8).strokeBorder(Color.mgla) }
        }
    }
}

private struct AdresKomputera: View {
    @EnvironmentObject private var m: BingoModel

    var body: some View {
        PoleTekstowe(etykieta: "Adres komputera", podpowiedz: "192.168.1.10", tekst: $m.adres)
            .keyboardType(.numbersAndPunctuation)
            .textInputAutocapitalization(.never)
        Button(m.szuka ? "Szukam komputera w sieci…" : "Znajdź automatycznie") { m.szukaj(naZyczenie: true) }
            .foregroundColor(m.szuka ? .mgla : .zloto)
            .frame(minHeight: 44)
            .disabled(m.szuka)
    }
}

/// Komunikat w oknie; na arkuszach pokazujemy go osobno, bo okno nie pojawi się nad arkuszem.
private extension View {
    func komunikaty(_ m: BingoModel, gdy: Bool = true) -> some View {
        alert(m.komunikat ?? "", isPresented: Binding(get: { gdy && m.komunikat != nil }, set: { if !$0 { m.komunikat = nil } })) {
            Button("OK", role: .cancel) {}
        }
    }
}

private struct Dolaczanie: View {
    @EnvironmentObject private var m: BingoModel
    @State private var imie = ""

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Naglowek("Świąteczne bingo").padding(.top, 24)
            Text("Wpisz dziewięć rzeczy, które Twoim zdaniem wydarzą się w święta. Odhaczaj je, gdy się spełnią.")
                .foregroundColor(.mgla)
                .padding(.bottom, 8)
            PoleTekstowe(etykieta: "Twoje imię", podpowiedz: "Imię", tekst: $imie)
                .onChange(of: imie) { imie = przytnij($0, 16) }
            AdresKomputera()
            Button("Dołącz do gry") { m.dolacz(imie) }
                .buttonStyle(DuzyPrzycisk(glowny: true))
                .disabled(imie.trimmingCharacters(in: .whitespaces).isEmpty || m.adres.isEmpty || m.zajety)
        }
        .onAppear { m.szukaj() }
        .komunikaty(m)
    }
}

private struct Laczenie: View {
    @EnvironmentObject private var m: BingoModel

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Naglowek("Łączenie z grą").padding(.top, 24)
            if m.brakPolaczenia {
                Text("Nie widzę komputera z grą. Sprawdź, czy serwer jest włączony, a telefon jest w tej samej sieci Wi-Fi.")
                    .foregroundColor(.mgla)
                AdresKomputera()
            } else {
                ProgressView().tint(.zloto)
            }
        }
        .komunikaty(m)
    }
}

/// Serwer liczy długość tekstu w jednostkach UTF-16, więc tu robimy to samo.
private func przytnij(_ t: String, _ limit: Int) -> String {
    var t = t
    while t.utf16.count > limit { t.removeLast() }
    return t
}

private enum Arkusz: Identifiable {
    case wpis(Int), godziny
    var id: Int { if case .wpis(let i) = self { return i } else { return -1 } }
}

private enum Pytanie {
    case cofnij(Int), start, nowa, gracz(Gracz), usun(Gracz)
}

private struct Rozgrywka: View {
    @EnvironmentObject private var m: BingoModel
    let gra: Gra
    let ja: Gracz
    @State private var arkusz: Arkusz?
    @State private var pytanie: Pytanie?

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            if m.brakPolaczenia {
                VStack(alignment: .leading) {
                    Text("Brak połączenia z komputerem").bold()
                    Text("Próbuję połączyć się ponownie. Zmiany na razie się nie zapiszą.")
                }
                .foregroundColor(.white)
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.zurawina, in: RoundedRectangle(cornerRadius: 8))
            }
            TimelineView(.periodic(from: .now, by: 0.5)) { _ in naglowek }
            Plansza(pola: ja.cells, zacheta: gra.phase == .fill, potrzebaGlosow: gra.votesNeeded,
                    klik: gra.phase == .ended ? nil : { dotknij($0) })
            if gra.phase == .play { doPotwierdzenia }
            if gra.jestemGospodarzem { przyciskiGospodarza }
            listaGraczy
        }
        .sheet(item: $arkusz) { a in
            Group {
                switch a {
                case .wpis(let i): ArkuszWpisu(pole: i, tekst: ja.cells[i].text)
                case .godziny: ArkuszGodzin(gra: gra, teraz: m.teraz)
                }
            }
            .environmentObject(m)
            .environment(\.locale, Locale(identifier: "pl_PL"))
            .preferredColorScheme(.dark)
            .tint(.zloto)
        }
        .onChange(of: gra.phase) { _ in
            // Po zmianie etapu otwarte okna tracą sens.
            arkusz = nil
            pytanie = nil
        }
        .background {
            // Dwa okna na jednym widoku przeszkadzałyby sobie nawzajem.
            Color.clear.komunikaty(m, gdy: arkusz == nil && pytanie == nil)
        }
        .alert(tytulPytania, isPresented: Binding(get: { pytanie != nil }, set: { if !$0 { pytanie = nil } }), presenting: pytanie) {
            przyciskiPytania($0)
        } message: { Text(opisPytania($0)) }
    }

    private func dotknij(_ i: Int) {
        let p = ja.cells[i]
        if gra.phase == .fill {
            m.komunikat = nil
            arkusz = .wpis(i)
        } else if p.text.isEmpty {
            m.komunikat = "To pole zostało puste."
        } else if p.done || p.claimedAt != nil {
            pytanie = .cofnij(i)
        } else {
            m.odhacz(i, true)
        }
    }

    // MARK: Nagłówek

    @ViewBuilder private var naglowek: some View {
        let teksty = tekstyNaglowka
        VStack(alignment: .leading, spacing: 4) {
            Naglowek(teksty.0)
            Text(teksty.1)
            if let t = teksty.2 { Text(t).font(.subheadline).foregroundColor(.mgla) }
        }
    }

    private var tekstyNaglowka: (String, String, String?) {
        switch gra.phase {
        case .fill:
            let glowny: String
            if let do_ = gra.fillUntil {
                glowny = "Wpisywanie do \(godzina(do_)), zostało \(zostalo(do_ - m.teraz))"
            } else {
                glowny = gra.jestemGospodarzem ? "Ustaw godziny, żeby gra mogła się zacząć." : "Godziny ustawi \(gra.gospodarz)."
            }
            let dodatkowy = gra.players.count < gra.minPlayers
                ? "Do gry potrzeba co najmniej \(gra.minPlayers) osób."
                : gra.playUntil.map { "Koniec gry \(godzina($0))" }
            return ("Wpisz swoje typy", glowny, dodatkowy)
        case .play:
            let koniec = gra.playUntil ?? 0
            return ("Gra trwa", "Koniec \(godzina(koniec)), zostało \(zostalo(koniec - m.teraz))",
                    "Dotknij pola, gdy coś się wydarzy. Potwierdzić muszą to dwie osoby.")
        case .ended:
            let zwyciezcy = gra.players.filter { gra.result?.winners.contains($0.id) == true }
            let kto = gra.jestemGospodarzem ? nil : "Nową grę może zacząć \(gra.gospodarz)."
            guard let p = zwyciezcy.first else {
                return ("Nikt nie wygrał", "Czas minął, a nikt niczego nie odhaczył.", kto)
            }
            if zwyciezcy.count > 1 {
                let imiona = zwyciezcy.map(\.name).joined(separator: ", ")
                return ("Remis", "\(imiona): po \(linie(p.lines)) i \(p.done) z 9 pól.", kto)
            }
            return (p.id == gra.me ? "Wygrywasz!" : "Wygrywa \(p.name)",
                    gra.result?.reason == "full" ? "Pierwsza pełna plansza."
                        : "Czas minął. Najlepszy wynik: \(linie(p.lines)) i \(p.done) z 9 pól.", kto)
        }
    }

    // MARK: Potwierdzanie

    private struct Zgloszenie: Identifiable {
        let gracz: Gracz
        let index: Int
        let pole: Pole
        var id: String { "\(gracz.id)-\(index)" }
    }

    /// Zgłoszenia innych, na które jeszcze nie odpowiedzieliśmy, od najstarszego.
    private var zgloszenia: [Zgloszenie] {
        gra.players.filter { $0.id != gra.me }
            .flatMap { g in g.cells.enumerated().map { Zgloszenie(gracz: g, index: $0.offset, pole: $0.element) } }
            .filter { $0.pole.claimedAt != nil && !$0.pole.voted }
            .sorted { ($0.pole.claimedAt ?? 0, $0.id) < ($1.pole.claimedAt ?? 0, $1.id) }
    }

    @ViewBuilder private var doPotwierdzenia: some View {
        let lista = zgloszenia
        if !lista.isEmpty {
            VStack(alignment: .leading, spacing: 12) {
                Text("Czy to się wydarzyło?").font(.headline)
                ForEach(lista) { z in
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(z.pole.text)
                            Text("\(z.gracz.name), \(z.pole.votes) z \(gra.votesNeeded) potwierdzeń")
                                .font(.footnote).opacity(0.75)
                        }
                        Spacer(minLength: 0)
                        Button("Potwierdź") { m.potwierdz(z.gracz.id, z.index) }
                            .font(.body.weight(.semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 14)
                            .frame(minHeight: 44)
                            .background(Color.zurawina, in: RoundedRectangle(cornerRadius: 8))
                            .disabled(m.zajety)
                    }
                }
            }
            .foregroundColor(.atrament)
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.papier, in: RoundedRectangle(cornerRadius: 12))
        }
    }

    // MARK: Gospodarz i gracze

    @ViewBuilder private var przyciskiGospodarza: some View {
        VStack(spacing: 8) {
            if gra.phase == .ended {
                Button("Nowa gra") { pytanie = .nowa }.buttonStyle(DuzyPrzycisk(glowny: true))
            } else if gra.playUntil == nil {
                Button("Ustaw godziny") { otworzGodziny() }.buttonStyle(DuzyPrzycisk(glowny: true))
            } else {
                Button(gra.phase == .fill ? "Zmień godziny" : "Zmień koniec gry") { otworzGodziny() }.buttonStyle(DuzyPrzycisk())
                if gra.phase == .fill {
                    Button("Zacznij od razu") { pytanie = .start }.buttonStyle(DuzyPrzycisk())
                }
            }
        }
    }

    private func otworzGodziny() {
        m.komunikat = nil
        arkusz = .godziny
    }

    private var kolejnosc: [Gracz] {
        if gra.phase == .fill { return gra.players }
        let wynik = { (p: Gracz) in p.lines * 100 + p.done }
        return gra.players.enumerated()
            .sorted { (-wynik($0.element), $0.offset) < (-wynik($1.element), $1.offset) }.map(\.element)
    }

    private var listaGraczy: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("Gracze (\(gra.players.count) z \(gra.maxPlayers))").font(.headline).padding(.bottom, 4)
            ForEach(kolejnosc) { p in
                Button { pytanie = .gracz(p) } label: {
                    HStack(spacing: 14) {
                        MiniPlansza(pola: p.cells, wpisane: gra.phase == .fill ? p.filled : nil)
                        VStack(alignment: .leading) {
                            Text(p.id == gra.me ? "\(p.name) (Ty)" : p.name).lineLimit(1)
                            if p.id == gra.host { Text("Gospodarz").font(.footnote).foregroundColor(.mgla) }
                        }
                        Spacer(minLength: 8)
                        VStack(alignment: .trailing) {
                            if gra.phase == .fill {
                                Text("\(p.filled) z 9 wpisów").font(.subheadline).foregroundColor(.mgla)
                            } else {
                                Text(linie(p.lines)).foregroundColor(p.lines > 0 ? .zloto : .papier)
                                Text("\(p.done) z 9 pól").font(.footnote).foregroundColor(.mgla)
                            }
                        }
                    }
                    .padding(.vertical, 12)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                if p.id != kolejnosc.last?.id { Rectangle().fill(Color.mgla.opacity(0.25)).frame(height: 1) }
            }
        }
        .padding(.top, 8)
    }

    // MARK: Pytania

    private var tytulPytania: String {
        switch pytanie {
        case .cofnij(let i): return ja.cells[i].done ? "Cofnąć odhaczenie?" : "Wycofać zgłoszenie?"
        case .start: return "Zacząć od razu?"
        case .nowa: return "Zacząć nową grę?"
        case .gracz(let p): return p.name
        case .usun(let p): return "Usunąć gracza \(p.name)?"
        case nil: return ""
        }
    }

    private func opisPytania(_ p: Pytanie) -> String {
        switch p {
        case .cofnij(let i):
            return "\(ja.cells[i].text)\n\nJeśli zgłosisz to ponownie, dwie osoby znów będą musiały potwierdzić."
        case .start: return "Nikt nie będzie już mógł nic wpisać. Pustych pól nie da się odhaczyć."
        case .nowa: return "Gracze zostaną, ale wszystkie plansze i wyniki znikną."
        case .gracz(let g):
            let stan = gra.phase == .fill ? "Wpisane pola: \(g.filled) z 9." : "Wynik: \(linie(g.lines)) i \(g.done) z 9 pól."
            return "\(stan)\n\nWpisy widzi tylko ich autor. Inni zobaczą dany wpis dopiero wtedy, gdy zostanie zgłoszony do potwierdzenia."
        case .usun: return "Jego plansza przepadnie."
        }
    }

    @ViewBuilder private func przyciskiPytania(_ p: Pytanie) -> some View {
        switch p {
        case .cofnij(let i):
            Button(ja.cells[i].done ? "Cofnij" : "Wycofaj", role: .destructive) { m.odhacz(i, false) }
            Button("Anuluj", role: .cancel) {}
        case .start:
            Button("Zacznij grę") { m.zacznij() }
            Button("Anuluj", role: .cancel) {}
        case .nowa:
            Button("Zacznij nową", role: .destructive) { m.nowaGra() }
            Button("Anuluj", role: .cancel) {}
        case .gracz(let g):
            if gra.jestemGospodarzem && g.id != gra.me && gra.phase != .ended {
                Button("Usuń gracza", role: .destructive) {
                    // Drugie okno może się otworzyć dopiero po zamknięciu pierwszego.
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { pytanie = .usun(g) }
                }
            }
            Button("Zamknij", role: .cancel) {}
        case .usun(let g):
            Button("Usuń", role: .destructive) { m.usun(g.id) }
            Button("Anuluj", role: .cancel) {}
        }
    }
}

private struct ArkuszWpisu: View {
    @EnvironmentObject private var m: BingoModel
    @Environment(\.dismiss) private var zamknij
    let pole: Int
    @State var tekst: String
    @FocusState private var fokus: Bool

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Wujek zaśnie przy stole", text: $tekst)
                        .focused($fokus)
                        .submitLabel(.done)
                        .onSubmit(zapisz)
                        .onChange(of: tekst) { tekst = przytnij($0, 60) }
                        .accessibilityIdentifier("wpis")
                } footer: {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("\(tekst.utf16.count) z 60 znaków")
                        if let k = m.komunikat { Text(k).foregroundColor(.zloto) }
                    }
                }
            }
            .navigationTitle("Co się wydarzy?")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Anuluj") { zamknij() } }
                ToolbarItem(placement: .confirmationAction) { Button("Zapisz", action: zapisz).disabled(m.zajety) }
            }
            .onAppear { fokus = true }
        }
        .presentationDetents([.medium])
    }

    private func zapisz() {
        guard !m.zajety else { return }
        m.wpisz(pole, tekst) { zamknij() }
    }
}

private struct ArkuszGodzin: View {
    @EnvironmentObject private var m: BingoModel
    @Environment(\.dismiss) private var zamknij
    let wpisywanie: Bool
    @State private var wpisy: Date
    @State private var koniec: Date

    init(gra: Gra, teraz: Int64) {
        let d = Self.domyslne(Date(ms: teraz))
        wpisywanie = gra.phase == .fill
        _wpisy = State(initialValue: gra.fillUntil.map(Date.init(ms:)) ?? d.0)
        _koniec = State(initialValue: gra.playUntil.map(Date.init(ms:)) ?? d.1)
    }

    /// Domyślnie Wigilia: wpisywanie do 17:00, koniec o 22:00.
    private static func domyslne(_ teraz: Date) -> (Date, Date) {
        let k = Calendar.current
        var c = DateComponents(year: k.component(.year, from: teraz), month: 12, day: 24, hour: 17)
        if let wpisy = k.date(from: c), teraz < wpisy {
            c.hour = 22
            return (wpisy, k.date(from: c) ?? wpisy.addingTimeInterval(5 * 3600))
        }
        let pelna = k.dateInterval(of: .hour, for: teraz)?.start ?? teraz
        return (pelna.addingTimeInterval(2 * 3600), pelna.addingTimeInterval(6 * 3600))
    }

    private var blad: String? {
        let teraz = Date(ms: m.teraz)
        if wpisywanie && wpisy <= teraz { return "Koniec wpisywania musi być w przyszłości." }
        if wpisywanie && koniec <= wpisy { return "Koniec gry musi być później niż koniec wpisywania." }
        return koniec <= teraz ? "Koniec gry musi być w przyszłości." : nil
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    if wpisywanie { DatePicker("Koniec wpisywania", selection: $wpisy) }
                    DatePicker("Koniec gry", selection: $koniec)
                } footer: {
                    if let t = blad ?? m.komunikat { Text(t).foregroundColor(.zloto) }
                }
            }
            .navigationTitle(wpisywanie ? "Godziny gry" : "Koniec gry")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Anuluj") { zamknij() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Zapisz") { m.ustawGodziny(wpisywanie: wpisy, koniec: koniec) { zamknij() } }
                        .disabled(blad != nil || m.zajety)
                }
            }
        }
        .presentationDetents([.medium])
    }
}
