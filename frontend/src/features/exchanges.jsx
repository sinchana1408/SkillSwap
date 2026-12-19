import React, { useEffect, useState } from 'react';
import { useAuth } from '../auth/AuthContext';
import { exchangeApi } from '../api/exchanges';
import { field, action, secondary, panel, Link, Pager, Status, Modal, message, useRemote, useDebounced } from './shared';
import { ScheduleSessionModal, ExchangeSessions } from './sessions';
import { ReportButton } from './reputation';

const statuses = ['PENDING','ACCEPTED','REJECTED','CANCELLED','COMPLETED'];
const tabs = [['','All requests'],['/incoming','Incoming'],['/outgoing','Outgoing'],['/active','Active exchanges'],['/history','History']];
const date = value => value ? new Date(value).toLocaleString() : 'Unknown';
const colors = { PENDING:'bg-amber-900 text-amber-200', ACCEPTED:'bg-teal-900 text-teal-200',
  REJECTED:'bg-red-950 text-red-200', CANCELLED:'bg-slate-700 text-slate-200', COMPLETED:'bg-blue-900 text-blue-200' };

function useExchangeRemote(url) {
  const remote=useRemote(url);
  useEffect(() => {
    window.addEventListener('skillswap:exchanges-changed',remote.reload);
    return () => window.removeEventListener('skillswap:exchanges-changed',remote.reload);
  }, [remote.reload]);
  return remote;
}

export function ExchangeStatusBadge({ status }) {
  return <span className={'rounded-full px-3 py-1 text-xs font-semibold ' + (colors[status] || '')}>{status}</span>;
}
function ExchangeProgress({ status }) {
  if (status === 'REJECTED' || status === 'CANCELLED') return <p className="mt-3 text-sm text-muted">Request closed</p>;
  const step = { PENDING:0, ACCEPTED:1, COMPLETED:2 }[status];
  if (step == null) return null;
  return <ol aria-label="Exchange progress" className="mt-3 flex flex-wrap gap-2">
    {['Requested','Accepted','Completed'].map((label,i) => <li key={label} aria-current={i === step ? 'step' : undefined}
      className={'rounded-full px-2.5 py-1 text-xs font-medium ' + (i <= step ? 'bg-tint text-link' : 'bg-raised text-muted')}>{label}</li>)}
  </ol>;
}
export function ExchangeConfirmationDialog({ actionName, busy, error, onClose, onConfirm }) {
  const [reason,setReason] = useState('');
  return <Modal title={actionName === 'reject' ? 'Reject request?' : 'Cancel exchange request?'} onClose={() => !busy && onClose()}>
    <form onSubmit={e => { e.preventDefault(); onConfirm(reason); }} className="space-y-3">
      <p>This action will end the request and cannot be reversed.</p>
      {actionName === 'cancel' && <p className="text-sm text-slate-400">Keep contact details and meeting locations out of your reason.</p>}
      {actionName === 'cancel' && <label>Cancellation reason (optional)
        <textarea name="reason" className={field} maxLength={500} value={reason} onChange={e => setReason(e.target.value)}/></label>}
      <Status error={error}/>
      <button className={action} disabled={busy}>{busy ? 'Processing…' : 'Confirm ' + actionName}</button>
      <button type="button" className={secondary + ' ml-2'} disabled={busy} onClick={onClose}>Go back</button>
    </form>
  </Modal>;
}
export function ExchangeActionButtons({ item }) {
  const { user }=useAuth();
  const [confirm,setConfirm]=useState(''), [busy,setBusy]=useState(false), [error,setError]=useState('');
  const incoming=item.receiver.id === user.id, outgoing=item.sender.id === user.id;
  async function run(kind,reason) {
    if (busy) return;
    setBusy(true); setError('');
    try { await exchangeApi.change(item.id,kind,reason); setConfirm(''); }
    catch(e) { setError(message(e)); } finally { setBusy(false); }
  }
  function ask(kind) { setError(''); setConfirm(kind); }
  return <div className="mt-3 flex flex-wrap gap-2">
    {item.status === 'PENDING' && incoming && <>
      <button className={action} disabled={busy} onClick={() => run('accept')}>{busy ? 'Processing…' : 'Accept'}</button>
      <button className={secondary} disabled={busy} onClick={() => ask('reject')}>Reject</button></>}
    {((item.status === 'PENDING' && outgoing) || (item.status === 'ACCEPTED' && (incoming || outgoing))) &&
      <button className={secondary} disabled={busy} onClick={() => ask('cancel')}>Cancel {item.status === 'ACCEPTED' ? 'exchange' : 'request'}</button>}
    {!confirm && <Status error={error}/>}
    {confirm && <ExchangeConfirmationDialog actionName={confirm} busy={busy} error={error}
      onClose={() => { setConfirm(''); setError(''); }} onConfirm={reason => run(confirm,reason)}/>}
  </div>;
}
export function ExchangeRequestCard({ item, detail = false }) {
  const { user }=useAuth(), other=item.sender.id === user.id ? item.receiver : item.sender;
  const [schedule,setSchedule]=useState(false);
  return <article className={panel}>
    <div className="flex flex-wrap items-center gap-3">
      <span className="rounded-full bg-teal-800 p-3" aria-hidden="true">{other.avatarInitials}</span>
      <div className="grow"><h3 className="text-lg font-semibold">{other.displayName}</h3>
        <p className="text-sm text-slate-400">{item.sender.id === user.id ? 'Outgoing' : 'Incoming'} · {date(item.createdAt)}</p></div>
      <ExchangeStatusBadge status={item.status}/>
    </div>
    <div className="mt-3 grid gap-2 sm:grid-cols-2">
      <div className="rounded-lg bg-raised p-3"><p className="text-xs text-muted">Offered by {item.sender.displayName}</p><p className="font-semibold">{item.offeredSkill.name}</p></div>
      <div className="rounded-lg bg-raised p-3"><p className="text-xs text-muted">Requested from {item.receiver.displayName}</p><p className="font-semibold">{item.requestedSkill.name}</p></div>
    </div>
    <ExchangeProgress status={item.status}/>
    {item.introduction && <p className="mt-2 whitespace-pre-wrap break-words text-slate-300">{item.introduction}</p>}
    {item.cancellationReason && <p className="mt-2 break-words text-slate-400">Reason · {item.cancellationReason}</p>}
    {!detail && <div className="mt-2"><Link to={'/exchanges/' + item.id}>View details</Link></div>}
    <ExchangeActionButtons item={item}/>
    {!detail && item.status==='ACCEPTED' && <button className={action+' mt-3'} onClick={()=>setSchedule(true)}>Schedule Session</button>}
    {schedule && <ScheduleSessionModal exchange={item} onClose={()=>setSchedule(false)}/>}
  </article>;
}
export function ExchangeFilters({ q, setQ, status, setStatus, sort, setSort, showStatus }) {
  return <div className={panel + ' mb-4 grid gap-3 md:grid-cols-3'}>
    <label>Search participants or skills<input className={field} value={q} maxLength={100} onChange={e => setQ(e.target.value)}/></label>
    {showStatus && <label>Status<select className={field} value={status} onChange={e => setStatus(e.target.value)}>
      <option value="">All statuses</option>{statuses.map(s => <option key={s}>{s}</option>)}</select></label>}
    <label>Sort<select className={field} value={sort} onChange={e => setSort(e.target.value)}>
      <option value="createdAt">Newest created</option><option value="updatedAt">Recently updated</option></select></label>
  </div>;
}
export function ExchangeRequests({ scope = '' }) {
  const [q,setQ]=useState(''), [status,setStatus]=useState(''), [sort,setSort]=useState('createdAt'), [page,setPage]=useState(0);
  const query=useDebounced(q);
  const params=new URLSearchParams({ page:String(page), size:'12', sort, direction:'DESC', ...(query ? { q:query } : {}),
    ...(status && scope !== '/active' ? { status } : {}) });
  const data=useExchangeRemote('/exchanges' + scope + '?' + params);
  const reset = setter => value => { setter(value); setPage(0); };
  return <section>
    <h1 className="mb-4 text-2xl font-bold">{tabs.find(([s]) => s === scope)?.[1] || 'Exchange requests'}</h1>
    <nav aria-label="Exchange views" className="mb-4 flex flex-wrap gap-4">{tabs.map(([s,label]) =>
      <Link key={s} to={'/exchanges' + s}>{label}</Link>)}</nav>
    <ExchangeFilters q={q} setQ={reset(setQ)} status={status} setStatus={reset(setStatus)} sort={sort}
      setSort={reset(setSort)} showStatus={scope !== '/active'}/>
    <Status loading={data.loading} error={data.error}/>
    {!data.loading && !data.error && data.data && <>
      {data.data.content.length ? <div className="grid gap-4 md:grid-cols-2">{data.data.content.map(item =>
        <ExchangeRequestCard key={item.id} item={item}/>)}</div> : <p className="text-slate-400">No requests found.</p>}
      <Pager page={data.data} onPage={setPage}/>
    </>}
  </section>;
}
export function ExchangeDetails({ id }) {
  const data=useExchangeRemote('/exchanges/' + id);
  return <section><Link to="/exchanges">All exchange requests</Link><h1 className="my-4 text-2xl font-bold">Exchange details</h1>
    <Status loading={data.loading} error={data.error}/>
    {!data.loading && !data.error && data.data && <ExchangeRequestCard item={data.data} detail/>}
    {!data.loading && !data.error && data.data && <ExchangeSessions exchange={data.data}/>}
    {!data.loading && !data.error && data.data && <ReportButton target="EXCHANGE" id={id}/>}
  </section>;
}
export function ExchangeDashboard() {
  const data=useExchangeRemote('/exchanges/statistics');
  return <section className="my-5"><div className="flex flex-wrap justify-between gap-2">
    <h2 className="text-xl font-semibold">Skill exchanges</h2><Link to="/exchanges">Manage exchanges</Link></div>
    <Status loading={data.loading} error={data.error}/>
    {!data.loading && !data.error && data.data && <>
      <div className="my-3 grid gap-2 sm:grid-cols-3">{[['Incoming pending',data.data.incomingPending,'/incoming'],
        ['Outgoing pending',data.data.outgoingPending,'/outgoing'],['Active exchanges',data.data.active,'/active']].map(([label,count,path]) =>
        <div key={label} className="rounded border border-slate-700 p-3"><Link to={'/exchanges' + path}>{label}</Link>
          <p className="text-2xl">{count}</p></div>)}</div>
      <h3 className="font-semibold">Recent exchange activity</h3>
      {data.data.recent.length ? <ul>{data.data.recent.map(x => <li key={x.id} className="my-2">
        <Link to={'/exchanges/' + x.id}>{x.sender.displayName} · {x.receiver.displayName}</Link> <ExchangeStatusBadge status={x.status}/>
      </li>)}</ul> : <p className="text-slate-400">No exchange activity yet.</p>}
    </>}
  </section>;
}
export function ExchangeRequestModal({ match, relationships, onClose, onCreated }) {
  const offers=match.matchedLearningSkills, wants=match.matchedTeachingSkills;
  const [offered,setOffered]=useState(String(offers[0]?.skillId || ''));
  const [requested,setRequested]=useState(String(wants[0]?.skillId || ''));
  const [intro,setIntro]=useState(''), [busy,setBusy]=useState(false), [error,setError]=useState('');
  const existing=relationships.find(r => String(r.offeredSkillId) === offered && String(r.requestedSkillId) === requested);
  async function submit(e) {
    e.preventDefault(); if (busy || existing || !offered || !requested) return;
    setBusy(true); setError('');
    try {
      await exchangeApi.create({ receiverId:match.userId, offeredSkillId:Number(offered), requestedSkillId:Number(requested),
        introduction:intro || null });
      onCreated(); onClose();
    } catch(e) { setError(message(e)); } finally { setBusy(false); }
  }
  return <Modal title={'Request an exchange with ' + match.displayName} onClose={() => !busy && onClose()}>
    <form className="space-y-3" onSubmit={submit}>
      <p>Match score · {Number(match.score).toFixed(2)}%</p><p className="text-sm text-slate-300">{match.explanation}</p>
      <label>You offer<select className={field} value={offered} onChange={e => setOffered(e.target.value)}>
        {offers.map(s => <option key={s.skillId} value={s.skillId}>{s.name}</option>)}</select></label>
      <label>You request<select className={field} value={requested} onChange={e => setRequested(e.target.value)}>
        {wants.map(s => <option key={s.skillId} value={s.skillId}>{s.name}</option>)}</select></label>
      <label>Introduction (optional)<textarea name="introduction" className={field} maxLength={1000} value={intro} onChange={e => setIntro(e.target.value)}/></label>
      <p className="text-sm text-slate-400">Keep contact details and meeting locations out of your message.</p>
      {existing && <p>This pair already has an {existing.status === 'ACCEPTED' ? 'active exchange' : 'existing pending request'}.{' '}
        <Link to={'/exchanges/' + existing.id}>View request</Link></p>}
      <Status error={error}/>
      <button className={action} disabled={busy || !!existing || !offered || !requested}>{busy ? 'Sending…' : 'Send exchange request'}</button>
    </form>
  </Modal>;
}
export function MatchExchangeAction({ match, relationships, loading, error, onCreated }) {
  const [open,setOpen]=useState(false);
  if (match.matchType !== 'MUTUAL_MATCH') return <p className="mt-3 text-sm text-slate-400">
    Mutual skill compatibility is required to request an exchange.</p>;
  if (loading || error) return <Status loading={loading} error={error}/>;
  return <div className="mt-3 space-y-2">
    {relationships.map(r => <p key={r.id}>{r.status === 'ACCEPTED' ? 'Active Exchange' : 'Request Pending'} ·{' '}
      <Link to={'/exchanges/' + r.id}>View exchange</Link></p>)}
    <button className={action} onClick={() => setOpen(true)}>{relationships.length ? 'Choose skill pair' : 'Send Exchange Request'}</button>
    {open && <ExchangeRequestModal match={match} relationships={relationships} onClose={() => setOpen(false)} onCreated={onCreated}/>}
  </div>;
}

