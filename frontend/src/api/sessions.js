import { api, announce } from './client';
function changed(r, text) {
  window.dispatchEvent(new Event('skillswap:sessions-changed'));
  window.dispatchEvent(new Event('skillswap:exchanges-changed'));
  announce(text);
  return r.data;
}
export const sessionApi = {
  propose: (data,key) => api.post('/sessions',data,{headers:{'Idempotency-Key':key}}).then(r => changed(r,'Session proposed.')),
  action: (id,action,data) => api.patch('/sessions/' + id + '/' + action,data || null).then(r => changed(r,'Session update saved.')),
  reschedule: (id,data) => api.patch('/sessions/' + id + '/reschedule',data).then(r => changed(r,'Replacement time proposed.')),
  completeExchange: id => api.patch('/exchanges/' + id + '/complete').then(r => changed(r,'Exchange completion confirmed.')),
};

export function proposalKey() {
  const bytes=crypto.getRandomValues(new Uint8Array(16));
  bytes[6]=(bytes[6]&15)|64;bytes[8]=(bytes[8]&63)|128;
  const hex=Array.from(bytes,b=>b.toString(16).padStart(2,'0')).join('');
  return [hex.slice(0,8),hex.slice(8,12),hex.slice(12,16),hex.slice(16,20),hex.slice(20)].join('-');
}

