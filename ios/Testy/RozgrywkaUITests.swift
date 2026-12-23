import XCTest

/// Cała gra w symulatorze. Wymaga świeżo uruchomionego serwera na tym samym Macu (port 8765).
final class RozgrywkaUITests: XCTestCase {
    private let app = XCUIApplication()

    @discardableResult
    private func api(_ nazwa: String, _ token: String?, _ dane: [String: Any]) throws -> [String: Any] {
        var r = URLRequest(url: URL(string: "http://127.0.0.1:8765/api/\(nazwa)")!)
        r.httpMethod = "POST"
        r.setValue(token, forHTTPHeaderField: "X-Token")
        r.httpBody = try JSONSerialization.data(withJSONObject: dane)
        let gotowe = expectation(description: nazwa)
        var tresc: Data?
        URLSession.shared.dataTask(with: r) { d, _, _ in tresc = d; gotowe.fulfill() }.resume()
        wait(for: [gotowe], timeout: 10)
        let o = try XCTUnwrap(JSONSerialization.jsonObject(with: XCTUnwrap(tresc)) as? [String: Any])
        XCTAssertNil(o["error"])
        return o
    }

    private func czekaj(_ e: XCUIElement, _ plik: StaticString = #filePath, _ linia: UInt = #line) {
        XCTAssertTrue(e.waitForExistence(timeout: 15), "Brak: \(e)", file: plik, line: linia)
    }

    private func zrzut(_ nazwa: String) throws {
        let folder = URL(fileURLWithPath: "/tmp/zrzuty")
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try XCUIScreen.main.screenshot().pngRepresentation.write(to: folder.appendingPathComponent("\(nazwa).png"))
    }

    private func czekajNaWartosc(_ e: XCUIElement, _ fragment: String) {
        let warunek = NSPredicate(format: "value CONTAINS %@", fragment)
        wait(for: [XCTNSPredicateExpectation(predicate: warunek, object: e)], timeout: 15)
    }

    func testCalaGra() throws {
        continueAfterFailure = false
        app.launchArguments = ["-adres", "127.0.0.1:8765", "-spokoj", "YES"]
        app.launch()

        let imie = app.textFields["Twoje imię"]
        czekaj(imie)
        try zrzut("1-dolaczanie")
        imie.tap()
        imie.typeText("Marek\n")
        app.buttons["Dołącz do gry"].tap()
        czekaj(app.staticTexts["Wpisz swoje typy"])

        let ania = try XCTUnwrap(api("join", nil, ["name": "Ania"])["token"] as? String)
        let ola = try XCTUnwrap(api("join", nil, ["name": "Ola"])["token"] as? String)
        for i in 0..<9 { for t in [ania, ola] { try api("cell", t, ["index": i, "text": "Sekret \(i)"]) } }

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

        app.swipeUp()
        app.buttons["Ustaw godziny"].tap()
        czekaj(app.staticTexts["Koniec wpisywania"])
        try zrzut("3-godziny")
        app.buttons["Zapisz"].tap()
        czekaj(app.buttons["Zacznij od razu"])
        try zrzut("4-wpisywanie")
        app.buttons["Zacznij od razu"].tap()
        app.alerts.buttons["Zacznij grę"].tap()
        czekaj(app.staticTexts["Gra trwa"])
        let ukryte = app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Sekret'"))
        XCTAssertEqual(ukryte.count, 0, "cudze wpisy są ukryte")

        try api("mark", ania, ["index": 4, "done": true])
        czekaj(app.staticTexts["Sekret 4"])
        let stan = try api("mark", ola, ["index": 0, "done": false])
        let ja = try XCTUnwrap((stan["state"] as? [String: Any])?["host"] as? String)
        app.swipeDown()

        for i in 0..<9 {
            let pole = app.buttons["pole\(i)"]
            pole.tap()
            czekajNaWartosc(pole, "0 z 2")
            try api("confirm", ania, ["id": ja, "index": i])
            czekajNaWartosc(pole, "1 z 2")
            if i == 3 {
                try zrzut("5-gra")
                app.buttons["Potwierdź"].tap()
                XCTAssertTrue(app.staticTexts["Sekret 4"].waitForNonExistence(timeout: 10))
                app.swipeDown()
            }
            try api("confirm", ola, ["id": ja, "index": i])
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
        czekaj(app.buttons["Nowa gra"])
        app.buttons["Nowa gra"].tap()
        app.alerts.buttons["Zacznij nową"].tap()
        czekaj(app.staticTexts["Wpisz swoje typy"])
    }
}
