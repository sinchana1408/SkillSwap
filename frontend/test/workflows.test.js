import test, { before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { createServer } from 'vite';

let server, auth, guard, admin, shared, exchanges, sessions, reputation, notifications, matches, forms, theme, ui;
before(async () => {
  server = await createServer({ configFile:false, optimizeDeps:{noDiscovery:true,include:[]}, server:{middlewareMode:true,hmr:false}, appType:'custom' });
  const load = name => server.ssrLoadModule('/src/' + name + '.jsx');
  [auth,guard,admin,shared,exchanges,sessions,reputation,notifications,matches,forms,theme,ui] = await Promise.all([
    'auth/AuthContext','auth/ProtectedRoute','admin/AdminArea','features/shared','features/exchanges',
    'features/sessions','features/reputation','features/notifications','features/matches',
    'pages/Authentication','theme','ui',
  ].map(load));
});
after(async () => { await server?.close(); });
const render = (component, props, user = {id:1,roles:['ROLE_USER']}, loading = false) => renderToStaticMarkup(
  React.createElement(theme.ThemeProvider,null,
    React.createElement(auth.AuthContext.Provider,{value:{user,loading}},React.createElement(component,props))));

test('protected routes wait for restoration and withhold private content without a user', () => {
  assert.match(render(guard.ProtectedRoute,{children:'Private'},null,true),/Restoring your session/);
  assert.equal(render(guard.ProtectedRoute,{children:'Private'},null), '');
  assert.equal(render(guard.ProtectedRoute,{children:'Private'}), 'Private');
});
test('admin routes deny ordinary users', () => {
  assert.match(render(admin.AdminArea,{path:'/admin'}),/Administrator access is required/);
});
test('API errors distinguish network, authentication, permissions and validation', () => {
  assert.match(shared.message(new Error()),/reach the server/);
  assert.match(shared.message({response:{status:401}}),/session has expired/);
  assert.match(shared.message({response:{status:403}}),/permission/);
  assert.equal(shared.message({response:{status:400,data:{errors:{name:'Required'}}}}),'Required');
});
test('registration exposes accessible password controls and requirements', () => {
  const html = render(forms.AuthPage,{register:true});
  for (const text of ['Password requirements','Show password','Confirm password','required']) assert.ok(html.includes(text));
});
test('one-way matches cannot initiate an exchange', () => {
  const html = render(exchanges.MatchExchangeAction,{match:{matchType:'ONE_WAY_MATCH'},relationships:[]});
  assert.match(html,/Mutual skill compatibility/); assert.doesNotMatch(html,/Send Exchange Request/);
  assert.match(render(exchanges.MatchExchangeAction,{match:{matchType:'MUTUAL_MATCH'},relationships:[]}),/Send Exchange Request/);
});
test('exchange actions depend on the current participant and state', () => {
  const item={id:3,status:'PENDING',sender:{id:2},receiver:{id:1}};
  const incoming=render(exchanges.ExchangeActionButtons,{item});
  assert.match(incoming,/Accept/); assert.match(incoming,/Reject/); assert.doesNotMatch(incoming,/Cancel request/);
  const outgoing=render(exchanges.ExchangeActionButtons,{item},{id:2});
  assert.match(outgoing,/Cancel request/); assert.doesNotMatch(outgoing,/Accept/);
  assert.doesNotMatch(render(exchanges.ExchangeActionButtons,{item:{...item,status:'COMPLETED'}}),/Accept|Reject|Cancel/);
});
test('session proposal actions are reserved for the other participant', () => {
  const session={id:3,status:'PROPOSED',proposer:{id:2},teacher:{id:1,displayName:'A'},learner:{id:2,displayName:'B'},
    startsAt:'2030-01-07T09:00:00Z',timezone:'UTC',skill:{name:'Java'}};
  assert.match(render(sessions.SessionCard,{session}),/>Confirm</);
  assert.doesNotMatch(render(sessions.SessionCard,{session},{id:2}),/>Confirm</);
});
test('rating and report forms expose labeled controls and confidential wording', () => {
  const stars=render(reputation.StarRating,{value:3,onChange:()=>{},label:'Knowledge'});
  assert.match(stars,/<legend[^>]*>Knowledge/); assert.equal((stars.match(/type="radio"/g)||[]).length,5);
  const report=render(reputation.ReportDialog,{target:'USER',id:2,onClose:()=>{}});
  assert.match(report,/role="dialog"/); assert.match(report,/confidential/); assert.match(report,/required/);
  assert.match(render(reputation.RateSessionDialog,{session:{sessionId:1,role:'LEARNER'},onClose:()=>{}}),/Teaching quality/);
});
test('notifications expose read and dismiss actions without interpreting HTML', () => {
  const html=render(notifications.NotificationItem,{item:{id:1,title:'<script>',message:'Hello',type:'REVIEW_RECEIVED',createdAt:'2030-01-01T00:00:00Z'}});
  assert.match(html,/&lt;script&gt;/); assert.match(html,/Mark read/); assert.match(html,/Dismiss/);
});
test('match loading and accessibility states are announced', () => {
  assert.match(render(matches.MatchPreview),/aria-label="Loading"/);
  assert.match(render(ui.Progress,{value:60,label:'Profile completion'}),/aria-valuenow="60"/);
  assert.match(render(ui.ErrorState,{children:'Unavailable'}),/role="alert"/);
});
test('theme selector offers system, light and dark preferences', () => {
  const html=render(theme.ThemeProvider,{children:React.createElement(theme.ThemeControl)});
  for (const text of ['Appearance','System','Light','Dark']) assert.ok(html.includes(text));
});
