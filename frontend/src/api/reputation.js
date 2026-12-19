import { api, announce } from './client';

function changed(response) {
  for (const name of ['reviews','notifications','matches']) window.dispatchEvent(new Event('skillswap:' + name + '-changed'));
  return response.data;
}
function withNotice(response, text) {
  const data = changed(response); announce(text); return data;
}
export const reputationApi = {
  submit: data => api.post('/reviews', data).then(r => withNotice(r,'Review submitted.')),
  edit: (id, data) => api.put('/reviews/' + id, data).then(r => withNotice(r,'Review updated.')),
  withdraw: id => api.delete('/reviews/' + id).then(r => withNotice(r,'Review withdrawn.')),
  read: id => api.patch('/notifications/' + id + '/read').then(changed),
  readAll: () => api.patch('/notifications/read-all').then(changed),
  dismiss: id => api.delete('/notifications/' + id).then(changed),
  preferences: data => api.put('/users/me/notification-preferences', data).then(r => withNotice(r,'Preferences saved.')),
  block: id => api.post('/users/' + id + '/block').then(r => withNotice(r,'User blocked.')),
  unblock: id => api.delete('/users/' + id + '/block').then(r => withNotice(r,'User unblocked.')),
  report: data => api.post('/reports', data).then(r => r.data),
};

