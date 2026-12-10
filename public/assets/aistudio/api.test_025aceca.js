import test from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from '../server.js';

async function startTestServer() {
  const server = createServer();
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  return { server, baseUrl: `http://127.0.0.1:${port}` };
}

async function api(baseUrl, path, { method = 'GET', token, body } = {}) {
  const res = await fetch(`${baseUrl}${path}`, {
    method,
    headers: {
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(body ? { 'Content-Type': 'application/json' } : {})
    },
    ...(body ? { body: JSON.stringify(body) } : {})
  });
  const data = await res.json();
  return { status: res.status, data };
}

test('9. End-to-end API: registration, private match 403, spectator 403 on move, rating update, & private exclusion', async () => {
  const { server, baseUrl } = await startTestServer();
  try {
    // Register Alice, Bob, and Eve (spectator/outsider)
    const regA = await api(baseUrl, '/api/auth/register', { method: 'POST', body: { username: 'Alice', password: 'secret' } });
    assert.equal(regA.status, 201);
    const tokenA = regA.data.token;

    const regB = await api(baseUrl, '/api/auth/register', { method: 'POST', body: { username: 'Bob', password: 'secret' } });
    assert.equal(regB.status, 201);
    const tokenB = regB.data.token;

    const regE = await api(baseUrl, '/api/auth/register', { method: 'POST', body: { username: 'Eve', password: 'secret' } });
    assert.equal(regE.status, 201);
    const tokenE = regE.data.token;

    // Alice creates a PRIVATE match
    const privCreate = await api(baseUrl, '/api/matches', {
      method: 'POST',
      token: tokenA,
      body: { preset: '6x6', visibility: 'private', allowSpectators: true }
    });
    assert.equal(privCreate.status, 201);
    const privMatch = privCreate.data.match;

    // Eve cannot read private match directly (403)
    const eveRead = await api(baseUrl, `/api/matches/${privMatch.id}`, { token: tokenE });
    assert.equal(eveRead.status, 403);

    // Private match is excluded from public match list & public history
    const pubList = await api(baseUrl, '/api/matches');
    assert.equal(pubList.data.matches.some((m) => m.id === privMatch.id), false);

    const eveHist = await api(baseUrl, '/api/history', { token: tokenE });
    assert.equal(eveHist.data.matches.some((m) => m.id === privMatch.id), false);

    // Bob joins private match via roomCode
    const bobJoin = await api(baseUrl, '/api/matches/join', {
      method: 'POST',
      token: tokenB,
      body: { roomCode: privMatch.roomCode }
    });
    assert.equal(bobJoin.status, 200);
    assert.equal(bobJoin.data.match.status, 'active');

    // Eve joins as spectator
    const eveWatch = await api(baseUrl, '/api/matches/join', {
      method: 'POST',
      token: tokenE,
      body: { matchId: privMatch.id, asSpectator: true }
    });
    assert.equal(eveWatch.status, 200);
    assert.equal(eveWatch.data.role, 'spectator');

    // Spectator Eve cannot submit a move (403)
    const eveMove = await api(baseUrl, `/api/matches/${privMatch.id}/move`, {
      method: 'POST',
      token: tokenE,
      body: { word: 'STAR', startRow: 0, startCol: 0, direction: 'H' }
    });
    assert.equal(eveMove.status, 403);

    // Alice submits valid move PLAY
    const aliceMove = await api(baseUrl, `/api/matches/${privMatch.id}/move`, {
      method: 'POST',
      token: tokenA,
      body: { word: 'PLAY', startRow: 0, startCol: 0, direction: 'H', clientMoveId: 'm1' }
    });
    assert.equal(aliceMove.status, 200);
    assert.equal(aliceMove.data.move.pointsEarned, 4);

    // Bob resigns -> Alice wins & ratings update on leaderboard
    const bobResign = await api(baseUrl, `/api/matches/${privMatch.id}/resign`, {
      method: 'POST',
      token: tokenB
    });
    assert.equal(bobResign.status, 200);
    assert.equal(bobResign.data.match.status, 'completed');
    assert.equal(bobResign.data.match.winnerId, regA.data.user.uid);

    const lb = await api(baseUrl, '/api/leaderboards/all_time');
    assert.equal(lb.status, 200);
    const aliceRow = lb.data.entries.find((e) => e.username === 'Alice');
    const bobRow = lb.data.entries.find((e) => e.username === 'Bob');
    assert.ok(aliceRow.rating > 1200, 'Winner rating should increase');
    assert.ok(bobRow.rating < 1200, 'Loser rating should decrease');
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});
