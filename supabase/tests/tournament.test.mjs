import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { createUser, deleteUser, asUser, asService } from './helpers.mjs';

const run = 'bmt-test-' + randomUUID().slice(0, 8), open = run + '-open', closed = run + '-closed';
const date = offset => new Date(Date.now() + offset * 86400000).toISOString().slice(0, 10);
const register = (user, id) => asUser(user)('rpc/register_tournament', { method: 'POST',
  body: { p_tournament_id: id, p_team: 'Team', p_captain: 'Captain', p_phone: '9876543210', p_transaction_id: 'BMT-DEMO-ABCD1234' } });
let users = [];

before(async () => {
  users = [await createUser(), await createUser(), await createUser()];
  const row = (id, deadline) => ({ id, name: 'Cup', sport: 'FOOTBALL', city: 'X', venue: 'X', event_date: date(10),
    registration_deadline: deadline, team_size: 5, max_teams: 2, entry_fee: 500, prize_pool: 1000 });
  await asService('tournaments', { method: 'POST', body: [row(open, date(5)), row(closed, date(-2))] });
});
after(async () => {
  for (const u of users) await deleteUser(u);
  await asService(`tournaments?id=in.(${open},${closed})`, { method: 'DELETE' });
});

test('registration rules', async () => {
  const [a, b, c] = users;
  const first = await register(a, open);
  assert.equal(first.status, 200, JSON.stringify(first.data));
  assert.equal(first.data.amount, 500);
  assert.match((await register(a, open)).data.message, /already registered/);
  assert.ok((await register(b, open)).ok);
  assert.match((await register(c, open)).data.message, /full/);
  assert.match((await register(c, closed)).data.message, /closed/);
});

test('normal user cannot change status or see other registrations', async () => {
  const [a, b] = users;
  const mine = (await asUser(a)(`tournament_registrations?user_id=eq.${a.id}`)).data[0];
  assert.deepEqual((await asUser(b)(`tournament_registrations?user_id=eq.${a.id}`)).data, []);
  assert.ok(!(await asUser(a)('rpc/set_registration_status', { method: 'POST', body: { p_id: mine.id, p_status: 'CANCELLED' } })).ok);
});
