import React, { useCallback, useEffect, useRef, useState } from 'react';
import { api } from '../api/client';
import { reputationApi } from '../api/reputation';
import { navigate } from '../navigation';
import { action, secondary, field, panel, Link, Pager, Status, useRemote, message } from './shared';
import { Icon } from '../ui';
import { notificationDestination as destination } from '../routes';

const types = ['EXCHANGE_RECEIVED','EXCHANGE_ACCEPTED','EXCHANGE_REJECTED','EXCHANGE_CANCELLED','EXCHANGE_COMPLETED',
  'SESSION_PROPOSED','SESSION_CONFIRMED','SESSION_DECLINED','SESSION_RESCHEDULE_PROPOSED','SESSION_RESCHEDULE_CONFIRMED',
  'SESSION_RESCHEDULE_DECLINED','SESSION_RESCHEDULE_CANCELLED','SESSION_CANCELLED','SESSION_COMPLETED',
  'SESSION_REMINDER_24H','SESSION_REMINDER_1H','REVIEW_RECEIVED','REVIEW_REMINDER','SYSTEM_ANNOUNCEMENT'];
const labels = { exchanges:'Exchange notifications', sessions:'Session notifications', reminders:'Session reminders',
  reviews:'Review notifications', announcements:'System announcements' };
const label = s => s.toLowerCase().replaceAll('_',' ').replace(/^./, c => c.toUpperCase());
const pollMs = Math.max(15000, Math.min(300000, Number(import.meta.env.VITE_NOTIFICATION_POLL_MS) || 30000));

function usePolling(refresh) {
  useEffect(() => {
    const run = () => { if (!document.hidden) refresh(); };
    const timer = window.setInterval(run,pollMs);
    document.addEventListener('visibilitychange',run); window.addEventListener('focus',run);
    for (const event of ['notifications','sessions','exchanges','reviews']) window.addEventListener('skillswap:' + event + '-changed',run);
    run();
    return () => {
      clearInterval(timer); document.removeEventListener('visibilitychange',run); window.removeEventListener('focus',run);
      for (const event of ['notifications','sessions','exchanges','reviews']) window.removeEventListener('skillswap:' + event + '-changed',run);
    };
  },[refresh]);
}
export function NotificationItem({ item:n, onChanged, compact=false }) {
  const [error,setError] = useState(''), [busy,setBusy] = useState(false);
  async function run(work) {
    setBusy(true); setError('');
    try { await work(); onChanged?.(); } catch (e) { setError(message(e)); } finally { setBusy(false); }
  }
  function open() {
    run(async () => { if (!n.readAt) await reputationApi.read(n.id); navigate(destination(n)); });
  }
  return <article className={'rounded border p-3 ' + (n.readAt ? 'border-slate-700' : 'border-teal-700 bg-teal-950/40')}>
    <button className="text-left font-semibold text-teal-300 underline" disabled={busy} onClick={open}>{n.title || label(n.type)}</button>
    <p className="text-sm text-slate-300">{n.message}</p>
    <p className="text-xs text-slate-400">{new Date(n.createdAt).toLocaleString()} · {n.readAt ? 'Read' : 'Unread'}</p>
    {!compact && <div className="mt-2 flex gap-2">
      {!n.readAt && <button className={secondary} disabled={busy} onClick={() => run(() => reputationApi.read(n.id))}>Mark read</button>}
      <button className={secondary} disabled={busy} onClick={() => run(() => reputationApi.dismiss(n.id))}>Dismiss</button></div>}
    {error && <p role="alert" className="text-red-300">{error}</p>}</article>;
}
export function NotificationBell() {
  const [count,setCount] = useState(null), [open,setOpen] = useState(false), [rows,setRows] = useState([]), [error,setError] = useState('');
  const pending = useRef(null);
  useEffect(() => () => pending.current?.abort(), []);
  useEffect(() => {
    if (!open) return;
    const close = e => { if (e.key === 'Escape') setOpen(false); };
    window.addEventListener('keydown', close); return () => window.removeEventListener('keydown', close);
  }, [open]);
  const refresh = useCallback(() => {
    pending.current?.abort();
    const controller = new AbortController();
    pending.current = controller;
    const failed = () => { if (!controller.signal.aborted) setError('Notifications unavailable.'); };
    api.get('/notifications/unread-count', {signal:controller.signal}).then(r => {
      if (!controller.signal.aborted) {setCount(r.data.count);setError('');}
    }).catch(failed);
    if (open) api.get('/notifications', {params:{size:5},signal:controller.signal}).then(r => {
      if (!controller.signal.aborted) setRows(r.data.content);
    }).catch(failed);
  },[open]);
  usePolling(refresh);
  return <div className="relative"><button className={secondary + ' !px-2'} aria-label={'Notifications' + (count == null ? '' : ', ' + count + ' unread')} aria-expanded={open} onClick={() => setOpen(!open)}>
    <Icon name="bell"/>{count > 0 && <span className="rounded-full bg-tint px-1.5 text-xs text-link">{count}</span>}</button>
    {open && <div className={panel + ' fixed right-4 top-16 z-30 max-h-[75dvh] w-72 max-w-[calc(100vw-2rem)] space-y-2 overflow-y-auto shadow-float sm:absolute sm:right-0 sm:top-full'}>
      <div className="flex justify-between"><strong>Notifications</strong><button onClick={() => setOpen(false)}>Close</button></div>
      {error && <p role="alert">{error}</p>}{!error && !rows.length && <p>No notifications.</p>}
      {rows.map(n => <NotificationItem key={n.id} item={n} compact onChanged={() => {setOpen(false);refresh();}}/>)}
      <div onClick={() => setOpen(false)}><Link to="/notifications">All notifications</Link></div></div>}</div>;
}
export function NotificationsPage() {
  const [page,setPage] = useState(0), [read,setRead] = useState(''), [type,setType] = useState('');
  const [error,setError] = useState(''), [busy,setBusy] = useState(false);
  const params = new URLSearchParams({page:String(page),size:'10',...(read ? {read} : {}),...(type ? {type} : {})});
  const { data,loading,error:loadError,reload } = useRemote('/notifications?' + params);
  const refresh = useCallback(() => reload(),[reload]);
  usePolling(refresh);
  async function all() {
    setBusy(true); setError('');
    try { await reputationApi.readAll(); reload(); } catch (e) { setError(message(e)); } finally { setBusy(false); }
  }
  return <section className={panel}><h1 className="text-2xl font-bold">Notifications</h1>
    <div className="my-3 flex flex-wrap gap-3"><Link to="/notifications/preferences">Notification preferences</Link>
      <Link to="/settings/blocked">Blocked users</Link><button className={secondary} disabled={busy} onClick={all}>Mark all read</button></div>
    <div className="grid gap-3 sm:grid-cols-2"><label>Read status<select className={field} value={read}
      onChange={e => {setRead(e.target.value);setPage(0);}}><option value="">All</option><option value="false">Unread</option><option value="true">Read</option></select></label>
      <label>Type<select className={field} value={type} onChange={e => {setType(e.target.value);setPage(0);}}>
        <option value="">All types</option>{types.map(t => <option key={t} value={t}>{label(t)}</option>)}</select></label></div>
    <Status loading={loading} error={loadError}/>{error && <p role="alert">{error}</p>}
    {!loading && !loadError && data && <div className="my-3 space-y-2">{data.content.length ?
      data.content.map((n,i) => <React.Fragment key={n.id}>
        {(i === 0 || new Date(n.createdAt).toDateString() !== new Date(data.content[i-1].createdAt).toDateString()) &&
          <h2 className="pt-3 text-sm font-semibold text-muted">{new Date(n.createdAt).toLocaleDateString(undefined,{dateStyle:'medium'})}</h2>}
        <NotificationItem item={n} onChanged={reload}/></React.Fragment>) : <p>No notifications found.</p>}
      <Pager page={data} onPage={setPage}/></div>}</section>;
}
export function NotificationPreferences() {
  const {data,loading,error,reload} = useRemote('/users/me/notification-preferences');
  const [draft,setDraft] = useState(null), [failure,setFailure] = useState(''), [saved,setSaved] = useState(false), [busy,setBusy] = useState(false);
  async function save(e) {
    e.preventDefault(); setBusy(true); setFailure(''); setSaved(false);
    try { await reputationApi.preferences(draft || data); setDraft(null); setSaved(true); reload(); }
    catch (err) {setFailure(message(err));} finally {setBusy(false);}
  }
  return <section className={panel}><h1 className="text-2xl font-bold">Notification preferences</h1>
    <Status loading={loading} error={error}/>{!loading && data && <form className="my-3 space-y-3" onSubmit={save}>
      {Object.entries(labels).map(([key,title]) => <label key={key} className="flex items-center gap-2">
        <input type="checkbox" checked={(draft || data)[key]} onChange={e => {setDraft({... (draft || data),[key]:e.target.checked});setSaved(false);}}/>{title}</label>)}
      <p className="text-sm text-slate-400">Essential security and account notices cannot be disabled.</p>
      {failure && <p role="alert">{failure}</p>}{saved && <p role="status">Preferences saved.</p>}
      <button className={action} disabled={busy}>Save preferences</button></form>}</section>;
}
export function ReputationDashboard() {
  const [userId,setUserId] = useState(null);
  useEffect(() => { const c = new AbortController(); api.get('/users/me',{signal:c.signal}).then(r => setUserId(r.data.id)).catch(() => {}); return () => c.abort(); },[]);
  return userId && <DashboardStats userId={userId}/>;
}
function DashboardStats({ userId }) {
  const summary = useRemote('/users/' + userId + '/rating-summary');
  const awaiting = useRemote('/reviews/eligible-sessions?size=1');
  const unread = useRemote('/notifications/unread-count');
  const reminders24 = useRemote('/notifications?type=SESSION_REMINDER_24H&size=20');
  const reminders1 = useRemote('/notifications?type=SESSION_REMINDER_1H&size=20');
  const upcoming = useRemote('/sessions/upcoming?size=100');
  const recent = useRemote('/notifications?size=5');
  const upcomingIds = new Set((upcoming.data?.content || []).map(s => s.id));
  const reminders = [...(reminders24.data?.content || []), ...(reminders1.data?.content || [])]
    .filter(n => n.sessionId && upcomingIds.has(n.sessionId)).sort((a,b) => b.createdAt.localeCompare(a.createdAt)).slice(0,5);
  return <section className="my-5"><div className="flex justify-between"><h2 className="text-xl font-semibold">Reputation and activity</h2>
    <Link to="/reviews">My reviews</Link></div>
    <Status loading={summary.loading || awaiting.loading || unread.loading} error={summary.error || awaiting.error || unread.error}/>
    {summary.data && awaiting.data && unread.data && <div className="my-3 grid gap-2 sm:grid-cols-2">
      {[['Average rating',summary.data.averageOverall == null ? 'Not yet rated' : summary.data.averageOverall.toFixed(1)],
        ['Received reviews',summary.data.total],['Completed sessions',summary.data.completedSessions],
        ['Awaiting review',awaiting.data.totalElements],['Unread notifications',unread.data.count]].map(([k,v]) =>
        <div key={k} className="rounded border border-slate-700 p-2"><p className="text-sm text-slate-400">{k}</p><p>{v}</p></div>)}</div>}
    <h3 className="font-semibold">Upcoming sessions</h3>
    <Link to="/sessions/upcoming">View upcoming sessions and reminders</Link>
    <Status loading={reminders24.loading || reminders1.loading || upcoming.loading} error={reminders24.error || reminders1.error || upcoming.error}/>
    {reminders.length ? reminders.map(n => <p key={n.id} className="text-sm"><Link to={'/sessions/' + n.sessionId}>
      {n.type.endsWith('1H') ? 'One-hour reminder' : '24-hour reminder'}</Link> · {new Date(n.createdAt).toLocaleString()}</p>) :
      !reminders24.loading && !reminders1.loading && !upcoming.loading && <p className="text-sm text-slate-400">No upcoming reminders.</p>}
    <h3 className="mt-3 font-semibold">Recent activity</h3><Status loading={recent.loading} error={recent.error}/>
    {recent.data && (recent.data.content.length ? recent.data.content.map(n => <p key={n.id} className="text-sm">{n.message}</p>) : <p>No recent notifications.</p>)}
  </section>;
}

