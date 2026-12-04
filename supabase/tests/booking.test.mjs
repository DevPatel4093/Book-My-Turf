import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { createUser, deleteUser, asUser, asService } from './helpers.mjs';

const turf = 'bmt-test-' + randomUUID().slice(0, 8);
const ist = offset => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(Date.now() + offset * 86400000);
const day = ist(2);
const tx = () => 'BMT-DEMO-' + randomUUID().replaceAll('-', '').slice(0, 8).toUpperCase();
const book = (user, hour, extra = {}) => asUser(user)('rpc/create_booking', { method: 'POST',
  body: { p_turf_id: turf, p_day: day, p_start_hour: hour, p_duration: 1, p_transaction_id: tx(), ...extra } });
let a, b;

before(async () => {
  a = await createUser('Booker A'); b = await createUser('Booker B');
  await asService('turfs', { method: 'POST', body: { id: turf, name: 'Test Turf', city: 'X', area: 'X', sports: ['FOOTBALL'], price_per_hour: 1000 } });
});
after(async () => {
  for (const u of [a, b]) if (u) await deleteUser(u);
  await asService('turfs?id=eq.' + turf, { method: 'DELETE' });
});

test('server calculates the amount', async () => {
  const r = await book(a, 10);
  assert.equal(r.status, 200, JSON.stringify(r.data));
  // first booking: 20% off the turf fee, (800 + 20) * 1.18
  assert.equal(Number(r.data.amount), 967.6);
  assert.equal(r.data.status, 'CONFIRMED');
  assert.equal(Number((await book(a, 11)).data.amount), 1203.6, 'second booking pays full price');
});

test('two users booking the same hour: exactly one wins', async () => {
  const results = await Promise.all([book(a, 12), book(b, 12)]);
  assert.equal(results.filter(r => r.ok).length, 1);
  assert.match(results.find(r => !r.ok).data.message, /just booked/);
});

test('invalid requests are rejected', async () => {
  assert.ok(!(await book(a, 10, { p_day: ist(-1) })).ok, 'past day');
  assert.ok(!(await book(a, 10, { p_day: ist(7) })).ok, 'day+7');
  assert.ok(!(await book(a, 14, { p_duration: 5 })).ok, 'duration 5');
  assert.ok(!(await book(a, 3)).ok, 'before opening');
  assert.ok(!(await book(a, 14, { p_transaction_id: 'x' })).ok, 'bad transaction id');
  await asService('slot_overrides', { method: 'POST', body: { turf_id: turf, day, hour: 16, price: 1000, state: 'BLOCKED' } });
  assert.ok(!(await book(a, 16)).ok, 'blocked slot');
});

test('users cannot write bookings directly or see and cancel others', async () => {
  const mine = (await book(a, 18)).data;
  const direct = await asUser(b)('bookings', { method: 'POST', body: { id: 'x', user_id: b.id, turf_id: turf, turf_name: 'x', day, start_hour: 20, duration: 1, amount: 1 } });
  assert.equal(direct.status, 403);
  assert.deepEqual((await asUser(b)('bookings?id=eq.' + mine.id)).data, []);
  assert.ok(!(await asUser(b)('rpc/cancel_booking', { method: 'POST', body: { p_booking_id: mine.id } })).ok);
  assert.ok((await asUser(a)('rpc/cancel_booking', { method: 'POST', body: { p_booking_id: mine.id } })).ok);
  assert.equal((await book(b, 18)).status, 200, 'cancel frees the hour');
});

test('retry with the same transaction id returns the same booking', async () => {
  const p_transaction_id = tx();
  const first = await book(a, 20, { p_transaction_id });
  const again = await book(a, 20, { p_transaction_id });
  assert.equal(again.status, 200, JSON.stringify(again.data));
  assert.equal(again.data.id, first.data.id);
  assert.match((await book(a, 21, { p_transaction_id })).data.message, /already used/);
});
