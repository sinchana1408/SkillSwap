import { spawn } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { mkdtemp, rm, mkdir } from 'node:fs/promises';
import path from 'node:path';

const origin = process.env.E2E_ORIGIN || 'http://127.0.0.1:5174';
const chrome = process.env.CHROME_EXE || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
const root = path.resolve('.tools');
await mkdir(root, { recursive: true });
const profile = await mkdtemp(path.join(root, 'chrome-auth-'));
const port = 19222;
const browser = spawn(chrome, ['--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check',
  '--remote-debugging-port=' + port, '--user-data-dir=' + profile, '--disk-cache-dir=' + path.join(profile, 'cache'), 'about:blank'],
  { windowsHide: true, stdio: 'ignore' });
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
async function until(fn, label, timeout = 30000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) { try { const result = await fn(); if (result) return result; } catch {} await sleep(150); }
  throw new Error('Timed out: ' + label);
}
let socket;
try {
  const pages = await until(async () => {
    const r = await fetch('http://127.0.0.1:' + port + '/json/list'); return r.ok && await r.json();
  }, 'Chrome debugging');
  socket = new WebSocket(pages.find((p) => p.type === 'page').webSocketDebuggerUrl);
  await new Promise((resolve, reject) => { socket.onopen = resolve; socket.onerror = reject; });
  let id = 0, errors = 0;
  const pending = new Map(), responses = [];
  socket.onmessage = ({ data }) => {
    const message = JSON.parse(data);
    if (message.id) {
      const item = pending.get(message.id); if (!item) return;
      pending.delete(message.id); message.error ? item.reject(new Error(message.error.message)) : item.resolve(message.result);
    } else if (message.method === 'Runtime.exceptionThrown') errors++;
    else if (message.method === 'Network.responseReceived') {
      const { url, status } = message.params.response;
      if (url.startsWith(origin + '/api/')) responses.push([new URL(url).pathname, status]);
    }
  };
  function command(method, params = {}) {
    const next = ++id;
    return new Promise((resolve, reject) => { pending.set(next, { resolve, reject }); socket.send(JSON.stringify({ id: next, method, params })); });
  }
  async function evaluate(expression) {
    const result = await command('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
    if (result.exceptionDetails) throw new Error('Browser evaluation failed');
    return result.result.value;
  }
  const waitFor = (expression, label) => until(() => evaluate(expression), label);
  const fill = async (values) => evaluate('(() => { const v=' + JSON.stringify(values) +
    '; for (const [name,value] of Object.entries(v)) { const el=document.querySelector(\'input[name="\' + name + \'"]\'); if(!el) return false; el.value=value; } return true; })()');
  const submit = async (name) => evaluate('document.querySelector(\'input[name="' + name + '"]\').form.requestSubmit()');
  const clickText = async (text) => evaluate('Array.from(document.querySelectorAll("a,button")).find(e => e.textContent.includes(' + JSON.stringify(text) + ')).click()');
  await command('Page.enable'); await command('Runtime.enable'); await command('Network.enable');
  await command('Page.navigate', { url: origin + '/register' });
  await waitFor('!!document.querySelector(\'input[name="fullName"]\')', 'registration form');
  const idPart = randomBytes(8).toString('hex'), email = idPart + '@example.test';
  const password = randomBytes(24).toString('base64url') + 'A!1';
  const nextPassword = randomBytes(24).toString('base64url') + 'B!2';
  await fill({ fullName: 'Browser Example', username: 'u_' + idPart, email, password, confirmPassword: password });
  await submit('fullName'); await waitFor('location.pathname === "/login"', 'registration');
  await fill({ email, password }); await submit('email');
  await waitFor('location.pathname === "/dashboard" && !!document.querySelector(\'input[name="displayName"]\')', 'login dashboard');
  await until(() => responses.some(([p, s]) => p === '/api/users/me' && s === 200), 'profile retrieval');
  const refreshed = await evaluate('(async () => { const {refreshAccess}=await import("/src/api/client.js"); const session=await refreshAccess(); window.__testAccess=session.accessToken; return 200; })()');
  if (refreshed !== 200) throw new Error('Refresh failed: HTTP ' + refreshed);
  const admin = await evaluate('(async () => (await fetch("/api/admin/status",{headers:{Authorization:"Bearer "+window.__testAccess}})).status)()');
  if (admin !== 403) throw new Error('User unexpectedly accessed admin status');
  const refreshCount = responses.filter(([p, s]) => p === '/api/auth/refresh' && s === 200).length;
  await command('Page.reload');
  await until(() => responses.filter(([p, s]) => p === '/api/auth/refresh' && s === 200).length > refreshCount, 'reload refresh');
  await waitFor('location.pathname === "/dashboard" && !!document.querySelector(\'input[name="displayName"]\')', 'reload session restoration');
  await fill({ displayName: 'Updated Browser Example', bio: 'Learning', timezone: 'UTC' });
  await submit('displayName');
  await waitFor('document.body.textContent.includes("Profile updated.")', 'profile update');
  await fill({ currentPassword: password, newPassword: nextPassword, confirmPassword: nextPassword });
  await submit('currentPassword'); await waitFor('location.pathname === "/login"', 'password change');
  await fill({ email, password: nextPassword }); await submit('email');
  await waitFor('location.pathname === "/dashboard"', 'login after password change');
  const beforeReload = responses.filter(([p, s]) => p === '/api/auth/refresh' && s === 200).length;
  await command('Page.reload');
  await until(() => responses.filter(([p, s]) => p === '/api/auth/refresh' && s === 200).length > beforeReload, 'restore after password change');
  await waitFor('location.pathname === "/dashboard" && !!document.querySelector(\'input[name="displayName"]\')', 'restored dashboard');
  await clickText('Log out'); await waitFor('location.pathname === "/login"', 'logout');
  const revoked = await evaluate('(async () => { const {refreshAccess}=await import("/src/api/client.js"); try { await refreshAccess(); return 200; } catch(e) { return e.response?.status || 0; } })()');
  if (revoked !== 401) throw new Error('Logged-out session unexpectedly refreshed: ' + revoked);
  if (errors) throw new Error('Browser runtime errors: ' + errors);
  console.log('Browser flow passed: register, login, profile, refresh, reload, update, password, logout, revocation and admin denial.');
  console.log('Observed API statuses:', JSON.stringify(responses));
} finally {
  if (socket?.readyState === WebSocket.OPEN) { try { socket.send(JSON.stringify({ id: 999999, method: 'Browser.close' })); } catch {} socket.close(); }
  browser.kill();
  await sleep(1000);
  if (path.dirname(profile) === root && path.basename(profile).startsWith('chrome-auth-')) {
    await rm(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 300 }).catch(() => {});
  }
}





