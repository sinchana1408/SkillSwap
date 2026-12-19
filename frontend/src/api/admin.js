import { api } from './client';

export function adminUrl(path, params = {}) {
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== '' && value != null) query.set(key, String(value));
  });
  return '/admin/' + path + (query.size ? '?' + query : '');
}
export const adminGet = (path, params, signal) => api.get(adminUrl(path, params), { signal }).then(r => r.data);
export const adminPost = (path, data) => api.post('/admin/' + path, data).then(r => r.data);
export const adminPut = (path, data) => api.put('/admin/' + path, data).then(r => r.data);
export const adminPatch = (path, data) => api.patch('/admin/' + path, data).then(r => r.data);

