'use strict';
const http = require('node:http');
const dgram = require('node:dgram');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const readline = require('node:readline');
const { nowaGra, aktualizuj, wykonaj, wykonajGospodarz, widok, widokGospodarza, BladGry } = require('./gra');

const PORT = Number(process.env.PORT) || 8765;
const PLIK = process.env.PLIK_GRY || path.join(__dirname, 'stan-gry.json');
const PANEL = path.join(__dirname, 'panel.html');
const APK = path.join(__dirname, '..', 'swiateczne-bingo.apk');

function wczytaj() {
  if (!fs.existsSync(PLIK)) return nowaGra();
  try {
    return JSON.parse(fs.readFileSync(PLIK, 'utf8'));
  } catch (e) {
    const kopia = `${PLIK}.uszkodzony-${Date.now()}`;
    fs.renameSync(PLIK, kopia);
    console.error(`Nie udało się odczytać zapisu gry (${e.message}). Kopia: ${kopia}`);
    return nowaGra();
  }
}

function zapisz() {
  fs.writeFileSync(`${PLIK}.tmp`, JSON.stringify(gra));
  fs.renameSync(`${PLIK}.tmp`, PLIK);
}

let gra = wczytaj();

function json(res, status, dane) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(JSON.stringify(dane));
}

async function cialo(req) {
  const czesci = [];
  let rozmiar = 0;
  for await (const c of req) {
    rozmiar += c.length;
    if (rozmiar > 4096) throw new BladGry('Za duże żądanie.', 413);
    czesci.push(c);
  }
  try {
    return JSON.parse(Buffer.concat(czesci).toString('utf8') || '{}');
  } catch {
    throw new BladGry('Nieprawidłowe żądanie.');
  }
}

const STRONA = `<!doctype html><html lang="pl"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>Świąteczne bingo</title>
<style>body{margin:0;min-height:100vh;display:grid;place-items:center;background:#12382f;color:#f6efdf;font:18px/1.5 system-ui}
main{padding:24px;max-width:22rem}h1{font:700 34px/1.1 Georgia,serif;margin:0 0 12px}
a{display:block;margin:24px 0;padding:16px;background:#b3262e;color:#fff;text-align:center;text-decoration:none;border-radius:8px;font-weight:600}</style>
<main><h1>Świąteczne bingo</h1><p>Pobierz aplikację na telefon z Androidem i zainstaluj ją.</p>
<a href="/swiateczne-bingo.apk">Pobierz aplikację</a>
<p>Jeśli telefon zapyta, zezwól przeglądarce na instalowanie aplikacji.</p></main></html>`;

// Panel działa tylko dla przeglądarki na tym komputerze. Nagłówki chronią przed obcymi stronami
// otwartymi w tej samej przeglądarce.
function tylkoTenKomputer(req) {
  const zdalny = (req.socket.remoteAddress || '').replace('::ffff:', '');
  const host = (req.headers.host || '').replace(/:\d+$/, '');
  if (zdalny !== '127.0.0.1' || !['localhost', '127.0.0.1'].includes(host)) {
    throw new BladGry('Panel działa tylko na komputerze z serwerem.', 403);
  }
  if (req.method === 'POST' && req.headers['x-gospodarz'] !== '1') throw new BladGry('Nieprawidłowe żądanie.', 403);
}

const serwer = http.createServer(async (req, res) => {
  try {
    const sciezka = new URL(req.url, 'http://x').pathname;
    const token = req.headers['x-token'];
    if (req.method === 'GET' && sciezka === '/') {
      res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
      return res.end(STRONA);
    }
    if (req.method === 'GET' && sciezka === '/swiateczne-bingo.apk') {
      if (!fs.existsSync(APK)) throw new BladGry('Brak pliku aplikacji na serwerze.', 404);
      res.writeHead(200, {
        'Content-Type': 'application/vnd.android.package-archive',
        'Content-Length': fs.statSync(APK).size,
        'Content-Disposition': 'attachment; filename="swiateczne-bingo.apk"',
      });
      return fs.createReadStream(APK).on('error', () => res.destroy()).pipe(res);
    }
    if (sciezka === '/gospodarz' || sciezka.startsWith('/gospodarz/')) {
      tylkoTenKomputer(req);
      if (req.method === 'GET' && sciezka === '/gospodarz') {
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'X-Frame-Options': 'DENY', 'Cache-Control': 'no-store' });
        return res.end(fs.readFileSync(PANEL));
      }
      const dane = req.method === 'POST' ? await cialo(req) : null;
      const now = Date.now();
      if (dane) {
        wykonajGospodarz(gra, sciezka.slice('/gospodarz/'.length), dane, now);
        zapisz();
      } else if (sciezka !== '/gospodarz/stan') {
        throw new BladGry('Nie znaleziono.', 404);
      } else if (aktualizuj(gra, now)) zapisz();
      return json(res, 200, widokGospodarza(gra, now));
    }
    if (req.method === 'GET' && sciezka === '/api/state') {
      const now = Date.now();
      if (aktualizuj(gra, now)) zapisz();
      return json(res, 200, widok(gra, token, now));
    }
    if (req.method === 'POST' && sciezka.startsWith('/api/')) {
      const dane = await cialo(req);
      const now = Date.now();
      const t = wykonaj(gra, sciezka.slice(5), token, dane, now);
      zapisz();
      return json(res, 200, { token: t, state: widok(gra, t, now) });
    }
    throw new BladGry('Nie znaleziono.', 404);
  } catch (e) {
    if (!(e instanceof BladGry)) console.error(e);
    if (res.headersSent) return res.destroy();
    json(res, e.status || 500, { error: e instanceof BladGry ? e.message : 'Błąd serwera.' });
  }
});

serwer.on('error', (e) => {
  console.error(e.code === 'EADDRINUSE'
    ? `Port ${PORT} jest zajęty. Serwer bingo jest prawdopodobnie już włączony.` : e.message);
  process.exit(1);
});

serwer.listen(PORT, '0.0.0.0', () => {
  console.log('\n  ŚWIĄTECZNE BINGO - serwer działa. Nie zamykaj tego okna.\n');
  console.log('  Na telefonie w tej samej sieci Wi-Fi otwórz:');
  for (const lista of Object.values(os.networkInterfaces())) {
    for (const a of lista) if (a.family === 'IPv4' && !a.internal) console.log(`    http://${a.address}:${PORT}`);
  }
  console.log(`\n  Ustawienia gry, tylko na tym komputerze:\n    http://localhost:${PORT}/gospodarz`);
  console.log('\n  Wpisz "reset" i naciśnij Enter, aby usunąć graczy i zacząć od zera.\n');
});

// Telefony pytają rozgłoszeniowo, gdzie jest serwer; odpowiadamy numerem portu.
const szukanie = dgram.createSocket('udp4');
szukanie.on('message', (m, kto) => {
  if (m.toString() === 'BINGO?') szukanie.send(`BINGO!${PORT}`, kto.port, kto.address);
});
szukanie.on('error', (e) => {
  console.error(`Automatyczne wyszukiwanie nie działa (${e.message}). Adres trzeba wpisać ręcznie.`);
  szukanie.close();
});
szukanie.bind(PORT);

readline.createInterface({ input: process.stdin }).on('line', (l) => {
  if (l.trim().toLowerCase() !== 'reset') return;
  gra = nowaGra();
  zapisz();
  console.log('  Gra wyczyszczona.');
});
