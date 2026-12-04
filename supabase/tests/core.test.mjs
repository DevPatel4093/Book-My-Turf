import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { createUser, deleteUser, asUser, asService } from './helpers.mjs';

let a, b;
before(async () => { a = await createUser('Player A'); b = await createUser('Player B'); });
after(async () => { for (const u of [a, b]) if (u) await deleteUser(u); });

test('new user gets a profile row', async () => {
  const r = await asUser(a)(`profiles?id=eq.${a.id}`);
  assert.equal(r.data[0]?.name, 'Player A');
  assert.equal(r.data[0]?.email, a.email);
  assert.equal(r.data[0]?.is_admin, false);
});

test('user can change own name but not make themselves admin', async () => {
  const ok = await asUser(a)(`profiles?id=eq.${a.id}`, { method: 'PATCH', body: { name: 'New Name' } });
  assert.equal(ok.status, 204);
  const bad = await asUser(a)(`profiles?id=eq.${a.id}`, { method: 'PATCH', body: { is_admin: true } });
  assert.equal(bad.status, 403);
});

test('user cannot read another profile', async () => {
  const r = await asUser(b)(`profiles?id=eq.${a.id}`);
  assert.deepEqual(r.data, []);
});

test('user cannot read or add favorites of another user', async () => {
  const mine = await asUser(a)('favorites', { method: 'POST', body: { user_id: a.id, turf_id: 'strike' } });
  assert.equal(mine.status, 201);
  assert.deepEqual((await asUser(b)(`favorites?user_id=eq.${a.id}`)).data, []);
  const forged = await asUser(b)('favorites', { method: 'POST', body: { user_id: a.id, turf_id: 'turfx' } });
  assert.equal(forged.status, 403);
});

test('normal user reads venues but cannot insert one', async () => {
  assert.ok((await asUser(a)('turfs?id=eq.strike')).data.length === 1);
  const r = await asUser(a)('turfs', { method: 'POST', body: { id: 'bmt-test-turf', name: 'X', city: 'X', area: 'X', sports: ['FOOTBALL'], price_per_hour: 1 } });
  assert.equal(r.status, 403);
  await asService('turfs?id=eq.bmt-test-turf', { method: 'DELETE' });
});

test('signed-out visitor reads nothing', async () => {
  const r = await asUser({ token: undefined })('turfs');
  assert.ok(!r.ok || r.data.length === 0);
});
