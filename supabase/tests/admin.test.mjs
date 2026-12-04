import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { createUser, deleteUser, asUser, asService } from './helpers.mjs';

const id = 'bmt-test-' + randomUUID().slice(0, 8);
let admin, user, settingsBefore;
const offer = { id, code: 'T', detail: 'T', active: true };
const turf = { id, name: 'T', city: 'X', area: 'X', sports: ['FOOTBALL'], price_per_hour: 100 };

before(async () => {
  admin = await createUser('Admin'); user = await createUser('User');
  await asService('profiles?id=eq.' + admin.id, { method: 'PATCH', body: { is_admin: true } });
  settingsBefore = (await asService('settings')).data[0].accept_bookings;
});
after(async () => {
  await asService('settings?id=is.true', { method: 'PATCH', body: { accept_bookings: settingsBefore } });
  for (const t of ['offers', 'reviews', 'turfs']) await asService(`${t}?id=eq.${id}`, { method: 'DELETE' });
  for (const u of [admin, user]) if (u) await deleteUser(u);
});

test('normal user cannot do admin writes', async () => {
  assert.equal((await asUser(user)('turfs', { method: 'POST', body: turf })).status, 403);
  assert.equal((await asUser(user)('offers', { method: 'POST', body: offer })).status, 403);
  await asUser(user)('settings?id=is.true', { method: 'PATCH', body: { accept_bookings: !settingsBefore } });
  assert.equal((await asService('settings')).data[0].accept_bookings, settingsBefore);
  assert.ok(!(await asUser(user)('rpc/set_user_disabled', { method: 'POST', body: { p_email: admin.email, p_disabled: true } })).ok);
});

test('admin can write venues, offers, reviews and disable a user', async () => {
  assert.equal((await asUser(admin)('turfs', { method: 'POST', body: turf })).status, 201);
  assert.equal((await asUser(admin)('offers', { method: 'POST', body: offer })).status, 201);
  assert.equal((await asUser(admin)('reviews', { method: 'POST', body: { id, turf_id: id, author: 'A', stars: 5, text: 'ok', published: true } })).status, 201);
  assert.ok((await asUser(admin)('rpc/set_user_disabled', { method: 'POST', body: { p_email: user.email, p_disabled: true } })).ok);
  assert.deepEqual((await asUser(user)('turfs')).data, [], 'disabled user reads nothing');
});
