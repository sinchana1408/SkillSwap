import axios from 'axios';

const options = {
  baseURL: '/api',
  timeout: 15000,
  withCredentials: true,
  withXSRFToken: true,
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
};
const transport = axios.create(options);
export const api = axios.create(options);
export function announce(text) {
  window.dispatchEvent(new CustomEvent('skillswap:toast', { detail: text }));
}
let accessToken = null;
let refreshPromise = null;
let csrfPromise = null;
let epoch = 0;

function notify(session) {
  window.dispatchEvent(new CustomEvent('skillswap:session', { detail: session }));
}
export function establishSession(session) {
  epoch += 1;
  accessToken = session.accessToken;
  notify(session);
}
export function clearSession() {
  epoch += 1;
  accessToken = null;
  notify(null);
}
async function ensureCsrf() {
  if (document.cookie.split(';').some((part) => part.trim().startsWith('XSRF-TOKEN='))) return;
  if (!csrfPromise) csrfPromise = transport.get('/auth/csrf').finally(() => { csrfPromise = null; });
  await csrfPromise;
}
export async function registerAccount(data) {
  await ensureCsrf();
  return (await transport.post('/auth/register', data)).data;
}
export async function loginAccount(data) {
  await ensureCsrf();
  const session = (await transport.post('/auth/login', data)).data;
  establishSession(session);
  return session;
}
export function refreshAccess() {
  if (!refreshPromise) {
    const started = epoch;
    const rotate = async () => {
      await ensureCsrf();
      const session = (await transport.post('/auth/refresh')).data;
      if (epoch !== started) throw new Error('Session changed');
      accessToken = session.accessToken;
      notify(session);
      return session;
    };
    refreshPromise = (navigator.locks ? navigator.locks.request('skillswap-refresh', rotate) : rotate()).catch((error) => {
      if (epoch === started) clearSession();
      throw error;
    }).finally(() => { refreshPromise = null; });
  }
  return refreshPromise;
}
api.interceptors.request.use(async (config) => {
  if (['post', 'put', 'patch', 'delete'].includes(config.method?.toLowerCase())) await ensureCsrf();
  if (accessToken) config.headers.Authorization = 'Bearer ' + accessToken;
  return config;
});
api.interceptors.response.use((response) => response, async (error) => {
  const request = error.config;
  if (error.response?.status === 401 && request && !request._retried && accessToken) {
    request._retried = true;
    await refreshAccess();
    request.headers.Authorization = 'Bearer ' + accessToken;
    return api(request);
  }
  return Promise.reject(error);
});
export const getSystemStatus = () => api.get('/v1/system/status');

