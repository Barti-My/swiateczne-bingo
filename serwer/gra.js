'use strict';
// Zasady gry. Bez sieci i plików, dzięki czemu łatwo je testować.
const crypto = require('node:crypto');

const MAX_GRACZY = 2;
const POTWIERDZENIA = 1; // tyle innych osób musi potwierdzić zgłoszone pole
const MIN_GRACZY = 2;
const POL = 9;
const MAX_TEKST = 60;
const MAX_IMIE = 16;
const LINIE = [
  [0, 1, 2], [3, 4, 5], [6, 7, 8],
  [0, 3, 6], [1, 4, 7], [2, 5, 8],
  [0, 4, 8], [2, 4, 6],
];

class BladGry extends Error {
  constructor(message, status = 400) { super(message); this.status = status; }
}

const pustaPlansza = () => Array.from({ length: POL }, () => (
  { text: '', done: false, claimedAt: null, votes: [] }));
const nowaGra = () => ({
  rev: 1, phase: 'fill', fillUntil: null, playUntil: null, result: null, players: [],
});

const linie = (p) => LINIE.filter((l) => l.every((i) => p.cells[i].done)).length;
const odhaczone = (p) => p.cells.filter((c) => c.done).length;

function zakoncz(gra, winners, reason, at) {
  gra.phase = 'ended';
  gra.result = { winners, reason, at };
}

// Przesuwa grę do właściwego etapu według zegara serwera.
function aktualizuj(gra, now) {
  let zmiana = false;
  if (gra.phase === 'fill' && gra.fillUntil !== null && now >= gra.fillUntil) {
    if (gra.players.length < MIN_GRACZY) {
      // Za mało osób do gry, więc czekamy na graczy i nowe godziny.
      gra.fillUntil = null;
      gra.playUntil = null;
    } else {
      gra.phase = 'play';
    }
    zmiana = true;
  }
  if (gra.phase === 'play' && now >= gra.playUntil) {
    // Najwięcej linii; przy remisie więcej odhaczonych pól; dalej remis.
    const wynik = (p) => linie(p) * 100 + odhaczone(p);
    const naj = Math.max(0, ...gra.players.map(wynik));
    const winners = naj === 0 ? [] : gra.players.filter((p) => wynik(p) === naj).map((p) => p.id);
    zakoncz(gra, winners, 'time', gra.playUntil);
    zmiana = true;
  }
  if (zmiana) gra.rev++;
  return zmiana;
}

function gracz(gra, token) {
  const p = token && gra.players.find((x) => x.token === token);
  if (!p) throw new BladGry('Nie jesteś już w tej grze. Dołącz ponownie.', 401);
  return p;
}

function pole(index) {
  if (!Number.isInteger(index) || index < 0 || index >= POL) throw new BladGry('Nie ma takiego pola.');
  return index;
}

const czysty = (v) => (typeof v === 'string' ? v.replace(/\s+/g, ' ').trim() : '');

const akcje = {
  join(gra, _token, { name }) {
    const imie = czysty(name);
    if (!imie) throw new BladGry('Wpisz swoje imię.');
    if (imie.length > MAX_IMIE) throw new BladGry(`Imię może mieć najwyżej ${MAX_IMIE} znaków.`);
    if (gra.phase !== 'fill') throw new BladGry('Gra już trwa. Dołączysz do następnej.', 409);
    if (gra.players.length >= MAX_GRACZY) throw new BladGry(`W grze jest już ${MAX_GRACZY} graczy.`, 409);
    if (gra.players.some((p) => p.name.toLocaleLowerCase('pl') === imie.toLocaleLowerCase('pl'))) {
      throw new BladGry('Ktoś już gra pod tym imieniem.', 409);
    }
    const p = {
      id: crypto.randomUUID(), token: crypto.randomBytes(18).toString('hex'),
      name: imie, cells: pustaPlansza(),
    };
    gra.players.push(p);
    return p.token;
  },

  cell(gra, token, { index, text }) {
    const p = gracz(gra, token);
    if (gra.phase !== 'fill') throw new BladGry('Czas na wpisywanie już minął.', 409);
    const t = czysty(text);
    if (t.length > MAX_TEKST) throw new BladGry(`Wpis może mieć najwyżej ${MAX_TEKST} znaków.`);
    p.cells[pole(index)].text = t;
  },

  // Zgłasza pole do potwierdzenia albo wycofuje zgłoszenie lub odhaczenie.
  mark(gra, token, { index, done }, now) {
    const p = gracz(gra, token);
    if (gra.phase === 'fill') throw new BladGry('Odhaczać można dopiero po zamknięciu wpisywania.', 409);
    if (gra.phase === 'ended') throw new BladGry('Gra jest już skończona.', 409);
    const c = p.cells[pole(index)];
    if (typeof done !== 'boolean') throw new BladGry('Nieprawidłowe żądanie.');
    if (!c.text) throw new BladGry('To pole jest puste, nie można go odhaczyć.');
    if (done && (c.done || c.claimedAt !== null)) return;
    c.done = false;
    c.votes = [];
    c.claimedAt = done ? now : null;
  },

  confirm(gra, token, { id, index }, now) {
    const ja = gracz(gra, token);
    if (gra.phase !== 'play') throw new BladGry('Teraz nie można potwierdzać.', 409);
    const p = gra.players.find((x) => x.id === id);
    if (!p) throw new BladGry('Nie ma takiego gracza.');
    if (p === ja) throw new BladGry('Nie możesz potwierdzić własnego pola.', 403);
    const c = p.cells[pole(index)];
    if (c.done || c.votes.includes(ja.id)) return;
    if (c.claimedAt === null) throw new BladGry('To zgłoszenie zostało wycofane.', 409);
    c.votes.push(ja.id);
    if (c.votes.length < POTWIERDZENIA) return;
    c.done = true;
    c.claimedAt = null;
    if (odhaczone(p) === POL) zakoncz(gra, [p.id], 'full', now);
  },

};

// Te akcje można wykonać tylko na komputerze z serwerem, nigdy z telefonu.
const akcjeGospodarza = {
  times(gra, { fillUntil, playUntil }, now) {
    if (gra.phase === 'ended') throw new BladGry('Gra jest już skończona.', 409);
    if (!Number.isSafeInteger(playUntil)) throw new BladGry('Ustaw obie godziny.');
    if (playUntil <= now) throw new BladGry('Koniec gry musi być w przyszłości.');
    if (gra.phase === 'fill') {
      if (!Number.isSafeInteger(fillUntil)) throw new BladGry('Ustaw obie godziny.');
      if (fillUntil <= now) throw new BladGry('Koniec wpisywania musi być w przyszłości.');
      if (playUntil <= fillUntil) throw new BladGry('Koniec gry musi być później niż koniec wpisywania.');
      gra.fillUntil = fillUntil;
    }
    gra.playUntil = playUntil;
  },

  start(gra, _dane, now) {
    if (gra.phase !== 'fill') throw new BladGry('Gra już się zaczęła.', 409);
    if (gra.playUntil === null) throw new BladGry('Najpierw ustaw godziny.');
    if (gra.players.length < MIN_GRACZY) throw new BladGry(`Potrzeba co najmniej ${MIN_GRACZY} graczy.`, 409);
    gra.fillUntil = now;
    gra.phase = 'play';
  },

  kick(gra, { id }) {
    if (gra.phase === 'ended') throw new BladGry('Gra jest już skończona.', 409);
    const i = gra.players.findIndex((p) => p.id === id);
    if (i < 0) throw new BladGry('Nie ma takiego gracza.');
    if (gra.phase === 'play' && gra.players.length <= MIN_GRACZY) {
      throw new BladGry('Zostałoby za mało osób do gry.', 409);
    }
    gra.players.splice(i, 1);
    // Głos usuniętego gracza przestaje się liczyć przy polach, które jeszcze czekają.
    for (const p of gra.players) for (const c of p.cells) if (!c.done) c.votes = c.votes.filter((v) => v !== id);
  },

  new(gra) {
    if (gra.phase !== 'ended') throw new BladGry('Ta gra jeszcze trwa.', 409);
    Object.assign(gra, { phase: 'fill', fillUntil: null, playUntil: null, result: null });
    for (const p of gra.players) p.cells = pustaPlansza();
  },
};

// Wykonuje akcję i zwraca token gracza.
function wykonaj(gra, nazwa, token, dane, now) {
  aktualizuj(gra, now);
  if (Object.hasOwn(akcjeGospodarza, nazwa)) throw new BladGry('To można zmienić tylko na komputerze z serwerem.', 403);
  if (!Object.hasOwn(akcje, nazwa)) throw new BladGry('Nie ma takiej akcji.', 404);
  const nowy = akcje[nazwa](gra, token, dane ?? {}, now);
  gra.rev++;
  return nowy ?? token;
}

function wykonajGospodarz(gra, nazwa, dane, now) {
  aktualizuj(gra, now);
  if (!Object.hasOwn(akcjeGospodarza, nazwa)) throw new BladGry('Nie ma takiej akcji.', 404);
  akcjeGospodarza[nazwa](gra, dane ?? {}, now);
  gra.rev++;
}

// Stan do panelu na komputerze. Bez treści wpisów, bo gospodarz też może grać.
function widokGospodarza(gra, now) {
  return {
    now, phase: gra.phase, fillUntil: gra.fillUntil, playUntil: gra.playUntil, maxPlayers: MAX_GRACZY,
    winners: gra.players.filter((p) => gra.result?.winners.includes(p.id)).map((p) => p.name),
    players: gra.players.map((p) => ({
      id: p.id, name: p.name, filled: p.cells.filter((c) => c.text).length, done: odhaczone(p), lines: linie(p),
    })),
  };
}

// To, co widzi dany gracz. Cudzy wpis widać tylko wtedy, gdy czeka na potwierdzenie.
function widok(gra, token, now) {
  const ja = gracz(gra, token);
  return {
    rev: gra.rev, now, phase: gra.phase, fillUntil: gra.fillUntil, playUntil: gra.playUntil,
    result: gra.result, me: ja.id, host: gra.players[0].id, maxPlayers: MAX_GRACZY, minPlayers: MIN_GRACZY,
    votesNeeded: POTWIERDZENIA,
    players: gra.players.map((p) => ({
      id: p.id, name: p.name,
      filled: p.cells.filter((c) => c.text).length,
      done: odhaczone(p), lines: linie(p),
      cells: p.cells.map((c) => ({
        text: p === ja || (gra.phase === 'play' && c.claimedAt !== null) ? c.text : '', done: c.done,
        claimedAt: c.claimedAt, votes: c.votes.length, voted: c.votes.includes(ja.id),
      })),
    })),
  };
}

module.exports = { nowaGra, aktualizuj, wykonaj, wykonajGospodarz, widok, widokGospodarza, BladGry };
