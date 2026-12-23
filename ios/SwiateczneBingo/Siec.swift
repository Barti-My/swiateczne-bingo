import Foundation

let domyslnyPort = 8765

struct Pole: Decodable {
    let text: String
    let done: Bool
    /// Czas zgłoszenia pola, które czeka na potwierdzenie przez innych.
    let claimedAt: Int64?
    let votes: Int
    let voted: Bool
}

struct Gracz: Decodable, Identifiable {
    let id: String
    let name: String
    let filled: Int
    let done: Int
    let lines: Int
    let cells: [Pole]
}

struct Wynik: Decodable {
    let winners: [String]
    let reason: String
}

struct Gra: Decodable {
    enum Etap: String, Decodable { case fill, play, ended }

    let rev: Int
    let now: Int64
    let phase: Etap
    let fillUntil: Int64?
    let playUntil: Int64?
    let result: Wynik?
    let me: String
    let host: String
    let maxPlayers: Int
    let minPlayers: Int
    let votesNeeded: Int
    let players: [Gracz]

    var ja: Gracz? { players.first { $0.id == me } }
    var gospodarz: String { players.first { $0.id == host }?.name ?? "gospodarz" }
    var jestemGospodarzem: Bool { me == host }
}

struct Odpowiedz: Decodable {
    let token: String
    let state: Gra
}

/// Odmowa serwera z komunikatem dla gracza.
struct OdmowaSerwera: Error {
    let status: Int
    let komunikat: String
}

enum Siec {
    private struct Blad: Decodable { let error: String }

    private static let sesja: URLSession = {
        let k = URLSessionConfiguration.ephemeral
        k.timeoutIntervalForRequest = 4
        return URLSession(configuration: k)
    }()

    private static func zapytaj<T: Decodable>(
        _ adres: String, _ sciezka: String, token: String?, dane: [String: Any]? = nil
    ) async throws -> T {
        guard let url = URL(string: "http://\(adres)/api/\(sciezka)") else { throw URLError(.badURL) }
        var zadanie = URLRequest(url: url)
        if let token { zadanie.setValue(token, forHTTPHeaderField: "X-Token") }
        if let dane {
            zadanie.httpMethod = "POST"
            zadanie.setValue("application/json", forHTTPHeaderField: "Content-Type")
            zadanie.httpBody = try JSONSerialization.data(withJSONObject: dane)
        }
        let (tresc, odpowiedz) = try await sesja.data(for: zadanie)
        let status = (odpowiedz as? HTTPURLResponse)?.statusCode ?? 0
        if status >= 400 {
            let blad = try JSONDecoder().decode(Blad.self, from: tresc)
            throw OdmowaSerwera(status: status, komunikat: blad.error)
        }
        return try JSONDecoder().decode(T.self, from: tresc)
    }

    static func stan(_ adres: String, token: String) async throws -> Gra {
        try await zapytaj(adres, "state", token: token)
    }

    static func akcja(_ adres: String, _ nazwa: String, token: String?, dane: [String: Any]) async throws -> Odpowiedz {
        try await zapytaj(adres, nazwa, token: token, dane: dane)
    }

    /// Szuka serwera w sieci lokalnej. Zwraca "adres:port" albo nil.
    static func znajdz() async -> String? {
        await Task.detached(priority: .userInitiated) { szukaj() }.value
    }

    /// iOS nie pozwala na rozgłaszanie bez zgody Apple, więc pytamy po kolei każdy adres w sieci.
    private static func szukaj() -> String? {
        let cele = adresyWSieci()
        let gniazdo = socket(AF_INET, SOCK_DGRAM, 0)
        guard !cele.isEmpty, gniazdo >= 0 else { return nil }
        defer { close(gniazdo) }
        var limit = timeval(tv_sec: 0, tv_usec: 700_000)
        setsockopt(gniazdo, SOL_SOCKET, SO_RCVTIMEO, &limit, socklen_t(MemoryLayout<timeval>.size))
        let pytanie = Array("BINGO?".utf8)

        for _ in 0..<3 {
            for cel in cele {
                var a = sockaddr_in()
                a.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
                a.sin_family = sa_family_t(AF_INET)
                a.sin_port = in_port_t(domyslnyPort).bigEndian
                a.sin_addr.s_addr = cel.bigEndian
                _ = withUnsafePointer(to: &a) { w in
                    w.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                        sendto(gniazdo, pytanie, pytanie.count, 0, $0, socklen_t(MemoryLayout<sockaddr_in>.size))
                    }
                }
            }
            var bufor = [UInt8](repeating: 0, count: 64)
            var kto = sockaddr_in()
            var rozmiar = socklen_t(MemoryLayout<sockaddr_in>.size)
            let ile = withUnsafeMutablePointer(to: &kto) { w in
                w.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                    recvfrom(gniazdo, &bufor, 64, 0, $0, &rozmiar)
                }
            }
            guard ile > 0 else { continue }
            let tekst = String(decoding: bufor.prefix(ile), as: UTF8.self)
            guard tekst.hasPrefix("BINGO!"), let port = Int(tekst.dropFirst(6)) else { continue }
            let ip = UInt32(bigEndian: kto.sin_addr.s_addr)
            return "\(ip >> 24).\(ip >> 16 & 255).\(ip >> 8 & 255).\(ip & 255):\(port)"
        }
        return nil
    }

    /// Adresy z tej samej podsieci Wi-Fi (ostatnia liczba od 1 do 254).
    private static func adresyWSieci() -> [UInt32] {
        var lista: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&lista) == 0 else { return [] }
        defer { freeifaddrs(lista) }
        var podsieci = Set<UInt32>()
        var nastepny = lista
        while let i = nastepny?.pointee {
            nastepny = i.ifa_next
            guard let adres = i.ifa_addr, adres.pointee.sa_family == sa_family_t(AF_INET),
                  String(cString: i.ifa_name).hasPrefix("en") else { continue }
            let ip = adres.withMemoryRebound(to: sockaddr_in.self, capacity: 1) {
                UInt32(bigEndian: $0.pointee.sin_addr.s_addr)
            }
            podsieci.insert(ip & 0xFFFF_FF00)
        }
        return podsieci.flatMap { p in (1...254).map { p | UInt32($0) } }
    }
}
