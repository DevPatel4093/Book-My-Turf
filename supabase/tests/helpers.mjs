// Backend test helpers. Creates throwaway users and removes only what it created.
import { readFileSync } from 'node:fs';
import { randomUUID } from 'node:crypto';

const env = Object.fromEntries(readFileSync(new URL('../../.env', import.meta.url), 'utf8')
  .split(/\r?\n/).filter(Boolean).map(l => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1)]));
const url = env.SUPABASE_URL;

async function call(path, { method = 'GET', key = env.SUPABASE_ANON_KEY, token = key, body, prefer } = {}) {
  const res = await fetch(url + path, {
    method,
    headers: { apikey: key, Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', ...(prefer && { Prefer: prefer }) },
    body: body && JSON.stringify(body),
  });
  const text = await res.text();
  return { status: res.status, ok: res.ok, data: text ? JSON.parse(text) : null };
}

export const asUser = user => (path, options = {}) => call('/rest/v1/' + path, { ...options, token: user.token });
export const asService = (path, options = {}) => call('/rest/v1/' + path, { ...options, key: env.SUPABASE_SERVICE_KEY });

export async function createUser(name = 'Test Player') {
  const email = `bmt-test-${randomUUID()}@example.com`, password = randomUUID();
  const made = await call('/auth/v1/admin/users', { method: 'POST', key: env.SUPABASE_SERVICE_KEY,
    body: { email, password, email_confirm: true, user_metadata: { full_name: name } } });
  if (!made.ok) throw new Error('create user: ' + JSON.stringify(made.data));
  const session = await call('/auth/v1/token?grant_type=password', { method: 'POST', body: { email, password } });
  if (!session.ok) throw new Error('sign in: ' + JSON.stringify(session.data));
  return { id: made.data.id, email, token: session.data.access_token };
}

export const deleteUser = user => call('/auth/v1/admin/users/' + user.id, { method: 'DELETE', key: env.SUPABASE_SERVICE_KEY });
