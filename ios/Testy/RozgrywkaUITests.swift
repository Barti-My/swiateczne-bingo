import XCTest

/// Cała gra w symulatorze. Wymaga świeżo uruchomionego serwera na tym samym Macu (port 8765).
final class RozgrywkaUITests: XCTestCase {
    private let app = XCUIApplication()

    @discardableResult
    private func api(_ nazwa: String, _ token: String?, _ dane: [String: Any], _ sciezka: String = "api") throws -> [String: Any] {
        var r = URLRequest(url: URL(string: "http://127.0.0.1:8765/\(sciezka)/\(nazwa)")!)
        r.httpMethod = "POST"
        r.setValue(token, forHTTPHeaderField: "X-Token")
        if sciezka == "gospodarz" { r.setValue("1", forHTTPHeaderField: "X-Gospodarz") }
        r.httpBody = try JSONSerialization.data(withJSONObject: dane)
        let gotowe = expectation(description: nazwa)
        var tresc: Data?
        URLSession.shared.dataTask(with: r) { d, _, _ in tresc = d; gotowe.fulfill() }.resume()
        wait(for: [gotowe], timeout: 10)
        let o = try XCTUnwrap(JSONSerialization.jsonObject(with: XCTUnwrap(tresc)) as? [String: Any])
        XCTAssertNil(o["error"])
        return o
    }

    private func czekaj(_ e: XCUIElement, _ czas: TimeInterval = 30, _ plik: StaticString = #filePath, _ linia: UInt = #line) {
        if e.waitForExistence(timeout: czas) { return }
        zapiszBlad()
        XCTFail("Brak: \(e)", file: plik, line: linia)
    }

    /// Zrzut i opis ekranu, żeby po nieudanym teście było widać, co się stało.
    private func zapiszBlad() {
        try? zrzut("blad")
        try? app.debugDescription.write(toFile: "/tmp/zrzuty/blad.txt", atomically: true, encoding: .utf8)
    }

    private func zrzut(_ nazwa: String) throws {
        let folder = URL(fileURLWithPath: "/tmp/zrzuty")
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try XCUIScreen.main.screenshot().pngRepresentation.write(to: folder.appendingPathComponent("\(nazwa).png"))
    }

    private func czekajNaWartosc(_ e: XCUIElement, _ fragment: String) {
        let warunek = NSPredicate(format: "value CONTAINS %@", fragment)
        let wynik = XCTWaiter().wait(for: [XCTNSPredicateExpectation(predicate: warunek, object: e)], timeout: 30)
        if wynik != .completed {
            zapiszBlad()
            XCTFail("Brak wartości \(fragment): \(e)")
        }
    }

    func testCalaGra() throws {
        continueAfterFailure = false
        app.launchArguments = ["-adres", "127.0.0.1:8765", "-spokoj", "YES"]
        app.launch()

        let imie = app.textFields["Twoje imię"]
        czekaj(imie, 90) // pierwszy start w zimnym symulatorze bywa bardzo wolny
        try zrzut("1-dolaczanie")
        imie.tap()
        imie.typeText("Marek\n")
        app.buttons["Dołącz do gry"].tap()
        czekaj(app.staticTexts["Wpisz swoje typy"])

        let ania = try XCTUnwrap(api("join", nil, ["name": "Ania"])["token"] as? String)
        for i in 0..<9 { try api("cell", ania, ["index": i, "text": "Sekret \(i)"]) }

        let typy = ["Kot wejdzie na choinkę", "Zabraknie barszczu", "Spadnie deszcz", "Babcia zapyta o prezent",
                    "Kevin w telewizji", "Wujek chrapie", "Skarpetki pod choinką", "Awaria lampek",
                    "Dziadek opowie historię z wojska o czołgu"]
        for (i, typ) in typy.enumerated() {
            app.buttons["pole\(i)"].tap()
            let wpis = app.textFields["wpis"]
            czekaj(wpis)
            wpis.tap()
            wpis.typeText(typ)
            if i == 0 { try zrzut("2-wpis") }
            app.buttons["Zapisz"].tap()
            XCTAssertTrue(wpis.waitForNonExistence(timeout: 10))
        }

        // Godziny i start ustawia się w panelu na komputerze.
        czekaj(app.staticTexts["Godziny nie są jeszcze ustawione."])
        let teraz = Int64(Date().timeIntervalSince1970 * 1000)
        try api("times", nil, ["fillUntil": teraz + 3_600_000, "playUntil": teraz + 7_200_000], "gospodarz")
        czekaj(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'Wpisywanie do'")).firstMatch)
        try zrzut("4-wpisywanie")
        try api("start", nil, [:], "gospodarz")
        czekaj(app.staticTexts["Gra trwa"])
        let ukryte = app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Sekret'"))
        XCTAssertEqual(ukryte.count, 0, "cudze wpisy są ukryte")

        try api("mark", ania, ["index": 4, "done": true])
        czekaj(app.staticTexts["Sekret 4"])
        let stan = try api("mark", ania, ["index": 0, "done": false])
        let ja = try XCTUnwrap((stan["state"] as? [String: Any])?["host"] as? String)
        app.swipeDown()

        for i in 0..<9 {
            let pole = app.buttons["pole\(i)"]
            pole.tap()
            czekajNaWartosc(pole, "Czeka na potwierdzenie")
            if i == 3 {
                try zrzut("5-gra")
                app.buttons["Potwierdź"].tap()
                XCTAssertTrue(app.staticTexts["Sekret 4"].waitForNonExistence(timeout: 10))
                app.swipeDown()
            }
            try api("confirm", ania, ["id": ja, "index": i])
            czekajNaWartosc(pole, "Odhaczone")
        }
        czekaj(app.staticTexts["Wygrywasz!"])
        try zrzut("6-koniec")

        // Ta sama plansza z włączonymi animacjami; klatki w tym czasie zapisuje skrypt na GitHubie.
        app.terminate()
        FileManager.default.createFile(atPath: "/tmp/nagrywaj", contents: nil)
        app.launchArguments = ["-adres", "127.0.0.1:8765"]
        app.launch()
        czekaj(app.staticTexts["Wygrywasz!"])
        app.terminate()
        app.launchArguments.append(contentsOf: ["-spokoj", "YES"])
        app.launch()
        czekaj(app.staticTexts["Wygrywasz!"])
        try api("new", nil, [:], "gospodarz")
        czekaj(app.staticTexts["Wpisz swoje typy"])
    }
}
