'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { nowaGra, aktualizuj, wykonaj, widok } = require('./gra');

function przygotuj(n = 3) {
  const g = nowaGra();
  const t = Array.from({ length: n }, (_, i) => wykonaj(g, 'join', null, { name: `G${i}` }, 0));
  for (const x of t) for (let i = 0; i < 9; i++) wykonaj(g, 'cell', x, { index: i, text: `w${i}` }, 0);
  wykonaj(g, 'times', t[0], { fillUntil: 100, playUntil: 200 }, 0);
  return { g, t };
}
const zglos = (g, t, index, now = 150) => wykonaj(g, 'mark', t, { index, done: true }, now);
const potwierdz = (g, kto, czyje, index, now = 150) =>
  wykonaj(g, 'confirm', kto, { id: g.players.find((p) => p.token === czyje).id, index }, now);
// Zgłoszenie i potwierdzenie przez dwie pozostałe osoby.
const odhacz = (g, t, pola, now = 150) => pola.forEach((index) => {
  zglos(g, t, index, now);
  g.players.filter((p) => p.token !== t).slice(0, 2).forEach((p) => potwierdz(g, p.token, t, index, now));
});

test('najwyżej 4 graczy i bez powtórzonych imion', () => {
  const { g } = przygotuj(3);
  assert.throws(() => wykonaj(g, 'join', null, { name: 'g1' }, 0), /imieniem/);
  wykonaj(g, 'join', null, { name: 'Czwarty' }, 0);
  assert.throws(() => wykonaj(g, 'join', null, { name: 'Piąty' }, 0), /4 graczy/);
});

test('wpisywanie działa tylko do ustalonej godziny, odhaczanie dopiero po niej', () => {
  const { g, t } = przygotuj();
  assert.throws(() => wykonaj(g, 'mark', t[0], { index: 0, done: true }, 99), /dopiero/);
  wykonaj(g, 'cell', t[0], { index: 0, text: 'ok' }, 99);
  assert.throws(() => wykonaj(g, 'cell', t[0], { index: 0, text: 'x' }, 100), /minął/);
  odhacz(g, t[0], [0], 100);
});

test('cudzy wpis widać tylko, gdy czeka na potwierdzenie', () => {
  const { g, t } = przygotuj();
  assert.equal(widok(g, t[0], 0).players[1].cells[0].text, '');
  assert.equal(widok(g, t[0], 0).players[1].filled, 9);
  aktualizuj(g, 100);
  const tekst = () => widok(g, t[0], 150).players[1].cells[0].text;
  assert.equal(tekst(), '');
  zglos(g, t[1], 0);
  assert.equal(tekst(), 'w0');
  potwierdz(g, t[0], t[1], 0);
  potwierdz(g, t[2], t[1], 0);
  assert.equal(tekst(), '');
  zglos(g, t[1], 1);
  aktualizuj(g, 200);
  assert.equal(widok(g, t[0], 200).players[1].cells[1].text, '');
  assert.ok(!JSON.stringify(widok(g, t[0], 100)).includes(t[1]));
});

test('pole zalicza się dopiero po potwierdzeniu przez dwie inne osoby', () => {
  const { g, t } = przygotuj(4);
  aktualizuj(g, 100);
  const c = g.players[0].cells[0];
  assert.throws(() => potwierdz(g, t[1], t[0], 0), /wycofane/);
  zglos(g, t[0], 0);
  assert.throws(() => potwierdz(g, t[0], t[0], 0), /własnego/);
  potwierdz(g, t[1], t[0], 0);
  potwierdz(g, t[1], t[0], 0); // ta sama osoba nie liczy się dwa razy
  zglos(g, t[0], 0); // ponowne zgłoszenie nie kasuje głosów
  assert.equal(c.votes.length, 1);
  assert.equal(c.done, false);
  potwierdz(g, t[2], t[0], 0);
  assert.equal(c.done, true);
});

test('wycofanie kasuje głosy, a niepotwierdzone pola nie liczą się na koniec', () => {
  const { g, t } = przygotuj();
  zglos(g, t[0], 0);
  potwierdz(g, t[1], t[0], 0);
  wykonaj(g, 'mark', t[0], { index: 0, done: false }, 150);
  for (const i of [0, 1, 2]) { zglos(g, t[0], i); potwierdz(g, t[2], t[0], i); }
  assert.equal(g.players[0].cells[0].votes.length, 1);
  aktualizuj(g, 200);
  assert.deepEqual(g.result.winners, []);
});

test('gra nie rusza, gdy jest mniej niż 3 graczy', () => {
  const { g, t } = przygotuj(2);
  assert.throws(() => wykonaj(g, 'start', t[0], {}, 10), /co najmniej 3/);
  aktualizuj(g, 100);
  assert.equal(g.phase, 'fill');
  assert.equal(g.fillUntil, null);
  assert.equal(g.players[0].cells[0].text, 'w0');
});

test('usunięcie gracza kasuje jego głos i nie może zostawić mniej niż 3 osób', () => {
  const { g, t } = przygotuj(4);
  zglos(g, t[0], 0);
  potwierdz(g, t[3], t[0], 0);
  wykonaj(g, 'kick', t[0], { id: g.players[3].id }, 150);
  assert.equal(g.players[0].cells[0].votes.length, 0);
  assert.throws(() => wykonaj(g, 'kick', t[0], { id: g.players[2].id }, 150), /za mało/);
});

test('pierwszy z pełną planszą wygrywa od razu', () => {
  const { g, t } = przygotuj();
  odhacz(g, t[0], [0, 1, 2, 3, 4, 5, 6, 7]);
  odhacz(g, t[1], [0, 1, 2, 3, 4, 5, 6, 7, 8]);
  assert.equal(g.phase, 'ended');
  assert.deepEqual(g.result, { winners: [g.players[1].id], reason: 'full', at: 150 });
  assert.throws(() => odhacz(g, t[0], [8]), /skończona/);
});

test('po czasie wygrywa najwięcej linii, nawet przy mniejszej liczbie pól', () => {
  const { g, t } = przygotuj();
  odhacz(g, t[0], [0, 1, 2, 4, 8]); // rząd i przekątna: 2 linie, 5 pól
  odhacz(g, t[1], [0, 1, 3, 5, 7, 8]); // 0 linii, 6 pól
  aktualizuj(g, 200);
  assert.deepEqual(g.result.winners, [g.players[0].id]);
  assert.equal(widok(g, t[0], 200).players[0].lines, 2);
});

test('remis w liniach rozstrzyga liczba pól, potem jest remis', () => {
  const a = przygotuj();
  odhacz(a.g, a.t[0], [0, 1, 2]);
  odhacz(a.g, a.t[1], [0, 1, 2, 3]);
  aktualizuj(a.g, 200);
  assert.deepEqual(a.g.result.winners, [a.g.players[1].id]);
  const b = przygotuj();
  odhacz(b.g, b.t[0], [0, 1, 2]);
  odhacz(b.g, b.t[1], [3, 4, 5]);
  aktualizuj(b.g, 200);
  assert.equal(b.g.result.winners.length, 2);
});

test('bez odhaczeń nikt nie wygrywa, także gdy serwer był wyłączony', () => {
  const { g } = przygotuj();
  aktualizuj(g, 5000);
  assert.deepEqual(g.result, { winners: [], reason: 'time', at: 200 });
});

test('pustego pola nie można odhaczyć, a odhaczenie można cofnąć', () => {
  const { g, t } = przygotuj();
  wykonaj(g, 'cell', t[0], { index: 4, text: '  ' }, 0);
  assert.throws(() => odhacz(g, t[0], [4]), /puste/);
  odhacz(g, t[0], [0]);
  wykonaj(g, 'mark', t[0], { index: 0, done: false }, 150);
  assert.equal(g.players[0].cells[0].done, false);
});

test('tylko gospodarz zmienia godziny, usuwa graczy i zaczyna nową grę', () => {
  const { g, t } = przygotuj();
  for (const a of ['times', 'start', 'kick', 'new']) assert.throws(() => wykonaj(g, a, t[1], {}, 0), /gospodarz/);
  assert.throws(() => wykonaj(g, 'times', t[0], { fillUntil: 50, playUntil: 50 }, 0), /później/);
  wykonaj(g, 'start', t[0], {}, 10);
  assert.equal(g.phase, 'play');
  wykonaj(g, 'times', t[0], { playUntil: 300 }, 20);
  aktualizuj(g, 250);
  assert.equal(g.phase, 'play');
  aktualizuj(g, 300);
  wykonaj(g, 'new', t[0], {}, 301);
  assert.equal(g.phase, 'fill');
  assert.equal(g.players.length, 3);
  assert.equal(g.players[0].cells[0].text, '');
  wykonaj(g, 'kick', t[0], { id: g.players[1].id }, 302);
  assert.throws(() => widok(g, t[1], 302), /Dołącz ponownie/);
});
