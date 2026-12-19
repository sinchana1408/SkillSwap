import { api, announce } from './client';

const changed = (response, text) => {
  window.dispatchEvent(new Event('skillswap:exchanges-changed'));
  announce(text);
  return response.data;
};
export const exchangeApi = {
  create: data => api.post('/exchanges', data).then(r => changed(r, 'Exchange request sent.')),
  change: (id, action, reason) => api.patch('/exchanges/' + id + '/' + action,
    action === 'cancel' ? { reason: reason || null } : null).then(r => changed(r, {
      accept:'Exchange request accepted.', reject:'Exchange request rejected.', cancel:'Exchange cancelled.',
    }[action] || 'Exchange updated.')),
};

